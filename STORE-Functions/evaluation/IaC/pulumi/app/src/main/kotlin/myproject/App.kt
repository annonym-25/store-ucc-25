package myproject

import com.pulumi.command.local.Command
import com.pulumi.command.local.CommandArgs
import com.pulumi.kotlin.Pulumi
import com.pulumi.minio.Provider
import com.pulumi.minio.ProviderArgs
import com.pulumi.minio.S3Bucket
import com.pulumi.minio.S3BucketArgs
import com.pulumi.resources.CustomResourceOptions

fun main() {
    Pulumi.run { ctx ->
        val minioProvider = Provider(
            "minioProvider", ProviderArgs.builder()
                .minioServer("minio-api.local:443")
                .minioUser("<<redacted>>")
                .minioPassword("<<redacted>>")
                .minioSsl(true)
                .build()
        )

        val bucket = S3Bucket(
            "pulumi-bucket",
            S3BucketArgs.builder()
                .bucket("pulumi-bucket")
                .acl("public")
                .build(),
            CustomResourceOptions.builder().provider(minioProvider).build()
        )

        ctx.export("bucketName", bucket.id())
    }
}

/**
 * copy this to main. This is extracted here to better show dimensions of individual tasks
 */
fun main2() {
    Pulumi.run { ctx ->
        val cql =
            """CREATE KEYSPACE IF NOT EXISTS pulumi_keyspace WITH replication = {'class': 'SimpleStrategy', 'replication_factor': 1}; CREATE TABLE IF NOT EXISTS pulumi_keyspace.pulumi_table (id text PRIMARY KEY, col_1 text, col_2 text, col_3 text);""".trimIndent()

        val cassUser = "<<redacted>>"
        val cassPass = "<<redacted>>"
        val cassPort = 9042
        val cassHost = "cassandra.local"

        val createCmd =
            """docker run --rm --network host cassandra:4.1 cqlsh $cassHost $cassPort -u $cassUser -p $cassPass -e "$cql"""".trimIndent()

        val checkCmd =
            """docker run --rm --network host cassandra:4.1 cqlsh $cassHost $cassPort -u $cassUser -p $cassPass -e "DESCRIBE TABLE pulumi_keyspace.pulumi_table;"""".trimIndent()

        val deleteCmd =
            """docker run --rm --network host cassandra:4.1 cqlsh $cassHost $cassPort -u $cassUser -p $cassPass -e "DROP TABLE IF EXISTS pulumi_keyspace.terraform_table;"""".trimIndent()

        val schema = Command(
            "createCassandraSchema",
            CommandArgs.builder()
                .create(createCmd)
                .update(checkCmd)
                .delete(deleteCmd)
                .triggers(listOf(cql))
                .build()
        )

        ctx.export("schemaStdout", schema.stdout())
    }
}