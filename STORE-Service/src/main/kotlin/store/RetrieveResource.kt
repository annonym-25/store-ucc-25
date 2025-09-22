package store


import io.vertx.core.buffer.Buffer
import jakarta.inject.Inject
import jakarta.ws.rs.*
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import store.auth.SimpleAuthorizationService
import store.auth.parseCallerIdentities
import store.concurrency.ConcurrencyController
import store.concurrency.VERSION_HEADER_NAME
import store.config.CASSANDRA_PROVIDER_NAME
import store.config.MINIO_PROVIDER_NAME
import store.key.*
import store.provider.CassandraProvider
import store.provider.DYNAMIC_COL_NAME
import store.provider.MinioProvider
import java.io.ByteArrayInputStream
import java.io.InputStream


@Path("retrieve")
class RetrieveResource @Inject constructor(
    private val minioProvider: MinioProvider,
    private val cassandraProvider: CassandraProvider,
    private val authorizationService: SimpleAuthorizationService,
    private val concurrencyController: ConcurrencyController,
    private val metadataStore: MetadataStore,
) {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Path("file")
    @GET
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    fun downloadFile(
        @QueryParam("filename") fileName: String,
        @HeaderParam("Authorization") authHeader: String?
    ): Response {
        val callerIdentities = parseCallerIdentities(authHeader)
        store.RetrieveResource.Companion.log.info(
            "Received file download request. fileName={}, callerIdentities={}",
            fileName,
            callerIdentities
        )
        return try {
            val key = FileKey(fileName)
            metadataStore.assertProviderMatches(key, minioProvider)
            authorizationService.checkRetrieve(key, callerIdentities)
            val version = concurrencyController.getVersion(key)
            store.RetrieveResource.Companion.log.info("Current file version $version")
            val stream = minioProvider.downloadStreamed(fileName)
            store.RetrieveResource.Companion.log.info("Successfully retrieved file: {}", fileName)
            Response.ok(stream)
                .header("Content-Disposition", "attachment; filename=\"$fileName\"")
                .header(VERSION_HEADER_NAME, version)
                .build()
        } catch (e: SecurityException) {
            store.RetrieveResource.Companion.log.warn(
                "Unauthorized attempt to download file: {} - {}",
                fileName,
                e.message
            )
            Response.status(403).entity("Forbidden: ${e.message}").build()
        } catch (e: ProviderMismatchException) {
            store.RetrieveResource.Companion.log.info(
                "Store failed due to misdirected provider: {} - {}",
                fileName,
                e.message
            )
            return Response.status(421) // HTTP 421 Misdirected Request
                .entity(e.message)
                .build()
        } catch (e: Exception) {
            store.RetrieveResource.Companion.log.error("Failed to download file: {}", fileName, e)
            Response.serverError().entity("Failed to download file: ${e.message}").build()
        }
    }


    @Path("row")
    @GET
    @Produces(MediaType.APPLICATION_JSON)
    fun fetchRow(
        @QueryParam("tableName") tableName: String?,
        @QueryParam("rowKey") rowKey: String?,
        @QueryParam("columns") columnsCsv: String?,
        @QueryParam("meta") @DefaultValue("false") meta: Boolean,
        @HeaderParam("Authorization") authHeader: String?
    ): Response {

        if (tableName.isNullOrBlank() || rowKey.isNullOrBlank()) {
            store.RetrieveResource.Companion.log.warn("Invalid row fetch request: tableName or rowKey missing.")
            return Response.status(Response.Status.BAD_REQUEST)
                .entity("Both 'tableName' and 'rowKey' query parameters are required.")
                .build()
        }
        val columns = columnsCsv
            ?.takeIf { it.isNotBlank() }
            ?.split(',')
            ?.map { it.trim() }
            ?.filter { it.isNotBlank() }

        if (meta && columns.isNullOrEmpty()) {
            store.RetrieveResource.Companion.log.warn("Invalid row fetch request: meta=true without columns.")
            return Response.status(Response.Status.BAD_REQUEST)
                .entity("'meta=true' is only allowed when 'columns' is provided.")
                .build()
        }
        val callerIdentities = parseCallerIdentities(authHeader)
        store.RetrieveResource.Companion.log.info(
            "Received row fetch request. tableName={}, rowKey={}, columns={}, meta={}, callerIdentities={}",
            tableName, rowKey, columns ?: "ALL", meta, callerIdentities
        )
        return try {
            val key = RowKey(tableName, rowKey)
            metadataStore.assertProviderMatches(key, cassandraProvider)
            authorizationService.checkRetrieve(key, callerIdentities)
            val version = concurrencyController.getVersion(key)
            store.RetrieveResource.Companion.log.info("Current row version $version")
            val row: Map<String, Any?> = cassandraProvider.get(
                tableName = tableName,
                rowKey = rowKey,
                columns = columns,
                includeMeta = meta
            )
            if (row.isEmpty()) {
                store.RetrieveResource.Companion.log.info("No data found for {}.{}", tableName, rowKey)
                Response.status(Response.Status.NOT_FOUND)
                    .entity("No row found for id=$rowKey in $tableName.")
                    .build()
            } else {
                store.RetrieveResource.Companion.log.info("Successfully retrieved row {}.{}", tableName, rowKey)
                Response.ok(row).header(VERSION_HEADER_NAME, version).build()
            }
        } catch (e: SecurityException) {
            store.RetrieveResource.Companion.log.warn(
                "Unauthorized attempt to fetch row: {}.{} - {}",
                tableName,
                rowKey,
                e.message
            )
            Response.status(403).entity("Forbidden: ${e.message}").build()
        } catch (e: ProviderMismatchException) {
            store.RetrieveResource.Companion.log.info(
                "Store failed due to misdirected provider: {}.{} - {}",
                tableName,
                rowKey,
                e.message
            )
            return Response.status(421) // HTTP 421 Misdirected Request
                .entity(e.message)
                .build()
        } catch (e: Exception) {
            store.RetrieveResource.Companion.log.error("Failed to retrieve row: {}.{}", tableName, rowKey, e)
            Response.serverError()
                .entity("Failed to read from Cassandra: ${e.message}")
                .build()
        }
    }


    @Path("dynamic")
    @GET
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    fun retrieveDynamic(
        @QueryParam("key") key: String,
        @HeaderParam("Authorization") authHeader: String?
    ): Response {
        val callerIdentities = parseCallerIdentities(authHeader)
        store.RetrieveResource.Companion.log.info(
            "Received dynamic retrieve request. key={}, callerIdentities={}",
            key,
            callerIdentities
        )
        return try {
            val key = DynamicKey(key)
            val version = concurrencyController.getVersion(key)
            val providerName = metadataStore.getAssignedProviderName(key)
            if (providerName == null) {
                store.RetrieveResource.Companion.log.info("No provider found for key: {}", key)
                return Response.status(404)
                    .header(VERSION_HEADER_NAME, version)
                    .entity("No provider found for key: $key")
                    .build()
            }
            authorizationService.checkRetrieve(key, callerIdentities)
            store.RetrieveResource.Companion.log.info("Current version $version")
            val stream = dynamicProviderRetrieve(providerName, key)
            store.RetrieveResource.Companion.log.info("Successfully retrieved dynamic: {}", key)
            Response.ok(stream)
                .header("Content-Disposition", "attachment")
                .header(PROVIDER_HEADER_NAME, providerName)
                .header(VERSION_HEADER_NAME, version)
                .build()
        } catch (e: SecurityException) {
            store.RetrieveResource.Companion.log.warn(
                "Unauthorized attempt to retrieve dynamic: {} - {}",
                key,
                e.message
            )
            Response.status(403).entity("Forbidden: ${e.message}").build()
        } catch (e: Exception) {
            store.RetrieveResource.Companion.log.error("Failed to retieve dynamic: {}", key, e)
            Response.serverError().entity("Failed to download file: ${e.message}").build()
        }
    }

    /**
     * Test method for benchmarking pure quarkus performance. No external libs should be used in here.
     */
    @Path("test")
    @GET
    @Produces(MediaType.APPLICATION_OCTET_STREAM)
    fun downloadTest(
        @QueryParam("filename") fileName: String,
        @HeaderParam("Authorization") authHeader: String?
    ): Response {

        val callerIdentities = parseCallerIdentities(authHeader)
        store.RetrieveResource.Companion.log.info(
            "Received test request. fileName={}, callerIdentities={}",
            fileName,
            callerIdentities
        )
        return Response.ok(Buffer.buffer("This is a test $fileName"))
            .header("Content-Disposition", "attachment; filename=\"$fileName\"")
            .header(VERSION_HEADER_NAME, 0)
            .build()
    }

    private fun dynamicProviderRetrieve(providerName: String, key: DynamicKey): InputStream {
        //TODO maybe use factory
        return when (providerName) {
            MINIO_PROVIDER_NAME -> minioProvider.downloadStreamed(key.encoded())
            CASSANDRA_PROVIDER_NAME -> {
                val row: Map<String, Any?> = cassandraProvider.get(
                    tableName = key.prefix(),
                    rowKey = key.key(),
                    columns = listOf(DYNAMIC_COL_NAME),
                    includeMeta = false
                )
                //again no streaming supported so we wrap here
                ByteArrayInputStream(row[DYNAMIC_COL_NAME] as ByteArray)
            }

            else -> throw IllegalArgumentException("Unknown provider name: $providerName")
        }
    }
}