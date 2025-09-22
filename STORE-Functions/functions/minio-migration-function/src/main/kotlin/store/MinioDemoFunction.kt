package store

import io.minio.GetObjectArgs
import io.minio.MinioClient
import io.minio.PutObjectArgs
import io.quarkus.funqy.Funq
import jakarta.inject.Inject
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets


class MinioDemoFunction {

    companion object {
        val log: Logger = LoggerFactory.getLogger(this::class.java.name)
    }

    @Inject
    lateinit var minioClient: MinioClient

    private val bucketName = "faas-bucket"

    @Funq
    fun storeAndRetrieve(): String {
        val filename = "test.txt"
        val content = "Just a simple upload and download task!"

        val inputStream = ByteArrayInputStream(content.toByteArray(StandardCharsets.UTF_8))
        minioClient.putObject(
            PutObjectArgs.builder()
                .bucket(bucketName)
                .`object`(filename)
                .stream(inputStream, content.length.toLong(), -1)
                .contentType("text/plain")
                .build()
        )

        val stream = minioClient.getObject(
            GetObjectArgs.builder().bucket(bucketName).`object`(filename).build()
        )
        return stream.bufferedReader().use { it.readText() }
    }
}

