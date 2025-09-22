package store

import store.api.SecurityLevel
import store.api.StoreMap
import store.api.get
import store.binding.quarkus.DefaultSecurityLevel
import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import jakarta.inject.Inject
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class IncrementUsageStep {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Inject
    @DefaultSecurityLevel(SecurityLevel.WORKFLOW)
    lateinit var map: StoreMap

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step1")
    fun increment(input: String, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val counter = map.get<Long>("quotaCounter") ?: 0L
        map.put("quotaCounter", counter + 1)
        return "Successfully incremented counter to ${counter + 1}"
    }

    @Funq
    fun demo(input: String): String {
        val counter = map.get<Long>("counter") ?: 0L
        map.put("counter", counter + 1)

        var longKeyCounter = map.get<Long>(1) ?: 0L
        longKeyCounter *= 2
        map.put(1, longKeyCounter)
        return "Success: ${counter + 1}, $longKeyCounter"
    }
}