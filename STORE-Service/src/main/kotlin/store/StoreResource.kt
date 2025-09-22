package store

import jakarta.inject.Inject
import jakarta.ws.rs.*
import jakarta.ws.rs.core.MediaType
import jakarta.ws.rs.core.Response
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import store.auth.SecurityLevel
import store.auth.SimpleAuthorizationService
import store.auth.parseCallerIdentities
import store.concurrency.ConcurrencyController
import store.concurrency.ResourceLockedException
import store.concurrency.VERSION_HEADER_NAME
import store.concurrency.VersionConflictException
import store.key.MetadataStore
import store.key.RowKey
import store.key.assignProvider
import store.provider.CassandraProvider
import java.util.*


@Path("store")
class StoreResource @Inject constructor(
    private val cassandraProvider: CassandraProvider,
    private val authorizationService: SimpleAuthorizationService,
    private val concurrencyController: ConcurrencyController,
    private val metadataStore: MetadataStore
) {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }


    @POST
    @Consumes(MediaType.APPLICATION_JSON)
    @Produces(MediaType.APPLICATION_JSON)
    @Path("row")
    fun storeRow(
        row: CassandraProvider.Row,
        @HeaderParam("Authorization") authHeader: String?,
        @HeaderParam(VERSION_HEADER_NAME) version: Long?
    ): Response {
        val callerIdentities = parseCallerIdentities(authHeader)
        val securityLevel = row.securityLevel?.let { SecurityLevel.valueOf(it) } ?: SecurityLevel.FUNCTION
        val requestedIdentities =
            if (securityLevel == SecurityLevel.CUSTOM) row.customIdentities ?: emptyList() else callerIdentities
        val rowKey = row.rowKey ?: generateRowKey()
        log.info(
            "Received row store request. tableName={}, rowKey={}, securityLevel={}, callerIdentities={}, requestedIdentities={}, version={}",
            row.tableName, rowKey, securityLevel, callerIdentities, requestedIdentities, version
        )
        return try {
            val key = RowKey(table = row.tableName, rowKey = rowKey)
            authorizationService.checkStore(
                key,
                callerIdentities,
                securityLevel,
                requestedIdentities
            )
            val newVersion = concurrencyController.handleVersionedWrite(key, version) {
                cassandraProvider.save(row)
                metadataStore.assignProvider(key, cassandraProvider)
            }

            log.info("Successfully stored row: {}.{}", row.tableName, rowKey)
            Response.ok(mapOf("rowKey" to rowKey, "tableName" to row.tableName))
                .header(VERSION_HEADER_NAME, newVersion)
                .build()
        } catch (e: VersionConflictException) {
            log.info("Store row failed due to version conflict: {}.{} - {}", row.tableName, rowKey, e.message)
            return Response.status(Response.Status.CONFLICT)
                .entity(e.message)
                .build()
        } catch (e: ResourceLockedException) {
            log.info("Store row failed due to resource lock: {}.{} - {}", row.tableName, rowKey, e.message)
            return Response.status(Response.Status.CONFLICT)
                .entity(e.message)
                .build()
        } catch (e: SecurityException) {
            log.warn("Unauthorized attempt to store row: {}.{} - {}", row.tableName, rowKey, e.message)
            Response.status(403).entity("Forbidden: ${e.message}").build()
        } catch (e: Exception) {
            log.error("Failed to store row: {}.{}", row.tableName, rowKey, e)
            Response.serverError().entity("Failed to store row: ${e.message}").build()
        }
    }

    fun generateRowKey(): String = UUID.randomUUID().toString()
}