package store.key

/**
 * An interface to encode keys for global identification.
 * This ensures for example that no unintentional collisions happen.
 * If special separator chars are used, make sure to replace them in the raw input (so no potentially intentional collision attacks are possible)
 */
fun interface Key {
    fun encoded(): String
}