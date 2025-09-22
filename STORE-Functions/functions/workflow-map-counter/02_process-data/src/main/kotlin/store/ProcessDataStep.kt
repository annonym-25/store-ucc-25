package store

import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import kotlin.random.Random

class ProcessDataStep {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "process")
    fun processData(input: String, @Context cloudEvent: CloudEvent<Any>): String {
        log.info("Received event: $cloudEvent")

        // Simulate processing time between 500ms and 1500ms
        val delayMillis = Random.nextLong(500, 1500)
        Thread.sleep(delayMillis)

        log.info("Processed input after ${delayMillis}ms")

        return "Processed: $input"
    }
}