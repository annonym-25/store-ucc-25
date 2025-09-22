package store.api

/**
 * An identity is who an entity is. This can be an individual identification or a workflow identification.
 */
interface Identity {

    /**
     * Some identifying value. We recommend URN-ish identifier strings
     */
    fun value(): String

    /**
     * String representation
     * This is mostly here to provide better integration with the Kotlin delegate pattern
     */
    override fun toString(): String
}