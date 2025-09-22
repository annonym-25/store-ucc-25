plugins {
    id("store.func")
}

group = "store"
version = "1.0.0-SNAPSHOT"

dependencies {
    implementation(project(":api"))
    runtimeOnly(project(":binding-quarkus"))
}