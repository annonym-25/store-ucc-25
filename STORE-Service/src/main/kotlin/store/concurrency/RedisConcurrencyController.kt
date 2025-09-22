package store.concurrency

import io.quarkus.redis.datasource.keys.KeyCommands
import io.quarkus.redis.datasource.value.ValueCommands
import io.quarkus.redis.runtime.datasource.BlockingRedisDataSourceImpl
import store.key.Key

class RedisConcurrencyController(
    private val redis: BlockingRedisDataSourceImpl
) : ConcurrencyController {

    private val commands: ValueCommands<String, String> by lazy {
        redis.value(String::class.java)
    }
    private val keyCommands: KeyCommands<String> by lazy {
        redis.key(String::class.java)
    }

    private fun versionKey(key: Key): String = "concurrency:${key.encoded()}:version"
    private fun lockKey(key: Key): String = "concurrency:${key.encoded()}:lock"

    override fun getVersion(key: Key): Long {
        return commands[(versionKey(key))]?.toLongOrNull() ?: 0
    }

    override fun isVersionMatch(key: Key, expectedVersion: Long): Boolean {
        val current = getVersion(key)
        return current == expectedVersion
    }

    override fun acquireLock(key: Key, ttlMillis: Long): Boolean {
        val keyName = lockKey(key)
        if (!commands.setnx(keyName, "locked")) {
            return false
        }
        keyCommands.pexpire(keyName, ttlMillis)
        return true
    }

    override fun releaseLock(key: Key): Boolean {
        keyCommands.del(lockKey(key))
        return true
    }

    override fun updateVersion(key: Key, newVersion: Long) {
        commands[versionKey(key)] = newVersion.toString()
    }
}