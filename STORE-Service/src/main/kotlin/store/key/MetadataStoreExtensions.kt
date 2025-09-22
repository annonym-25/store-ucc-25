package store.key

import store.provider.Provider

private const val PROVIDER_FIELD = "provider"

/**
 * Assigns the given [Provider] to the given key.
 */
fun MetadataStore.assignProvider(key: Key, provider: Provider) {
    this.setMetadata(key, PROVIDER_FIELD, provider.name())
}

/**
 * Retrieves the assigned provider name for the key, or null if not set.
 */
fun MetadataStore.getAssignedProviderName(key: Key): String? {
    return this.getMetadataField(key, PROVIDER_FIELD)
}

/**
 * Returns true if the key is currently assigned to the given [Provider].
 */
fun MetadataStore.isKeyAssignedToProvider(key: Key, provider: Provider): Boolean {
    return this.getAssignedProviderName(key) == provider.name()
}

/**
 * Asserts that the key is either unassigned or assigned to the expected [Provider].
 * Throws [ProviderMismatchException] otherwise.
 */
fun MetadataStore.assertProviderMatches(key: Key, expectedProvider: Provider) {
    val actual = this.getAssignedProviderName(key)
    val expected = expectedProvider.name()
    if (actual != null && actual != expected) {
        throw ProviderMismatchException(key, expected, actual)
    }
}

/**
 * Removes the provider assignment from the key.
 */
fun MetadataStore.clearProvider(key: Key) {
    this.removeMetadataField(key, PROVIDER_FIELD)
}

class ProviderMismatchException(
    val key: Key,
    val expected: String,
    val actual: String
) : RuntimeException("Key '$key' is assigned to provider '$actual' but was accessed by '$expected'")