plugins {
    id("store.func")
    //This makes the dependencies injectable (enables Quarkus ARC)
    id("org.kordamp.gradle.jandex") version "1.0.0"
}

group = "store"
version = "1.0.0-SNAPSHOT"

tasks.named("quarkusDependenciesBuild") {
    dependsOn("jandex")
}

val quarkusPlatformGroupId: String by project
val quarkusPlatformArtifactId: String by project
val quarkusPlatformVersion: String by project


dependencies {
    implementation(project(":api"))
    implementation(project(":core"))
    implementation(project(":binding-quarkus"))
    implementation(enforcedPlatform("${quarkusPlatformGroupId}:${quarkusPlatformArtifactId}:${quarkusPlatformVersion}"))
    implementation("io.quarkiverse.minio:quarkus-minio:3.8.4")
}