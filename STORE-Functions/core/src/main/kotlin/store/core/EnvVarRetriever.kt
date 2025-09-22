package store.core

class EnvVarRetriever {

    fun retrieve(envVarName: String): String {
        val value = System.getenv(envVarName)?.takeIf { it.isNotBlank() }
            ?: throw NotLocatableException("Environment variable '$envVarName' is not set or is empty")
        return value
    }
}