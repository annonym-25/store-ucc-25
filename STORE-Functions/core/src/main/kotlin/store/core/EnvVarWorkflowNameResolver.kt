package store.core

class EnvVarWorkflowNameResolver(
    private val envVarName: String = "STORE_WORKFLOW_NAME",
    private val envVarRetriever: EnvVarRetriever = EnvVarRetriever()
) : WorkflowNameResolver {
    override fun getWorkflowName(): String? {
        return try {
            envVarRetriever.retrieve(envVarName)
        } catch (_: NotLocatableException) {
            //Not locatable is ok because workflow name is optional
            null;
        }
    }
}