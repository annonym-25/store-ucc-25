package store.concurrency

import io.quarkus.redis.runtime.datasource.BlockingRedisDataSourceImpl
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton


@ApplicationScoped
class ConcurrencyControllerProducer {
    @Produces
    @Singleton
    fun produceConcurrencyController(
        redis: BlockingRedisDataSourceImpl?
    ): ConcurrencyController {
        return if (redis != null) {
            RedisConcurrencyController(redis)
        } else {
            InMemoryConcurrencyController()
        }
    }
}
