package store.binding.quarkus

import io.vertx.ext.web.client.WebClientOptions
import io.vertx.mutiny.core.Vertx
import io.vertx.mutiny.ext.web.client.WebClient
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton

@ApplicationScoped
class WebClientProducer {

    @Produces
    @Singleton
    fun createWebClient(vertx: Vertx): WebClient {
        //increase pool size to enable more concurrency
        return WebClient.create(vertx, WebClientOptions().apply { maxPoolSize = 1000000; })
    }
}