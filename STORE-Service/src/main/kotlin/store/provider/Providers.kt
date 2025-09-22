package store.provider

import io.opentelemetry.api.trace.Tracer
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.ws.rs.NotFoundException
import store.config.CassandraConfig
import store.config.MinioConfig
import store.config.ProviderConfigRegistry

class Providers {

    @Produces
    @ApplicationScoped
    fun minioProvider(registry: ProviderConfigRegistry, tracer: Tracer): MinioProvider {
        val providerConfig = registry.getConfigByType<MinioConfig>()
            ?: throw NotFoundException("Provider 'minio' not found")

        return MinioProvider(providerConfig, tracer)
    }

    @Produces
    @ApplicationScoped
    fun cassandraProvider(registry: ProviderConfigRegistry, tracer: Tracer): CassandraProvider {
        val providerConfig = registry.getConfigByType<CassandraConfig>()
            ?: throw NotFoundException("Provider 'cassandra' not found")

        return CassandraProvider(providerConfig, tracer)
    }
}