package store.binding.quarkus

import store.api.IdentityResolver
import store.api.SecurityLevel
import store.api.StoreClient
import store.api.StoreMap
import store.core.DefaultStoreClient
import store.core.DefaultStoreMap
import store.core.ServiceLocator
import io.vertx.mutiny.ext.web.client.WebClient
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Provider

@ApplicationScoped
class StoreMapProducer {

    /**
     * A little cheesy but this should be a fine way to produce different instances of the map depending on the default
     * security level that was chosen. Might be good to refactor the internals to a factory in the future.
     */
    @Produces
    @DefaultSecurityLevel(SecurityLevel.PUBLIC)
    fun producePublicStoreMap(
        client: WebClient,
        identityResolver: Provider<IdentityResolver>, //request scoped internally
        locator: ServiceLocator
    ): StoreMap {
        //local defaults (overridden by qualifier)
        val defaults = ManualSecurityDefaults(SecurityLevel.PUBLIC)
        return DefaultStoreMap(
            DefaultStoreClient(
                QuarkusNetworkStorageBackend(
                    client,
                    defaults,
                    identityResolver,
                    locator
                )
            )
        )
    }

    /**
     * A little cheesy but this should be a fine way to produce different instances of the map depending on the default
     * security level that was chosen. Might be good to refactor the internals to a factory in the future.
     */
    @Produces
    @DefaultSecurityLevel(SecurityLevel.FUNCTION)
    fun produceFunctionStoreMap(
        client: WebClient,
        identityResolver: Provider<IdentityResolver>, //request scoped internally
        locator: ServiceLocator
    ): StoreMap {
        //local defaults (overridden by qualifier)
        val defaults = ManualSecurityDefaults(SecurityLevel.FUNCTION)
        return DefaultStoreMap(
            DefaultStoreClient(
                QuarkusNetworkStorageBackend(
                    client,
                    defaults,
                    identityResolver,
                    locator
                )
            )
        )
    }

    /**
     * A little cheesy but this should be a fine way to produce different instances of the map depending on the default
     * security level that was chosen. Might be good to refactor the internals to a factory in the future.
     */
    @Produces
    @DefaultSecurityLevel(SecurityLevel.WORKFLOW)
    fun produceWorkflowStoreMap(
        client: WebClient,
        identityResolver: Provider<IdentityResolver>, //request scoped internally
        locator: ServiceLocator
    ): StoreMap {
        //local defaults (overridden by qualifier)
        val defaults = ManualSecurityDefaults(SecurityLevel.WORKFLOW)
        return DefaultStoreMap(
            DefaultStoreClient(
                QuarkusNetworkStorageBackend(
                    client,
                    defaults,
                    identityResolver,
                    locator
                )
            )
        )
    }

    /**
     * A little cheesy but this should be a fine way to produce different instances of the map depending on the default
     * security level that was chosen. Might be good to refactor the internals to a factory in the future.
     */
    @Produces
    @DefaultSecurityLevel(SecurityLevel.WORKFLOW_EXECUTION)
    fun produceWorkflowExecutionStoreMap(
        client: WebClient,
        identityResolver: Provider<IdentityResolver>, //request scoped internally
        locator: ServiceLocator
    ): StoreMap {
        //local defaults (overridden by qualifier)
        val defaults = ManualSecurityDefaults(SecurityLevel.WORKFLOW_EXECUTION)
        return DefaultStoreMap(
            DefaultStoreClient(
                QuarkusNetworkStorageBackend(
                    client,
                    defaults,
                    identityResolver,
                    locator
                )
            )
        )
    }


    @Produces
    fun produceDefaultStoreMap(
        storeClient: StoreClient
    ): StoreMap {
        return DefaultStoreMap(storeClient)
    }
}