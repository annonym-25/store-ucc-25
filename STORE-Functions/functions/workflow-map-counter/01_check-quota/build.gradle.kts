plugins {
    id("store.func")
}

group = "store"
version = "1.0.0-SNAPSHOT"

dependencies {
    runtimeOnly(project(":binding-quarkus"))
    implementation(project(":api"))
    implementation("io.quarkus:quarkus-funqy-knative-events")
}