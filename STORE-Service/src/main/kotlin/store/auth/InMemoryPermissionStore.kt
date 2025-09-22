package store.auth

import java.util.concurrent.ConcurrentHashMap


class InMemoryPermissionStore : PermissionStore {

    private val store = ConcurrentHashMap<String, StoredPermissions>()

    override fun put(key: String, permissions: StoredPermissions) {
        store[key] = permissions
    }

    override fun get(key: String): StoredPermissions? {
        return store[key]
    }

    override fun contains(key: String): Boolean {
        return store.containsKey(key)
    }
}