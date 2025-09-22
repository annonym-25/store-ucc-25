package store

import io.quarkus.funqy.Context
import io.quarkus.funqy.Funq
import io.quarkus.funqy.knative.events.CloudEvent
import io.quarkus.funqy.knative.events.CloudEventMapping
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class ValidateCartStep {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Funq
    @CloudEventMapping(trigger = "*", responseType = "validated")
    fun validate(input: CartUpdateRequest, @Context cloudEvent: CloudEvent<Any>): CartUpdateRequest {
        log.info("Validating cart update: {}", input)
        log.info("Received event: $cloudEvent")

        require(input.userId.isNotBlank()) { "userId must not be blank" }
        require(input.itemName.isNotBlank()) { "itemName must not be blank" }
        require(input.quantity >= 0) { "quantity must be zero or greater" }
        log.info("Validated: userId=${input.userId}, item=${input.itemName}, quantity=${input.quantity}")
        return input
    }
}

data class CartUpdateRequest(
    val userId: String,
    val itemName: String,
    val quantity: Int
)


