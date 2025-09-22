package store.key

import java.util.concurrent.ConcurrentHashMap

class InMemoryMetadataStore : MetadataStore {

    private val store: ConcurrentHashMap<Key, MutableMap<String, String>> = ConcurrentHashMap()

    override fun setMetadata(key: Key, field: String, value: String) {
        store.compute(key) { _, current ->
            val updated = current ?: mutableMapOf()
            updated[field] = value
            updated
        }
    }

    override fun setMetadata(key: Key, metadata: Map<String, String>) {
        store.compute(key) { _, current ->
            val updated = current ?: mutableMapOf()
            updated.putAll(metadata)
            updated
        }
    }

    override fun getMetadata(key: Key): Map<String, String>? {
        return store[key]?.toMap()
    }

    override fun getMetadataField(key: Key, field: String): String? {
        return store[key]?.get(field)
    }

    override fun removeMetadata(key: Key): Boolean {
        return store.remove(key) != null
    }

    override fun removeMetadataField(key: Key, field: String): Boolean {
        return store[key]?.remove(field) != null
    }

    override fun listKeys(): Set<Key> {
        return store.keys
    }
}