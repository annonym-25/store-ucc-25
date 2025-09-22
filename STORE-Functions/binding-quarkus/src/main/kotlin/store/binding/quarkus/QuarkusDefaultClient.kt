package store.binding.quarkus

import store.api.StoreClient
import store.core.DefaultStoreClient
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject

@ApplicationScoped
class QuarkusDefaultClient @Inject constructor(
    backend: QuarkusNetworkStorageBackend,
) : StoreClient by DefaultStoreClient(backend)