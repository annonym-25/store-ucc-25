plugins {
    id("store.func")
}

group = "store"
version = "1.0.0-SNAPSHOT"

val quarkusPlatformGroupId: String by project
val quarkusPlatformArtifactId: String by project
val quarkusPlatformVersion: String by project

dependencies {
    implementation(enforcedPlatform("${quarkusPlatformGroupId}:${quarkusPlatformArtifactId}:${quarkusPlatformVersion}"))
    implementation("io.quarkiverse.minio:quarkus-minio:3.8.4")
    implementation("com.datastax.oss.quarkus:cassandra-quarkus-client:1.3.0")
    implementation("io.quarkus:quarkus-funqy-knative-events")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json")
}