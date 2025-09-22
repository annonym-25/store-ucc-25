package store.binding.quarkus

import store.api.SecurityLevel
import store.core.WorkflowNameResolver
import jakarta.enterprise.context.ApplicationScoped
import jakarta.inject.Inject

fun interface SecurityDefaults {
    fun get(): SecurityLevel
}

/**
 * Allows manually defining security defaults. Use with care
 */
class ManualSecurityDefaults(private val value: SecurityLevel) : SecurityDefaults {
    override fun get(): SecurityLevel {
        return value
    }
}


/**
 * Implements the default security policy like described in the API
 */
@ApplicationScoped
class EnvBasedSecurityDefaults @Inject constructor(
    private val workflowNameResolver: WorkflowNameResolver
) : SecurityDefaults {
    override fun get(): SecurityLevel {
        return if (workflowNameResolver.getWorkflowName() != null) SecurityLevel.WORKFLOW_EXECUTION else SecurityLevel.FUNCTION
    }
}