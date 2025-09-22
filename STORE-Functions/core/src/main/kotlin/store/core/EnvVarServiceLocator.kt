package store.core

class EnvVarServiceLocator(
    private val envVarName: String = "STORE_SERVICE_URL",
    private val envVarRetriever: EnvVarRetriever = EnvVarRetriever(),
) : ServiceLocator {

    override fun locate(): String {
        return envVarRetriever.retrieve(envVarName)
    }
}