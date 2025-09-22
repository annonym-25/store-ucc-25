package store.config

import jakarta.enterprise.context.ApplicationScoped

@ApplicationScoped
class ProviderConfigRegistry {

    // Lazy-initialized cache of provider configs
    private val configsByType: Map<String, ProviderConfig> by lazy {
        loadStorageProviderConfigsFromEnv()
    }

    fun getConfigs(): Collection<ProviderConfig> = configsByType.values

    fun getConfigByType(type: String): ProviderConfig? = configsByType[type]

    //Not sure if this is optimal
    final inline fun <reified T : ProviderConfig> getConfigByType(): T? {
        return getConfigs()
            .firstOrNull { it is T } as? T
    }

}