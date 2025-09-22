package store.core

/**
 * Abstraction over different kinds of service locations.
 * This can be addresses or DNS names or types of in-memory storage etc.
 * @throws NotLocatableException in case no location of the STORE can be determined
 */
fun interface ServiceLocator {
    fun locate(): String
}