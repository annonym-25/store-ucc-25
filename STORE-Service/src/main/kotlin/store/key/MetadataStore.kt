package store.key;

/**
 * A generic metadata store that holds key-value metadata for each key.
 * Keys are uniquely identified by [Key], and each key maps to a flat map of string metadata.
 */
interface MetadataStore {

    /**
     * Sets or replaces a single metadata value for a key.
     */
    fun setMetadata(key: Key, field: String, value: String)

    /**
     * Sets or replaces multiple metadata values for a key.
     */
    fun setMetadata(key: Key, metadata: Map<String, String>)

    /**
     * Retrieves all metadata values for a key.
     */
    fun getMetadata(key: Key): Map<String, String>?

    /**
     * Retrieves a single metadata field for a key.
     */
    fun getMetadataField(key: Key, field: String): String?

    /**
     * Removes all metadata for a key.
     */
    fun removeMetadata(key: Key): Boolean

    /**
     * Removes a specific metadata field for a key.
     */
    fun removeMetadataField(key: Key, field: String): Boolean

    /**
     * Lists all keys currently tracked (optional, depending on implementation).
     */
    fun listKeys(): Set<Key>
}