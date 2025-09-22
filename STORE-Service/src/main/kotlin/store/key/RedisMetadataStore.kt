package store.key

import io.quarkus.redis.datasource.hash.HashCommands
import io.quarkus.redis.runtime.datasource.BlockingRedisDataSourceImpl

class RedisMetadataStore(private val redis: BlockingRedisDataSourceImpl) : MetadataStore {

    private val hashCommands: HashCommands<String, String, String> = redis.hash(String::class.java)

    private fun redisKey(key: Key): String = "metadata:${key.encoded()}"

    override fun setMetadata(key: Key, field: String, value: String) {
        hashCommands.hset(redisKey(key), field, value)
    }

    override fun setMetadata(key: Key, metadata: Map<String, String>) {
        if (metadata.isNotEmpty()) {
            hashCommands.hset(redisKey(key), metadata)
        }
    }

    override fun getMetadata(key: Key): Map<String, String>? {
        return hashCommands.hgetall(redisKey(key)).takeIf { it.isNotEmpty() }
    }

    override fun getMetadataField(key: Key, field: String): String? {
        return hashCommands.hget(redisKey(key), field)
    }

    override fun removeMetadata(key: Key): Boolean {
        val fields = hashCommands.hkeys(redisKey(key))
        if (fields.isEmpty()) return false
        hashCommands.hdel(redisKey(key), *fields.toTypedArray())
        return true
    }

    override fun removeMetadataField(key: Key, field: String): Boolean {
        return hashCommands.hdel(redisKey(key), field) > 0
    }

    override fun listKeys(): Set<Key> {
        throw UnsupportedOperationException("Listing keys is not supported without Redis key indexing")
    }
}