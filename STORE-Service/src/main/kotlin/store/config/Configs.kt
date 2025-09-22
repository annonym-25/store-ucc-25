package store.config

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
data class StorageProvidersWrapper(
    val providers: List<JsonObject>
)

@Serializable
sealed interface ProviderConfig {
    val type: String
}

const val MINIO_PROVIDER_NAME = "minio"

@Serializable
@SerialName(MINIO_PROVIDER_NAME)
data class MinioConfig(
    override val type: String = MINIO_PROVIDER_NAME,
    val endpoint: String,
    val accessKey: String,
    val secretKey: String,
    val useSSL: Boolean
) : ProviderConfig

const val CASSANDRA_PROVIDER_NAME = "cassandra"

@Serializable
@SerialName(CASSANDRA_PROVIDER_NAME)
data class CassandraConfig(
    override val type: String = CASSANDRA_PROVIDER_NAME,
    val hosts: String,
    val keyspace: String,
    val port: String,
    val username: String?,
    val password: String?,
    val consistency: String,
    val protoVersion: String,
    val connectTimeout: String,
    val useSSL: String,
    val localDatacenter: String,
) : ProviderConfig

fun loadStorageProviderConfigsFromEnv(): Map<String, ProviderConfig> {
    val rawJson = System.getenv("STORAGE_PROVIDERS")
        ?: error("STORAGE_PROVIDERS env var not set")

    val json = Json { ignoreUnknownKeys = true }

    val wrapper = json.decodeFromString<StorageProvidersWrapper>(rawJson)

    return wrapper.providers
        .mapNotNull { obj ->
            val type = obj["type"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            val config: ProviderConfig = when (type) {
                MINIO_PROVIDER_NAME -> json.decodeFromJsonElement<MinioConfig>(obj)
                CASSANDRA_PROVIDER_NAME -> json.decodeFromJsonElement<CassandraConfig>(obj)
                else -> error("Unsupported provider type: $type")
            }
            type to config
        }
        .toMap()
}
