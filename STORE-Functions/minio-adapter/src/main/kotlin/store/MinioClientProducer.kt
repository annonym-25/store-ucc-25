package store

import store.api.StoreClient
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton

@ApplicationScoped
class MinioClientProducer {
    @Produces
    @Singleton
    fun locator(client: StoreClient): MinioClient {
        return MinioClientAdapter(client)
    }
}