plugins {
    id("store.func")
}

group = "store"
version = "1.0.0-SNAPSHOT"

dependencies {
    runtimeOnly(project(":binding-quarkus"))
    implementation(project(":api"))
    implementation("io.quarkus:quarkus-vertx")
    implementation("io.quarkus:quarkus-vertx-http")
    implementation("io.smallrye.reactive:smallrye-mutiny-vertx-web-client")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json")
}