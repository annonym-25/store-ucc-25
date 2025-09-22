package store.api

import kotlin.reflect.KClass

/**
 * Provides a map-like interface to interacting with STORE
 *
 * put and get methods are blocking and may include retry mechanisms
 * in case of temporary or concurrency failure.
 *
 * The map should handle String and Long types.
 * The primary type is String and some convenience methods for handling Long keys are added.
 *
 */
interface StoreMap {

    /**
     * Returns the value corresponding to the given [key] as a `Long`,
     * or [defaultValue] if such a key is not present in the map.
     */
    fun <T : Any> getOrDefault(clazz: KClass<T>, key: Long, defaultValue: T): T =
        getOrDefault(clazz, key.toString(), defaultValue)

    fun <T : Any> getOrDefault(clazz: KClass<T>, key: String, defaultValue: T): T

    /**
     * Associates the specified [value] with the specified [key] as a [Long] in the map.
     *
     * @return the previous value associated with the key, or `null` if the key was not present in the map.
     */
    fun <T> put(key: Long, value: T): Any? = put(key.toString(), value)

    fun <T> put(key: String, value: T): Any?


    /**
     * Associates the specified [value] with the specified [key] in the map.
     * Additionally, the security level can be specified.
     *
     * @return the previous value associated with the key, or `null` if the key was not present in the map.
     */
    fun <T> put(key: String, value: T, securityLevel: SecurityLevel, customIdentities: List<Identity>? = null): Any?

    /**
     * Associates the specified [value] with the specified [key] as a [Long] in the map.
     * Additionally, the security level can be specified.
     *
     * @return the previous value associated with the key, or `null` if the key was not present in the map.
     */
    fun <T> put(key: Long, value: T, securityLevel: SecurityLevel): Any? = put(key.toString(), value, securityLevel)


    fun <T : Any> get(clazz: KClass<T>, key: String): T?

    fun <T : Any> get(clazz: KClass<T>, key: Long): T? = get(clazz, key.toString())

    /**
     * Returns a version number for a queried [key].
     * This key must have already been queried via get beforehand.
     * The returned version number may not be the most recent but is guaranteed to be the most recent
     * in the context of the map (i.e if the version changes remotely a get operation updates the version locally)
     */
    fun version(key: String): Long?

}

inline fun <reified T : Any> StoreMap.getOrDefault(key: Long, defaultValue: T): T {
    return this.getOrDefault(T::class, key.toString(), defaultValue)
}

inline fun <reified T : Any> StoreMap.getOrDefault(key: String, defaultValue: T): T {
    return this.getOrDefault(T::class, key, defaultValue)
}

inline fun <reified T : Any> StoreMap.get(key: Long): T? {
    return this.get(T::class, key)
}

inline fun <reified T : Any> StoreMap.get(key: String): T? {
    return this.get(T::class, key)
}

