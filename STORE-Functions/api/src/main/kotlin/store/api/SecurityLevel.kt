package store.api

/**
 * This enum describes the different permission levels that can be assigned when storing something.
 * By default, the least privilege principle is followed.
 * This means standalone functions default to FUNCTION and workflow-triggered functions default to WORKFLOW_EXECUTION
 */
enum class SecurityLevel {
    /**
     * Anyone can access this thing via the STORE-API
     * Examples are things that can be publicly accessed or should be accessible by arbitrary functions.
     * Use this level only after thinking who should be able to read the data.
     */
    PUBLIC,

    /**
     * Only (potentially different) invocations of the same function can access this thing via the STORE-API
     * This is the default SecurityLevel for functions.
     */
    FUNCTION,

    /**
     * Only (potentially different) invocations of any function belonging to the same workflow as this function can access this thing via the STORE-API
     * An example Use-Case is caches that need to be accessed by different invocations of a workflow
     */
    WORKFLOW,

    /**
     * Only invocations of functions belonging to the same workflow execution as this function can access this thing via the STORE-API.
     * This is the default SecurityLevel for functions belonging to a workflow.
     * An example Use-Case is data passing between functions.
     */
    WORKFLOW_EXECUTION,

    /**
     * Only others matching the specified Identities can access this thing via the STORE-API
     * Use this with caution, as you will need to manually maintain the security configuration.
     * It is important to also include oneself in the permitted entities.
     */
    CUSTOM
}