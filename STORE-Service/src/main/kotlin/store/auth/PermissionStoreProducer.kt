package store.auth

import io.quarkus.redis.runtime.datasource.BlockingRedisDataSourceImpl
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton


@Singleton
class PermissionStoreProducer {

    @Produces
    @Singleton
    fun producePermissionStore(
        redis: BlockingRedisDataSourceImpl?
    ): PermissionStore {
        return if (redis != null) {
            RedisPermissionStore(redis)
        } else {
            InMemoryPermissionStore()
        }
    }
}

