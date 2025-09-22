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

dependencies {
    implementation(project(":api"))
    implementation(project(":core"))

    implementation("io.quarkus:quarkus-vertx")
    implementation("io.quarkus:quarkus-vertx-http")
    implementation("io.smallrye.reactive:smallrye-mutiny-vertx-web-client")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json")
}