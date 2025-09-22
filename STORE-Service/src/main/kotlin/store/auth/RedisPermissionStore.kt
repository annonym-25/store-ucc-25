package store.auth

import io.quarkus.redis.datasource.RedisDataSource
import io.quarkus.redis.datasource.value.ValueCommands


class RedisPermissionStore(private val redisDataSource: RedisDataSource) : PermissionStore {

    val commands: ValueCommands<String?, StoredPermissions?>? by lazy { redisDataSource.value(StoredPermissions::class.java) }

    override fun put(key: String, permissions: StoredPermissions) {
        commands?.set(key, permissions)
    }

    override fun get(key: String): StoredPermissions? {
        return commands?.get(key)
    }

    override fun contains(key: String): Boolean {
        return commands?.get(key) != null
    }
}