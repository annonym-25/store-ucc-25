plugins {
    id("store.func")
}

group = "store"
version = "1.0.0-SNAPSHOT"

val quarkusPlatformGroupId: String by project
val quarkusPlatformArtifactId: String by project
val quarkusPlatformVersion: String by project

dependencies {
    runtimeOnly(project(":binding-quarkus"))
    implementation(project(":minio-adapter"))
    implementation(project(":api"))
    implementation(enforcedPlatform("${quarkusPlatformGroupId}:${quarkusPlatformArtifactId}:${quarkusPlatformVersion}"))
    implementation("io.quarkiverse.minio:quarkus-minio:3.8.4")
}