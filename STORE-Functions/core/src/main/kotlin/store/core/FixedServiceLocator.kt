package store.core

/**
 * Returns a fixed service location
 * Useful in testing and in case the STORE is globally addressable.
 * i.e. a global instance via HTTPS
 */
class FixedServiceLocator(
    private val location: String
) : ServiceLocator {

    override fun locate(): String {
        return location
    }
}
