package store.binding.quarkus

import store.core.EnvVarFunctionNameResolver
import store.core.EnvVarWorkflowNameResolver
import store.core.FunctionNameResolver
import store.core.WorkflowNameResolver
import jakarta.enterprise.context.ApplicationScoped
import jakarta.enterprise.inject.Produces
import jakarta.inject.Singleton

@ApplicationScoped
class NamingProducers {

    @Produces
    @Singleton
    fun functionName(): FunctionNameResolver {
        return EnvVarFunctionNameResolver()
    }

    @Produces
    @Singleton
    fun workflowName(): WorkflowNameResolver {
        return EnvVarWorkflowNameResolver()
    }
}