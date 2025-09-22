package store.api

class WorkflowIdentity(
    val workflowName: String,
    val instanceId: String,
    val initiatedBy: String = "STORE"
) : Identity by UrnIdentity(
    namespace = "workflow",
    parts = listOf(workflowName, instanceId, initiatedBy)
) {
    companion object {
        fun parse(urn: String): WorkflowIdentity {
            val (ns, parts) = UrnIdentity.parse(urn)
            require(ns == "workflow") { "Expected 'workflow' namespace, got '$ns'" }
            require(parts.size == 3) {
                "WorkflowIdentity requires 3 parts"
            }
            return WorkflowIdentity(parts[0], parts[1], parts[2])
        }
    }
}