package store.binding.quarkus

import com.fasterxml.jackson.core.StreamReadConstraints
import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.module.kotlin.KotlinModule
import io.quarkus.jackson.ObjectMapperCustomizer
import jakarta.inject.Singleton


@Singleton
class StoreObjectMapperCustomizer : ObjectMapperCustomizer {

    override fun customize(objectMapper: ObjectMapper) {
        val constraints = StreamReadConstraints.builder()
            .maxDocumentLength(200000000)
            .maxStringLength(200000000)
            .build()
        objectMapper.registerModule(KotlinModule.Builder().build())
        objectMapper.factory.setStreamReadConstraints(constraints)
    }
}