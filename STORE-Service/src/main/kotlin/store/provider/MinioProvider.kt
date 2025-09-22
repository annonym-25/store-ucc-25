package store.provider

import io.minio.*
import io.opentelemetry.api.trace.Tracer
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import store.config.MINIO_PROVIDER_NAME
import store.config.MinioConfig
import store.trace.trace
import store.trace.traceStream
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.time.Duration

class MinioProvider(private val config: MinioConfig, private val tracer: Tracer) : Provider {

    private val client: MinioClient = MinioClient.builder()
        .httpClient(
            OkHttpClient.Builder()
                .dispatcher(Dispatcher().apply { maxRequests = 1000000; maxRequestsPerHost = 1000000 })
                .readTimeout(Duration.ofSeconds(120))
                .build()
        )
        .endpoint(if (config.useSSL) "https://${config.endpoint}" else "http://${config.endpoint}")
        .credentials(config.accessKey, config.secretKey)
        .build()

    private val bucket = "test"

    fun uploadStreamed(
        path: String,
        inputStream: InputStream,
        size: Long = -1
    ) = trace(
        tracer, "minio.upload", mapOf(
            "minio.bucket" to bucket,
            "minio.object" to path,
            "minio.operation" to "upload.streamed"
        )
    ) {
        if (!client.bucketExists(BucketExistsArgs.builder().bucket(bucket).build())) {
            client.makeBucket(MakeBucketArgs.builder().bucket(bucket).build())
        }

        client.putObject(
            PutObjectArgs.builder()
                .bucket(bucket)
                .`object`(path)
                .stream(inputStream, size, if (size >= 0) -1 else 10 * 1024 * 1024)
                .contentType("application/octet-stream")
                .build()
        )
    }

    fun upload(path: String, content: ByteArray) {
        ByteArrayInputStream(content).use { stream ->
            uploadStreamed(path, stream, content.size.toLong())
        }
    }

    fun downloadStreamed(path: String): InputStream = traceStream(
        tracer, "minio.download", mapOf(
            "minio.bucket" to bucket,
            "minio.object" to path,
            "minio.operation" to "download.streamed"
        )
    ) {
        client.getObject(
            GetObjectArgs.builder()
                .bucket(bucket)
                .`object`(path)
                .build()
        )
    }

    fun download(path: String): ByteArray =
        downloadStreamed(path).use { stream ->
            stream.readAllBytes()
        }

    override fun name(): String = MINIO_PROVIDER_NAME

}
