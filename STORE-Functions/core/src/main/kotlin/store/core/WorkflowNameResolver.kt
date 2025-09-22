package store.core

/**
 * Resolves the workflow name from somewhere
 * This name should be unique in the underlying system and be persistent across redeployments
 */
fun interface WorkflowNameResolver {

    fun getWorkflowName(): String?

}