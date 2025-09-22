package store.core

import store.api.*
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.InternalSerializationApi
import kotlinx.serialization.SerializationStrategy
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.serializer
import java.util.concurrent.ConcurrentHashMap
import kotlin.reflect.KClass

/**
 * Default implementation of the StoreMap interface using a StoreClient.
 */
class DefaultStoreMap(val storeClient: StoreClient) : StoreMap {

    /**
     * Used for internal concurrency handling.
     * If a key is queried and then put, the concurrency handling is activated by default.
     */
    private val versionMap = ConcurrentHashMap<String, Long>()

    @OptIn(ExperimentalSerializationApi::class)
    val cbor = Cbor { }
    override fun <T : Any> getOrDefault(clazz: KClass<T>, key: String, defaultValue: T): T {
        return get(clazz, key) ?: defaultValue
    }

    @OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
    override fun <T> put(key: String, value: T): T? {
        //The cast is Necessary for this to compile.
        val bytes = cbor.encodeToByteArray(value!!::class.serializer() as SerializationStrategy<T>, value)
        val res = storeClient.store {
            this.key = key
            data = bytes
            version = versionMap[key]
        }
        res.version?.let { versionMap.put(key, it) }
        return null
    }

    @OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
    override fun <T> put(
        key: String,
        value: T,
        securityLevel: SecurityLevel,
        customIdentities: List<Identity>?
    ): T? {
        //Necessary for this to compile.
        val bytes = cbor.encodeToByteArray(value!!::class.serializer() as SerializationStrategy<T>, value)
        val res = storeClient.store {
            this.key = key
            data = bytes
            this.securityLevel = securityLevel
            this.customIdentities = customIdentities
            version = versionMap[key]
        }
        res.version?.let { versionMap.put(key, it) }
        return null
    }

    @OptIn(ExperimentalSerializationApi::class, InternalSerializationApi::class)
    override fun <T : Any> get(clazz: KClass<T>, key: String): T? {
        val value = storeClient.retrieve(key)
        val content = value.data
        value.version?.let { versionMap.put(key, it) }
        return when (content) {
            is ByteArray -> {
                cbor.decodeFromByteArray(clazz.serializer(), content)
            }

            else -> null
        }
    }

    override fun version(key: String): Long? {
        return versionMap[key]
    }
}





