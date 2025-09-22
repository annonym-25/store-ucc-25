package store.auth

interface PermissionStore {

    /**
     * Stores the permissions for a given key (e.g., filename or row ID).
     */
    fun put(key: String, permissions: StoredPermissions)

    /**
     * Retrieves the permissions for a given key.
     * Returns null if no permissions are set.
     */
    fun get(key: String): StoredPermissions?

    /**
     * Checks if permissions exist for a given key.
     */
    fun contains(key: String): Boolean
}