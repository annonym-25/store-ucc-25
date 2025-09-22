package store.key

import io.quarkus.redis.runtime.datasource.BlockingRedisDataSourceImpl
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton


@ApplicationScoped
class MetadataStoreProducer {

    @Produces
    @Singleton
    fun produceMetadataStore(
        redis: BlockingRedisDataSourceImpl?
    ): MetadataStore {
        return if (redis != null) {
            RedisMetadataStore(redis)
        } else {
            InMemoryMetadataStore()
        }
    }
}