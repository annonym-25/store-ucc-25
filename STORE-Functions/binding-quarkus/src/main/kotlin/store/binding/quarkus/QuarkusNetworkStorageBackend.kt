package store.binding.quarkus

import store.api.*
import store.core.ServiceLocator
import store.core.StorageBackend
import io.quarkus.runtime.annotations.RegisterForReflection
import io.vertx.core.json.JsonArray
import io.vertx.core.json.JsonObject
import io.vertx.mutiny.core.buffer.Buffer
import io.vertx.mutiny.ext.web.client.WebClient
import io.vertx.mutiny.ext.web.multipart.MultipartForm
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject
import jakarta.inject.Provider
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.*

private const val VERSION_HEADER_NAME = "X-Data-Version"
private const val PROVIDER_HEADER_NAME = "X-Data-Provider"

@RegisterForReflection(targets = [ColumnValue::class])
class Dummy

@ApplicationScoped
class QuarkusNetworkStorageBackend @Inject constructor(
    private val client: WebClient,
    private val securityDefaults: SecurityDefaults,
    private val identityResolver: Provider<IdentityResolver>, //this is request scoped and therefore has to be a provider or alike
    locator: ServiceLocator,
) : StorageBackend {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    //Fail early in case no location is found
    private val storeServiceUrl = locator.locate()

    override fun storeFile(request: StoreFileRequest): StoreFileResult {
        return try {
            val securityLevel = request.securityLevel ?: securityDefaults.get()
            val form = MultipartForm.create()
                .attribute("name", request.name)
                .attribute("securityLevel", securityLevel.name)
                .apply {
                    request.customIdentities?.takeIf { it.isNotEmpty() }?.let {
                        attribute("customIdentities", JsonArray(it.map { id -> id.value() }).encode())
                    }
                }
                .binaryFileUpload(
                    "file",
                    request.name,
                    Buffer.buffer(request.content),
                    "application/octet-stream"
                )
            val authHeader = getAuthHeader()
            val response = client
                .postAbs("$storeServiceUrl/store/file")
                .putHeader("Content-Type", "multipart/form-data")
                .putHeader("Authorization", authHeader)
                .apply { request.version?.let { putHeader(VERSION_HEADER_NAME, it.toString()) } }
                .sendMultipartFormAndAwait(form)
            if (response.statusCode() in 200..299) {
                val version = response.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
                StoreFileResult(
                    success = true,
                    location = response.bodyAsString(),
                    errorMessage = null,
                    version = version,
                )
            } else {
                StoreFileResult(
                    success = false,
                    location = null,
                    errorMessage = "HTTP ${response.statusCode()}: ${response.bodyAsString()}"
                )
            }
        } catch (e: Exception) {
            StoreFileResult(
                success = false,
                location = null,
                errorMessage = "Failed to store file: ${e.message}"
            )
        }
    }

    override fun retrieveFile(request: RetrieveFileRequest): RetrieveFileResult {
        return try {
            val authHeader = getAuthHeader()
            val response = client
                .getAbs("$storeServiceUrl/retrieve/file?filename=${request.name}")
                .putHeader("Authorization", authHeader)
                .sendAndAwait()

            if (response.statusCode() in 200..299) {
                val content = response.bodyAsBuffer().bytes
                val version = response.getHeader(VERSION_HEADER_NAME)?.toLongOrNull() ?: 0L
                RetrieveFileResult(
                    name = request.name,
                    content = content,
                    contentType = response.getHeader("Content-Type"),
                    size = content.size.toLong(),
                    success = true,
                    version = version
                )
            } else {
                RetrieveFileResult(
                    name = request.name,
                    success = false,
                    errorMessage = "HTTP ${response.statusCode()}: ${response.bodyAsString()}"
                )
            }
        } catch (e: Exception) {
            RetrieveFileResult(
                name = request.name,
                success = false,
                errorMessage = "Failed to retrieve file: ${e.message}"
            )
        }
    }

    override fun storeRow(request: StoreRowRequest): StoreRowResult {
        return try {
            val securityLevel = request.securityLevel ?: securityDefaults.get()

            val jsonColumns = JsonObject(
                request.columns.mapValues { (_, columnValue) ->
                    JsonObject()
                        .put("value", columnValue.value)
                        .put("type", columnValue.type?.name)
                }
            )
            val payload = JsonObject()
                .put("tableName", request.tableName)
                .put("rowKey", request.rowKey)
                .put("columns", jsonColumns)
                .put("securityLevel", securityLevel.name)
                .apply {
                    request.ttl?.let { put("ttl", it) }
                    request.timestamp?.let { put("timestamp", it) }
                    request.customIdentities?.takeIf { it.isNotEmpty() }?.let {
                        put("customIdentities", JsonArray(it.map { id -> id.value() }))
                    }
                }
            val authHeader = getAuthHeader()
            val response = client
                .postAbs("$storeServiceUrl/store/row")
                .putHeader("Content-Type", "application/json")
                .putHeader("Authorization", authHeader)
                .apply { request.version?.let { putHeader(VERSION_HEADER_NAME, it.toString()) } }
                .sendJsonObjectAndAwait(payload)

            if (response.statusCode() in 200..299) {
                val json = response.bodyAsJsonObject()
                val version = response.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
                StoreRowResult(
                    success = true,
                    rowKey = json.getString("rowKey"),
                    tableName = json.getString("tableName"),
                    version = version
                )
            } else {
                StoreRowResult(
                    success = false,
                    errorMessage = "HTTP ${response.statusCode()}: ${response.bodyAsString()}"
                )
            }
        } catch (e: Exception) {
            StoreRowResult(success = false, errorMessage = "Failed to write row: ${e.message}")
        }
    }


    override fun retrieveRow(request: RetrieveRowRequest): RetrieveRowResult {
        return try {
            val query = StringBuilder("$storeServiceUrl/retrieve/row")
                .append("?tableName=").append(URLEncoder.encode(request.tableName, "UTF-8"))
                .append("&rowKey=").append(URLEncoder.encode(request.rowKey, "UTF-8"))

            request.columns?.takeIf { it.isNotEmpty() }?.let {
                query.append("&columns=").append(URLEncoder.encode(it.joinToString(","), "UTF-8"))
            }
            if (request.meta) query.append("&meta=true")
            val authHeader = getAuthHeader()
            val response = client
                .getAbs(query.toString())
                .putHeader("Accept", "application/json")
                .putHeader("Authorization", authHeader)
                .sendAndAwait()

            if (response.statusCode() in 200..299) {
                val version = response.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
                RetrieveRowResult(
                    success = true,
                    data = response.bodyAsJsonObject().map,
                    version = version
                )
            } else {
                RetrieveRowResult(
                    success = false,
                    errorMessage = "HTTP ${response.statusCode()}: ${response.bodyAsString()}"
                )
            }
        } catch (e: Exception) {
            RetrieveRowResult(success = false, errorMessage = "Failed to read row: ${e.message}")
        }
    }

    override fun store(request: StoreRequest): StoreResult {
        return try {
            val securityLevel = request.securityLevel ?: securityDefaults.get()
            val form = MultipartForm.create()
                .attribute("key", request.key)
                .attribute("securityLevel", securityLevel.name)
                .apply {
                    request.customIdentities?.takeIf { it.isNotEmpty() }?.let {
                        attribute("customIdentities", JsonArray(it.map { id -> id.value() }).encode())
                    }
                }
                .binaryFileUpload(
                    "data",
                    request.key,
                    Buffer.buffer(request.data),
                    "application/octet-stream"
                )
            val authHeader = getAuthHeader()
            val response = client
                .postAbs("$storeServiceUrl/store/dynamic")
                .putHeader("Content-Type", "multipart/form-data")
                .putHeader("Authorization", authHeader)
                .apply { request.version?.let { putHeader(VERSION_HEADER_NAME, it.toString()) } }
                .sendMultipartFormAndAwait(form)
            if (response.statusCode() in 200..299) {
                val version = response.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
                val json = response.bodyAsJsonObject()
                StoreResult(
                    success = true,
                    key = json.getString("key"),
                    provider = json.getString("provider"),
                    errorMessage = null,
                    version = version,
                )
            } else if (response.statusCode() == 404) {
                val version = response.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
                StoreResult(
                    success = false,
                    errorMessage = "HTTP ${response.statusCode()}: ${response.bodyAsString()}",
                    version = version
                )
            } else {
                StoreResult(
                    success = false,
                    errorMessage = "HTTP ${response.statusCode()}: ${response.bodyAsString()}"
                )
            }
        } catch (e: Exception) {
            StoreResult(
                success = false,
                errorMessage = "Failed to store: ${e.message}"
            )
        }
    }

    override fun retrieve(request: RetrieveRequest): RetrieveResult {
        return try {
            val authHeader = getAuthHeader()
            val response = client
                .getAbs("$storeServiceUrl/retrieve/dynamic?key=${request.key}")
                .putHeader("Authorization", authHeader)
                .sendAndAwait()

            if (response.statusCode() in 200..299) {
                val content = response.bodyAsBuffer().bytes
                val version = response.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
                val provider = response.getHeader(PROVIDER_HEADER_NAME)
                RetrieveResult(
                    key = request.key,
                    data = content,
                    success = true,
                    version = version,
                    provider = provider,
                )
            } else if (response.statusCode() == 404) {
                val version = response.getHeader(VERSION_HEADER_NAME)?.toLongOrNull()
                RetrieveResult(
                    key = request.key,
                    success = false,
                    errorMessage = "HTTP ${response.statusCode()}: ${response.bodyAsString()}",
                    version = version
                )
            } else {
                RetrieveResult(
                    key = request.key,
                    success = false,
                    errorMessage = "HTTP ${response.statusCode()}: ${response.bodyAsString()}"
                )
            }
        } catch (e: Exception) {
            RetrieveResult(
                key = request.key,
                success = false,
                errorMessage = "Failed to retrieve: ${e.message}"
            )
        }
    }

    private fun getAuthHeader(): String {
        val identities = identityResolver.get().getIdentity()
        val jsonArray = JsonArray(identities.map { it.value() })
        val encoded = Base64.getEncoder()
            .encodeToString(jsonArray.encode().toByteArray(StandardCharsets.UTF_8))
        return "StoreIdentity $encoded"
    }

}
