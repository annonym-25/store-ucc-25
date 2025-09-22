package store.provider

import com.datastax.oss.driver.api.core.CqlSession
import com.datastax.oss.driver.api.core.CqlSessionBuilder
import com.datastax.oss.driver.api.core.DefaultConsistencyLevel
import com.datastax.oss.driver.api.core.config.DefaultDriverOption
import com.datastax.oss.driver.api.core.config.DriverConfigLoader
import com.datastax.oss.driver.api.core.cql.ResultSet
import com.datastax.oss.driver.api.core.cql.SimpleStatement
import io.opentelemetry.api.trace.Tracer
import jakarta.annotation.PreDestroy
import jakarta.ws.rs.NotFoundException
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import store.config.CASSANDRA_PROVIDER_NAME
import store.config.CassandraConfig
import store.trace.trace
import java.net.InetSocketAddress
import java.nio.ByteBuffer
import java.time.Duration
import java.time.Instant
import java.util.*
import javax.net.ssl.SSLContext
import kotlin.reflect.KProperty0
import kotlin.reflect.jvm.isAccessible

const val DYNAMIC_COL_NAME = "encoded"
private const val PROFILE_SLOW = "slow"

class CassandraProvider(private val config: CassandraConfig, private val tracer: Tracer) : Provider {

    data class Row(
        val tableName: String = "fallback_table",
        val rowKey: String? = null,
        val columns: Map<String, ColumnValue<Any>>,
        val timestamp: Long? = null,
        val ttl: Int? = null,
        val securityLevel: String? = null,
        val customIdentities: List<String>? = null,
    )

    data class ColumnValue<T>(
        val value: T,
        val type: String?,
    )

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    private val defaultConsistencyLevel = DefaultConsistencyLevel.valueOf(config.consistency)

    private val session: CqlSession by lazy {
        log.info("Initializing Cassandra connection...")

        // First, create a session without keyspace to check/create keyspace
        val tempSession = getSessionBuilder(false).build()

        try {
            createKeyspaceIfNotExists(tempSession)
            log.info("Keyspace '${config.keyspace}' ready")
        } finally {
            tempSession.close()
        }

        return@lazy getSessionBuilder(true).build()
    }

    private fun getSessionBuilder(withKeySpace: Boolean): CqlSessionBuilder {
        val loader = DriverConfigLoader.programmaticBuilder()
            .startProfile(PROFILE_SLOW)
            .withDuration(DefaultDriverOption.REQUEST_TIMEOUT, Duration.ofSeconds(30)) // Wait longer for DDL
            .endProfile()
            .build()
        val builder = CqlSession.builder()
            .withConfigLoader(loader)
        // Parse and add contact points
        config.hosts.split(",").map { host ->
            builder.addContactPoint(InetSocketAddress(host.trim(), config.port.toInt()))
        }
        builder

            .withLocalDatacenter(config.localDatacenter)
            .apply {
                if (withKeySpace) {
                    withKeyspace(config.keyspace)
                }
                if (config.username != null && config.password != null) {
                    withAuthCredentials(config.username, config.password)
                }
                if (config.useSSL.toBoolean()) {
                    withSslContext(SSLContext.getDefault())
                }
            }
        return builder
    }

    private fun createKeyspaceIfNotExists(tempSession: CqlSession) = trace(
        tracer, "cassandra.createKeyspace", mapOf(
            "cassandra.keyspace" to config.keyspace
        )
    ) {
        val replicationFactor = 3 //USE default for now

        val createKeyspaceQuery = """
            CREATE KEYSPACE IF NOT EXISTS ${config.keyspace}
            WITH REPLICATION = {
                'class': 'SimpleStrategy',
                'replication_factor': $replicationFactor
            }
        """.trimIndent()

        try {
            val statement = SimpleStatement.newInstance(createKeyspaceQuery).setExecutionProfileName(PROFILE_SLOW)
            tempSession.execute(statement)
            log.info("Keyspace '${config.keyspace}' created or verified")
        } catch (e: Exception) {
            log.error("Error creating keyspace '${config.keyspace}': ${e.message}", e)
            throw RuntimeException("Failed to initialize Cassandra keyspace", e)
        }
    }

    fun save(row: Row) = trace(
        tracer, "cassandra.save", mapOf(
            "cassandra.keyspace" to config.keyspace,
            "cassandra.table" to row.tableName
        )
    ) {
        createTableIfNotExists(row.tableName, row.columns)

        val columnNames = row.columns.keys.joinToString(", ")
        val placeholders = row.columns.keys.joinToString(", ") { "?" }

        // Create INSERT statement (that is actually an UPSERT)
        val insertQuery = """
        INSERT INTO ${row.tableName} (id, $columnNames) 
        VALUES (?, $placeholders)
        ${if (row.timestamp != null) "USING TIMESTAMP ${row.timestamp}" else ""}
        ${if (row.ttl != null) "USING TTL ${row.ttl}" else ""}
    """.trimIndent()

        val values = listOf(row.rowKey) + row.columns.values.map {
            it.value
        }.toList()

        val safeValues = values.map {
            when (it) {
                is ByteArray -> ByteBuffer.wrap(it)
                else -> it
            }
        }

        val statement = SimpleStatement.newInstance(insertQuery, *safeValues.toTypedArray())
            .setExecutionProfileName(PROFILE_SLOW) //This is here for large file tests where a timeout was reached otherwise
            .setConsistencyLevel(defaultConsistencyLevel)

        session.execute(statement)
    }

    /**
     * Create table if it doesn't exist, inferring column types from data
     */
    private fun createTableIfNotExists(tableName: String, columns: Map<String, ColumnValue<Any>>): Unit =
        trace(
            tracer, "cassandra.createTableIfNotExists", mapOf(
                "cassandra.keyspace" to config.keyspace,
                "cassandra.table" to tableName
            )
        ) {
            if (tableExists(tableName)) {
                addMissingColumns(tableName, columns)
                return
            }

            val columnDefinitions = columns.map { (name, value) ->
                "$name ${inferCassandraType(value)}"
            }.joinToString(", ")

            val createTableQuery = """
        CREATE TABLE IF NOT EXISTS $tableName (
            id TEXT PRIMARY KEY,
            $columnDefinitions
        )
        """.trimIndent()

            val statement = SimpleStatement.newInstance(createTableQuery).setExecutionProfileName(PROFILE_SLOW)
                .setConsistencyLevel(defaultConsistencyLevel)

            session.execute(statement)
        }

    /**
     * Check if table exists
     */
    private fun tableExists(tableName: String): Boolean {
        return try {
            val metadata = session.metadata
            val keyspace = metadata.getKeyspace(config.keyspace)
            keyspace.isPresent && keyspace.get().getTable(tableName).isPresent
        } catch (_: Exception) {
            return false
        }
    }

    /**
     * Add missing columns to existing table
     */
    private fun addMissingColumns(tableName: String, columns: Map<String, ColumnValue<Any>>) = trace(
        tracer, "cassandra.addMissingColumns", mapOf(
            "cassandra.keyspace" to config.keyspace,
            "cassandra.table" to tableName
        )
    ) {
        val existingColumns = getExistingColumns(tableName)

        columns.forEach { (columnName, value) ->
            if (!existingColumns.contains(columnName)) {
                val columnType = inferCassandraType(value)
                val alterQuery = "ALTER TABLE $tableName ADD $columnName $columnType"

                try {
                    val statement = SimpleStatement.newInstance(alterQuery)
                        .setConsistencyLevel(defaultConsistencyLevel).setExecutionProfileName(PROFILE_SLOW)
                    session.execute(statement)
                } catch (e: Exception) {
                    // Column might already exist due to concurrent operations
                    log.warn("Could not add column $columnName: ${e.message}")
                }
            }
        }
    }

    /**
     * Get existing column names for a table
     */
    private fun getExistingColumns(tableName: String): Set<String> {
        return try {
            val metadata = session.metadata
            val keyspace = metadata.getKeyspace(config.keyspace).orElse(null)
            val table = keyspace?.getTable(tableName)?.orElse(null)

            table?.columns?.keys?.map { it.asInternal() }?.toSet() ?: emptySet()
        } catch (_: Exception) {
            emptySet()
        }
    }

    /**
     * Infer Cassandra data type from Kotlin value
     */
    private fun inferCassandraType(value: ColumnValue<Any>): String {
        // Check if explicit type is provided and valid
        if (!value.type.isNullOrBlank()) {
            val explicitType = CassandraType.fromString(value.type)
            if (explicitType != null) {
                return explicitType.typeName
            } else {
                throw IllegalArgumentException("Unsupported Cassandra type: ${value.type}")
            }
        }

        // Infer type from value
        val inferredType = when (value.value) {
            is String -> CassandraType.TEXT
            is Int -> CassandraType.INT
            is Long -> CassandraType.BIGINT
            is Float -> CassandraType.FLOAT
            is Double -> CassandraType.DOUBLE
            is Boolean -> CassandraType.BOOLEAN
            is UUID -> CassandraType.UUID
            is Instant -> CassandraType.TIMESTAMP
            is Date -> CassandraType.TIMESTAMP
            is ByteArray -> CassandraType.BLOB
            else -> throw NotFoundException("Could not infer Cassandra type for value: $value")
        }

        return inferredType.typeName
    }

    enum class CassandraType(val typeName: String) {
        TEXT("TEXT"),
        INT("INT"),
        BIGINT("BIGINT"),
        FLOAT("FLOAT"),
        DOUBLE("DOUBLE"),
        BOOLEAN("BOOLEAN"),
        UUID("UUID"),
        TIMESTAMP("TIMESTAMP"),
        BLOB("BLOB");

        companion object {
            fun fromString(type: String): CassandraType? {
                return entries.find { it.typeName.equals(type, ignoreCase = true) }
            }
        }
    }


    fun get(
        tableName: String,
        rowKey: String,
        columns: List<String>? = null,
        includeMeta: Boolean = false
    ): Map<String, Any?> = trace(
        tracer, "cassandra.get", mapOf(
            "cassandra.keyspace" to config.keyspace,
            "cassandra.table" to tableName,
            "cassandra.rowKey" to rowKey
        )
    ) {
        val selectList = if (columns.isNullOrEmpty()) {
            require(!includeMeta) { "includeMeta=true requires an explicit column list." }
            "*"
        } else {
            buildString {
                append(columns.joinToString(", "))
                if (includeMeta) {
                    columns.forEach { c ->
                        append(", ttl($c) AS ${c}_ttl, writetime($c) AS ${c}_ts")
                    }
                }
            }
        }

        val cql = "SELECT $selectList FROM $tableName WHERE id = ?"
        val row = session
            .prepare(cql)
            .bind(rowKey)
            .setConsistencyLevel(defaultConsistencyLevel)
            .let { session.execute(it).one() }
            ?: return emptyMap()

        val result = mutableMapOf<String, Any?>()

        // if no explicit list, pull every column that exists in the Row metadata
        val colsToRead = columns ?: row.columnDefinitions.map { it.name.asInternal() }

        colsToRead.forEach { col ->
            val obj = row.getObject(col)
            result[col] = when (obj) {
                is ByteBuffer -> {
                    val bytes = ByteArray(obj.remaining())
                    obj.get(bytes)
                    bytes
                }

                else -> obj
            }
        }

        if (includeMeta) {
            colsToRead.forEach { col ->
                result["${col}_ttl"] = row.getObject("${col}_ttl")
                result["${col}_ts"] = row.getObject("${col}_ts")
            }
        }
        return result
    }

    /**
     * This provides full access to cql, it should not be used and instead the predefined save and get methods
     */
    fun query(query: String): ResultSet = trace(
        tracer, "cassandra.query", mapOf(
            "cassandra.keyspace" to config.keyspace,
            "cassandra.cql" to query
        )
    ) {
        val statement = SimpleStatement.newInstance(query).setConsistencyLevel(defaultConsistencyLevel)
        return session.execute(statement)
    }

    @PreDestroy
    fun close() {
        if (::session.isLazyInitialized && !session.isClosed) {
            session.close()
        }
    }

    val KProperty0<*>.isLazyInitialized: Boolean
        get() {
            if (this !is Lazy<*>) return true
            // Prevent IllegalAccessException from JVM access check on private properties.
            val originalAccessLevel = isAccessible
            isAccessible = true
            val isLazyInitialized = (getDelegate() as Lazy<*>).isInitialized()
            // Reset access level.
            isAccessible = originalAccessLevel
            return isLazyInitialized
        }

    override fun name(): String = CASSANDRA_PROVIDER_NAME
}