package store

import com.datastax.oss.driver.api.core.CqlSession
import io.minio.GetObjectArgs
import io.minio.MinioClient
import io.minio.PutObjectArgs
import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import io.quarkus.runtime.annotations.RegisterForReflection
import jakarta.inject.Inject
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromStream
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import kotlin.random.Random


class LoCBase {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
        private const val CART_PREFIX = "cart:"
        private const val ANALYTICS_PREFIX = "analytics:"
        private const val METADATA_PREFIX = "metadata:"
    }

    @Inject
    lateinit var minioClient: MinioClient

    @Inject
    lateinit var cqlSession: CqlSession

    private val bucketName = "terraform-bucket"

    @Funq
    fun `store-file`(input: StoreRequest): String {
        val bytes = input.content.toByteArray(StandardCharsets.UTF_8)
        val inputStream = ByteArrayInputStream(bytes)

        return try {
            val res = minioClient.putObject(
                PutObjectArgs.builder()
                    .bucket(bucketName)
                    .`object`(input.name)
                    .stream(inputStream, bytes.size.toLong(), -1)
                    .contentType("application/octet-stream")
                    .build()
            )
            "Stored file successfully: ${res.`object`()})"
        } catch (e: Exception) {
            "Error storing file: ${e.message}"
        }
    }

    @Funq
    fun `retrieve-file`(input: String): String {
        val objectName = input.ifEmpty { "testfile" }

        return try {
            minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket(bucketName)
                    .`object`(objectName)
                    .build()
            ).use { stream ->
                val buffer = ByteArrayOutputStream()
                stream.copyTo(buffer)
                val size = buffer.size()
                "Retrieved file successfully: $size bytes"
            }
        } catch (e: Exception) {
            "Error retrieving file: ${e.message}"
        }
    }

    @Funq
    fun `store-row`(input: StoreRowRequest): String {
        val tableName = input.table.ifBlank { "test" }
        val rowKey = input.key.ifBlank { "test" }

        return try {
            val columnNames = input.columns.keys.joinToString(", ")
            val placeholders = input.columns.keys.joinToString(", ") { "?" }
            val query = "INSERT INTO $tableName (id, $columnNames) VALUES (?, $placeholders)"
            val values: List<Any> = listOf(rowKey) + input.columns.values
            cqlSession.execute(query, *values.toTypedArray())
            "Stored row successfully: $tableName $rowKey"
        } catch (e: Exception) {
            "Error storing row: ${e.message}"
        }
    }

    @Funq
    fun `retrieve-row`(input: RetrieveRequest): String {
        val tableName = input.table.ifBlank { "test" }
        val rowKey = input.key.ifBlank { "test" }
        val cols = input.columns.joinToString(", ")

        return try {
            val query = "SELECT $cols FROM $tableName WHERE id = ?"
            val row = cqlSession.execute(query, rowKey).one()
            if (row != null) {
                val data = input.columns.associateWith { col -> row.getObject(col) }
                "Retrieved row successfully: $data"
            } else {
                "Error retrieving row: no row found for key=$rowKey"
            }
        } catch (e: Exception) {
            "Error retrieving row: ${e.message}"
        }
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step1")
    fun `ws-01`(input: String, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val bytes = input.toByteArray(StandardCharsets.UTF_8)
        val stream = ByteArrayInputStream(bytes)

        return try {
            val res = minioClient.putObject(
                PutObjectArgs.builder()
                    .bucket(bucketName)
                    .`object`("step1")
                    .stream(stream, bytes.size.toLong(), -1)
                    .contentType("application/octet-stream")
                    .build()
            )
            "Stored file successfully: ${res.`object`()}"
        } catch (e: Exception) {
            "Error storing file: ${e.message}"
        }
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step2")
    fun `ws-02`(input: String?, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val objectName = "step1"

        val fileContent: ByteArray = try {
            minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket(bucketName)
                    .`object`(objectName)
                    .build()
            ).use { stream ->
                val buffer = ByteArrayOutputStream()
                stream.copyTo(buffer)
                buffer.toByteArray()
            }
        } catch (e: Exception) {
            return "Could not retrieve file: ${e.message}"
        }
        return try {
            val rowKey = "step2-${cloudEvent.id()}"
            cqlSession.execute(
                "INSERT INTO terraform_table (id, col_1, col_2) VALUES (?, ?, ?)",
                rowKey,
                String(fileContent),
                cloudEvent.id()
            )
            rowKey
        } catch (e: Exception) {
            "Error storing row: ${e.message}"
        }
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step3")
    fun `ws-03`(input: String?, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val objectName = "step1"

        val fileBytes = try {
            minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket(bucketName)
                    .`object`(objectName)
                    .build()
            ).use {
                it.readAllBytes()
            }
        } catch (e: Exception) {
            return "Could not retrieve file: ${e.message}"
        }
        val rowKey = input?.trim() ?: return "No input received"
        val row = try {
            cqlSession.execute("SELECT * FROM terraform_table WHERE id = ?", rowKey).one()
        } catch (e: Exception) {
            return "Error retrieving row: ${e.message}"
        } ?: return "Error retrieving row: no row found for key=$rowKey"

        val data = row.columnDefinitions.associate { def ->
            def.name.asInternal() to row.getObject(def.name)
        }
        return "Retrieved file and row successfully: $data, ${String(fileBytes)}"
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step1")
    fun `wc-01`(input: String, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val row = cqlSession.execute("SELECT col_1 FROM terraform_table WHERE id = ?", "counter").one()
        val counter = row?.getLong("col_1") ?: 0L
        require(counter <= 1000) { "Quota Counter is too large, quota exceeded" }
        return "Passed with quota $counter/1000 ($input)"
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "process")
    fun `wc-02`(input: String, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())

        // Simulate processing time between 500ms and 1500ms
        val delayMillis = Random.nextLong(500, 1500)
        Thread.sleep(delayMillis)

        log.info("Processed input after ${delayMillis}ms")

        return "Processed: $input"
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step1")
    fun `wc-03`(input: String, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val row = cqlSession.execute("SELECT col_1 FROM terraform_table WHERE id = ?", "counter").one()
        val counter = row?.getLong("col_1") ?: 0L
        val newValue = counter + 1
        cqlSession.execute("INSERT INTO terraform_table (id, col_1) VALUES (?, ?)", "counter", newValue)
        return "Successfully incremented counter to $newValue"
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "validated")
    fun `wsc-01`(input: CartUpdateRequest, @Context cloudEvent: CloudEvent<Any>): CartUpdateRequest {
        log.info("Validating cart update: {}", input)
        log.info("Received event: $cloudEvent")

        require(input.userId.isNotBlank()) { "userId must not be blank" }
        require(input.itemName.isNotBlank()) { "itemName must not be blank" }
        require(input.quantity >= 0) { "quantity must be zero or greater" }
        log.info("Validated: userId=${input.userId}, item=${input.itemName}, quantity=${input.quantity}")
        return input
    }


    @Funq
    @CloudEventMapping(trigger = "*", responseType = "updated")
    fun `wsc-02`(input: CartUpdateRequest, @Context cloudEvent: CloudEvent<Any>): CartUpdateRequest {
        log.info("Received event: $cloudEvent")
        val key = "$CART_PREFIX${input.userId}"

        val cart = try {
            minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket("terraform_bucket")
                    .`object`(key).build()
            ).use {
                Json.decodeFromStream<ShoppingCart>(it)
            }
        } catch (_: Exception) {
            ShoppingCart()
        }
        when (input.quantity) {
            0 -> {
                cart.items.remove(input.itemName)
                log.info("Removed '{}' from cart '{}'", input.itemName, input.userId)
            }

            else -> {
                cart.items[input.itemName] = input.quantity
                log.info("Set '{}' quantity to {} in cart '{}'", input.itemName, input.quantity, input.userId)
            }
        }
        val bytes = Json.encodeToString(cart).toByteArray()
        minioClient.putObject(
            PutObjectArgs.builder()
                .bucket("terraform_bucket").`object`(key)
                .stream(ByteArrayInputStream(bytes), bytes.size.toLong(), -1)
                .contentType("application/json").build()
        )
        return input
    }


    @Funq
    @CloudEventMapping(trigger = "*", responseType = "analyzed")
    fun `wsc-03`(input: CartUpdateRequest, @Context cloudEvent: CloudEvent<Any>): CartUpdateRequest {
        log.info("Received event: $cloudEvent")

        val cartKey = "${CART_PREFIX}${input.userId}"
        val analyticsKey = "$ANALYTICS_PREFIX${input.userId}"

        val cart = try {
            minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket("terraform_bucket")
                    .`object`(cartKey).build()
            ).use {
                Json.decodeFromStream<ShoppingCart>(it)
            }
        } catch (_: Exception) {
            ShoppingCart()
        }
        val row = cqlSession.execute("SELECT col_1 FROM terraform_table WHERE id = ?", analyticsKey).one()
        val analytics = if (row != null) {
            Json.decodeFromString<AnalyticsSummary>(row.getString("col_1")!!)
        } else {
            AnalyticsSummary()
        }

        val currentQty = cart.items[input.itemName] ?: 0
        val newQty = input.quantity
        val delta = when {
            newQty == 0 && currentQty > 0 -> -currentQty
            newQty == currentQty -> 0
            else -> newQty - currentQty
        }

        log.info("Delta for item '{}': {}", input.itemName, delta)
        analytics.totalInteractions += 1
        val previousAvg = analytics.averageItemsAdded
        val n = analytics.totalInteractions
        analytics.averageItemsAdded = previousAvg + ((delta - previousAvg) / n)

        cqlSession.execute(
            "INSERT INTO terraform_table (id, col_1) VALUES (?, ?)",
            analyticsKey,
            Json.encodeToString(analytics)
        )
        return input
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "enriched")
    fun `wsc-04`(input: CartUpdateRequest, @Context cloudEvent: CloudEvent<Any>): CartUpdateRequest {
        log.info("Enriching cart for user '{}': {}", input.userId, cloudEvent)

        val cartKey = "${CART_PREFIX}${input.userId}"
        val metadataKey = "$METADATA_PREFIX${input.userId}"

        val cart = try {
            minioClient.getObject(
                GetObjectArgs.builder()
                    .bucket("terraform_bucket")
                    .`object`(cartKey).build()
            ).use {
                Json.decodeFromStream<ShoppingCart>(it)
            }
        } catch (_: Exception) {
            ShoppingCart()
        }
        val totalItems = cart.items.values.sum()
        val estimate = when {
            totalItems == 0 -> "N/A"
            totalItems <= 3 -> "2–3 days"
            totalItems <= 10 -> "4–5 days"
            else -> "7-10 days"
        }

        val metadata = CartMetadata(deliveryEstimate = estimate)
        cqlSession.execute(
            "INSERT INTO terraform_table (id, col_1) VALUES (?, ?)",
            metadataKey,
            Json.encodeToString(metadata)
        )

        log.info("Stored metadata for '{}': {}", input.userId, metadata)
        return input
    }

}


data class StoreRequest(val name: String, val content: String)
data class StoreRowRequest(val table: String, val key: String, val columns: Map<String, String>)
data class RetrieveRequest(val table: String, val key: String, val columns: List<String>)

data class CartUpdateRequest(
    val userId: String,
    val itemName: String,
    val quantity: Int
)

@Serializable
@RegisterForReflection
data class ShoppingCart(
    val items: MutableMap<String, Int> = mutableMapOf(),
)

@Serializable
@RegisterForReflection
data class AnalyticsSummary(
    var totalInteractions: Int = 0,
    var averageItemsAdded: Double = 0.0,
)

@Serializable
@RegisterForReflection
data class CartMetadata(
    var deliveryEstimate: String? = null,
)