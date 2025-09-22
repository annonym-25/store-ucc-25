package store.binding.quarkus

import store.core.EnvVarServiceLocator
import store.core.ServiceLocator
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton

@ApplicationScoped
class ServiceLocatorProducer {
    @Produces
    @Singleton
    fun locator(): ServiceLocator {
        return EnvVarServiceLocator()
    }
}