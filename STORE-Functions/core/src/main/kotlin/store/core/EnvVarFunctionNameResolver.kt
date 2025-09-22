package store.core

class EnvVarFunctionNameResolver(
    private val envVarName: String = "STORE_FUNCTION_NAME",
    private val envVarRetriever: EnvVarRetriever = EnvVarRetriever()
) : FunctionNameResolver {
    override fun getName(): String {
        return envVarRetriever.retrieve(envVarName)
    }
}