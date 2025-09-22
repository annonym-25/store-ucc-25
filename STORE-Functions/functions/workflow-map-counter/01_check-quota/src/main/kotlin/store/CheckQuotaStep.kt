package store

import store.api.StoreMap
import store.api.get
import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import jakarta.inject.Inject
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class CheckQuotaStep {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Inject
    lateinit var map: StoreMap

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "step1")
    fun store(input: String, @Context cloudEvent: CloudEvent<Any>): String {
        log.info(cloudEvent.toString())
        val counter = map.get<Long>("quotaCounter") ?: 0L
        require(counter <= 1000) {
            throw IllegalArgumentException("Quota Counter is too large, quota exceeded")
        }
        return "Passed with quota $counter/1000 ($input)"
    }
}