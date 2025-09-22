package store.core

/**
 * Resolves the function name from somewhere
 * This name should be unique in the underlying system and be persistent across redeployments
 */
fun interface FunctionNameResolver {

    fun getName(): String

}