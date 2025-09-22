package store.redis

import io.quarkus.redis.runtime.datasource.BlockingRedisDataSourceImpl
import io.vertx.mutiny.core.Vertx
import io.vertx.mutiny.redis.client.Redis
import io.vertx.mutiny.redis.client.RedisAPI
import io.vertx.redis.client.RedisOptions
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton
import org.eclipse.microprofile.config.ConfigProvider
import java.time.Duration

@ApplicationScoped
class RedisClientProducer {

    @Produces
    @Singleton
    fun produceRedisDataSource(vertx: Vertx): BlockingRedisDataSourceImpl? {
        val config = ConfigProvider.getConfig()
        val redisHost = config.getOptionalValue("REDIS_HOST", String::class.java)
        val redisPort = config.getOptionalValue("REDIS_PORT", String::class.java)

        if (redisHost.isEmpty || redisPort.isEmpty) return null

        val connectionString = "redis://${redisHost.get()}:${redisPort.get()}"
        val options = RedisOptions()
            .addConnectionString(connectionString)
            .setMaxPoolSize(1000000) //increased due to overload during testing
            .setMaxPoolWaiting(0) //for easier identification of bottlenecks. This should not be 0 in production
        val redisClient = Redis.createClient(vertx, options)
        val redisAPI = RedisAPI.api(redisClient)
        val timeout = Duration.ofSeconds(5)

        return BlockingRedisDataSourceImpl(vertx, redisClient, redisAPI, timeout)
    }
}