package store

import io.quarkus.vertx.VertxContextSupport.executeBlocking
import io.vertx.core.buffer.Buffer
import io.vertx.core.http.HttpServerResponse
import io.vertx.core.json.Json
import io.vertx.ext.web.Router
import io.vertx.ext.web.RoutingContext
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.event.Observes
import jakarta.inject.Inject
import store.StoreResource.ColumnValue
import store.StoreResource.Companion.log
import store.StoreResource.Row
import store.auth.SecurityLevel
import store.auth.SimpleAuthorizationService
import store.auth.parseCallerIdentities
import store.auth.parseCustomIdentities
import store.concurrency.ConcurrencyController
import store.concurrency.ResourceLockedException
import store.concurrency.VERSION_HEADER_NAME
import store.concurrency.VersionConflictException
import store.key.DynamicKey
import store.key.FileKey
import store.key.MetadataStore
import store.key.assignProvider
import store.provider.CassandraProvider
import store.provider.DYNAMIC_COL_NAME
import store.provider.MinioProvider
import store.provider.Provider
import store.trace.checkVersionHeader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.PipedInputStream
import java.io.PipedOutputStream
import java.util.*


@ApplicationScoped
class StoreRoute @Inject constructor(
    private val minioProvider: MinioProvider,
    private val cassandraProvider: CassandraProvider,
    private val authorizationService: SimpleAuthorizationService,
    private val concurrencyController: ConcurrencyController,
    private val metadataStore: MetadataStore
) {

    fun init(@Observes router: Router) {
        //router.routes.forEach { it.remove() }
        router.route("/store/file")
            //This is necessary to overrule quarkus reading the entire request body.
            .order(-1000000000)
            .method(io.vertx.core.http.HttpMethod.POST)
            .consumes("multipart/form-data")
            .produces("application/json")
            .blockingHandler { ctx ->
                handleContinue(ctx)
                storeFile(ctx)
            }
        router.route("/store/dynamic")
            .order(-1000000001)
            .method(io.vertx.core.http.HttpMethod.POST)
            .consumes("multipart/form-data")
            .produces("application/json")
            .blockingHandler { ctx ->
                handleContinue(ctx)
                storeDynamic(ctx)
            }
    }

    private fun handleContinue(ctx: RoutingContext) {
        val expectHeader = ctx.request().getHeader("Expect")
        if (expectHeader != null && expectHeader.equals("100-continue", ignoreCase = true)) {
            ctx.response().writeContinue()
        }
    }


    fun storeFile(ctx: RoutingContext) {
        val request = ctx.request()
        val response = ctx.response()
        val authHeader = request.getHeader("Authorization")
        val version = request.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
        val contentType = request.getHeader("Content-Type")
        val boundary = extractBoundary(contentType)
        requireNotNull(boundary) {}
        val parser = StreamingMultipartParser(boundary) { metadata, fileStream ->
            executeBlocking<Unit> {
                handleFileUpload(
                    fileStream,
                    metadata["name"],
                    metadata["securityLevel"],
                    metadata["customIdentities"],
                    authHeader,
                    version,
                    response
                )
            }.subscribe().with {
                log.info("Finished processing file")
            }
        }

        // Stream raw chunks
        request.handler { buffer ->
            parser.handleChunk(buffer)
        }

        request.endHandler {
            parser.complete()
        }
    }

    private fun extractBoundary(contentType: String?): String? {
        val prefix = "boundary="
        val index = contentType?.indexOf(prefix) ?: -1
        if (index == -1) throw IllegalArgumentException("No boundary in Content-Type")
        return contentType?.substring(index + prefix.length)
    }

    private fun handleFileUpload(
        content: InputStream,
        name: String?,
        securityLevelRaw: String?,
        customIdentities: String?,
        authHeader: String,
        version: Long?,
        response: HttpServerResponse
    ) {
        val securityLevel = securityLevelRaw
            ?.let { SecurityLevel.valueOf(it) }
            ?: SecurityLevel.FUNCTION
        val fileName = name ?: "upload-${UUID.randomUUID()}"
        val callerIdentities = parseCallerIdentities(authHeader)
        val requestedIdentities = if (securityLevel == SecurityLevel.CUSTOM) {
            parseCustomIdentities(customIdentities)
        } else callerIdentities
        log.info(
            "Received file upload request. fileName={}, securityLevel={}, callerIdentities={}, requestedIdentities={}, version={}",
            fileName, securityLevel, callerIdentities, requestedIdentities, version
        )
        try {
            checkVersionHeader(version)
            val key = FileKey(fileName)
            authorizationService.checkStore(key, callerIdentities, securityLevel, requestedIdentities)
            val newVersion = concurrencyController.handleVersionedWrite(key, version) {
                minioProvider.uploadStreamed(fileName, content)
                metadataStore.assignProvider(key, minioProvider)
            }
            log.info("Successfully stored file: {}", fileName)
            response.setStatusCode(200).putHeader("Content-Type", "application/json")
                .putHeader(VERSION_HEADER_NAME, newVersion.toString())
                .end(Json.encode(mapOf("fileName" to fileName)))
        } catch (e: VersionConflictException) {
            log.info("Store failed due to version conflict: {} - {}", fileName, e.message)
            response.setStatusCode(409).end(e.message)
        } catch (e: ResourceLockedException) {
            log.info("Store failed due to resource lock: {} - {}", fileName, e.message)
            response.setStatusCode(409).end(e.message)
        } catch (e: SecurityException) {
            log.warn("Unauthorized attempt to store file: {} - {}", fileName, e.message)
            response.setStatusCode(403).end("Forbidden: ${e.message}")
        } catch (e: Exception) {
            log.error("Failed to store file: {}", fileName, e)
            response.setStatusCode(500).end("Failed to store file: ${e.message}")
        }
    }


    fun storeDynamic(
        ctx: RoutingContext
    ) {
        val request = ctx.request()
        val response = ctx.response()
        val authHeader = request.getHeader("Authorization")
        val version = request.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
        val contentType = request.getHeader("Content-Type")
        val totalSize = request.getHeader("Content-Length")?.toLongOrNull()
        val boundary = extractBoundary(contentType)
        requireNotNull(boundary) {}
        val parser = StreamingMultipartParser(boundary) { metadata, inputStream ->
            executeBlocking {
                handleDynamicStore(
                    inputStream,
                    metadata["key"],
                    metadata["securityLevel"],
                    metadata["customIdentities"],
                    authHeader,
                    version,
                    totalSize,
                    response
                )
            }.subscribe().with {
                log.info("Finished processing dynamic")
            }
        }

        // Stream raw chunks
        request.handler { buffer ->
            parser.handleChunk(buffer)
        }

        request.endHandler {
            parser.complete()
        }
    }

    private fun handleDynamicStore(
        data: InputStream,
        keyRaw: String?,
        securityLevelRaw: String?,
        customIdentities: String?,
        authHeader: String,
        version: Long?,
        totalSize: Long?,
        response: HttpServerResponse
    ) {
        val securityLevel = securityLevelRaw
            ?.let { SecurityLevel.valueOf(it) }
            ?: SecurityLevel.FUNCTION
        val keyName = keyRaw ?: "dynamic-${UUID.randomUUID()}"
        val callerIdentities = parseCallerIdentities(authHeader)
        val requestedIdentities = if (securityLevel == SecurityLevel.CUSTOM) {
            parseCustomIdentities(customIdentities)
        } else callerIdentities

        log.info(
            "Received dynamic upload request. key={}, securityLevel={}, callerIdentities={}, requestedIdentities={}, version={}",
            keyName, securityLevel, callerIdentities, requestedIdentities, version
        )

        try {
            if (totalSize == null) {
                response.setStatusCode(400).end("Content length must be set")
                return
            }

            checkVersionHeader(version)

            val key = DynamicKey(keyName)
            authorizationService.checkStore(
                key,
                callerIdentities,
                securityLevel,
                requestedIdentities
            )

            var provider: Provider? = null
            val newVersion = concurrencyController.handleVersionedWrite(key, version) {
                provider = dynamicProviderStore(key, data, totalSize)
            }

            log.info("Successfully stored dynamic: {}", key)

            response.setStatusCode(200)
                .putHeader("Content-Type", "application/json")
                .putHeader(VERSION_HEADER_NAME, newVersion.toString())
                .end(Json.encode(mapOf("key" to key.encoded(), "provider" to provider?.name())))

        } catch (e: VersionConflictException) {
            log.info("Store failed due to version conflict: {} - {}", keyName, e.message)
            response.setStatusCode(409).end(e.message)
        } catch (e: ResourceLockedException) {
            log.info("Store failed due to resource lock: {} - {}", keyName, e.message)
            response.setStatusCode(409).end(e.message)
        } catch (e: SecurityException) {
            log.warn("Unauthorized attempt to store dynamic: {} - {}", keyName, e.message)
            response.setStatusCode(403).end("Forbidden: ${e.message}")
        } catch (e: Exception) {
            log.error("Failed to store dynamic: {}", keyName, e)
            response.setStatusCode(500).end("Failed to store dynamic: ${e.message}")
        }
    }

    fun dynamicProviderStore(key: DynamicKey, data: InputStream, totalSize: Long): Provider {
        var chosen: Provider = minioProvider
        if (totalSize < 1024) {
            chosen = cassandraProvider
        }

        return when (chosen) {
            is MinioProvider -> {
                minioProvider.uploadStreamed(key.encoded(), data)
                minioProvider
            }

            is CassandraProvider -> {
                //unfortunately we cannot stream to Cassandra. Therefore, we have to read the stream here.
                val bytes = data.use {
                    it.readBytes()
                }
                require(bytes.size > totalSize) { "We received more than the content length header specified so maybe someone is malicious..." }
                data.close()
                val row = Row(
                    tableName = key.prefix(), rowKey = key.key(), columns = mapOf(
                        DYNAMIC_COL_NAME to ColumnValue(
                            bytes,
                            type = CassandraProvider.CassandraType.BLOB.typeName
                        )
                    )
                )
                cassandraProvider.save(row)
                cassandraProvider
            }

            else -> throw IllegalArgumentException("Provider is not supported!")
        }.also { metadataStore.assignProvider(key, chosen) }
    }


    //Inspired by Netty (in part taken from existing code because no library was fitting)
    class StreamingMultipartParser(
        private val boundary: String,
        private val onFileReady: (Map<String, String>, InputStream) -> Unit
    ) {
        private val boundaryBytes = "\r\n--$boundary".toByteArray()
        private val endBoundaryBytes = "\r\n--$boundary--".toByteArray()
        private var state: State = State.READING_HEADERS
        private var currentFieldName: String? = null
        private val headerBuffer = ByteArrayOutputStream()
        private val formBuffer = ByteArrayOutputStream()
        private var outputStream: PipedOutputStream? = null
        private var pipedInput: PipedInputStream? = null
        private val metadata = mutableMapOf<String, String>()
        private var processingStarted = false
        private var prevBuffer = ByteArray(0)

        fun handleChunk(chunk: Buffer) {
            val bytes = mergePrevBuffer(chunk.bytes)

            when (state) {
                State.READING_HEADERS -> readHeaders(bytes)
                State.READING_FILE -> readFile(bytes)
                State.READING_FORM -> readForm(bytes)
            }
        }

        fun complete() {
            outputStream?.close()
        }

        private fun mergePrevBuffer(current: ByteArray): ByteArray {
            if (prevBuffer.isEmpty()) return current
            val merged = ByteArray(prevBuffer.size + current.size)
            System.arraycopy(prevBuffer, 0, merged, 0, prevBuffer.size)
            System.arraycopy(current, 0, merged, prevBuffer.size, current.size)
            prevBuffer = ByteArray(0)
            return merged
        }

        @Synchronized
        private fun readHeaders(bytes: ByteArray) {
            val data = bytes.toString(Charsets.UTF_8)
            val endOfHeaders = data.indexOf("\r\n\r\n")
            if (endOfHeaders == -1) {
                // Keep accumulating if headers are split across chunks
                headerBuffer.write(bytes)
                return
            }

            // Write up to end of headers
            headerBuffer.write(bytes, 0, endOfHeaders)
            val headers = headerBuffer.toString(Charsets.UTF_8.name())
            headerBuffer.reset()

            // Extract field name
            val nameRegex = Regex("name=\"(.*?)\"")
            val filenameRegex = Regex("filename=\"(.*?)\"")
            currentFieldName = nameRegex.find(headers)?.groupValues?.get(1)
            val filename = filenameRegex.find(headers)?.groupValues?.get(1)

            if (filename != null) {
                pipedInput = PipedInputStream(100000)
                outputStream = PipedOutputStream(pipedInput)

                if (!processingStarted) {
                    processingStarted = true
                    onFileReady(metadata, pipedInput!!)
                }
                state = State.READING_FILE
            } else {
                state = State.READING_FORM
            }

            // Handle remaining data after headers
            val remaining = bytes.copyOfRange(endOfHeaders + 4, bytes.size)
            if (remaining.isNotEmpty()) {
                when (state) {
                    State.READING_FILE -> readFile(remaining)
                    State.READING_FORM -> readForm(remaining)
                    else -> {}
                }
            }
        }

        @Synchronized
        private fun readFile(bytes: ByteArray) {
            // Detect boundary
            val boundaryIndex = indexOf(bytes, boundaryBytes)
            val endBoundaryIndex = indexOf(bytes, endBoundaryBytes)

            when {
                endBoundaryIndex != -1 -> {
                    outputStream?.write(bytes, 0, endBoundaryIndex)
                    outputStream?.close()
                }

                boundaryIndex != -1 -> {
                    outputStream?.write(bytes, 0, boundaryIndex)
                    outputStream?.flush()
                    state = State.READING_HEADERS
                    val remaining = bytes.copyOfRange(boundaryIndex + boundaryBytes.size, bytes.size)
                    if (remaining.isNotEmpty()) readHeaders(remaining)
                }

                else -> {
                    // No boundary found, write all
                    outputStream?.write(bytes)
                }
            }
        }

        @Synchronized
        private fun readForm(bytes: ByteArray) {
            val boundaryIndex = indexOf(bytes, boundaryBytes)

            if (boundaryIndex != -1) {
                // Write up to end of data
                formBuffer.write(bytes, 0, boundaryIndex)
                val data = formBuffer.toString(Charsets.UTF_8.name())
                formBuffer.reset()
                currentFieldName?.let { metadata[it] = data }

                // Prepare for next headers
                state = State.READING_HEADERS

                // Process leftover after boundary
                val remaining = bytes.copyOfRange(boundaryIndex + boundaryBytes.size, bytes.size)
                if (remaining.isNotEmpty()) {
                    readHeaders(remaining)
                }
            } else {
                formBuffer.write(bytes)
            }
        }


        private fun indexOf(data: ByteArray, target: ByteArray): Int {
            outer@ for (i in data.indices) {
                if (i + target.size > data.size) break
                for (j in target.indices) {
                    if (data[i + j] != target[j]) continue@outer
                }
                return i
            }
            return -1
        }

        private enum class State {
            READING_HEADERS, READING_FILE, READING_FORM,
        }
    }
}