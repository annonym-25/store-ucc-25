plugins {
    id("store.func")
}

group = "store"
version = "1.0.0-SNAPSHOT"

dependencies {
    implementation(project(":binding-quarkus")) //not ideal but we would need a quarkus api project otherwise
    implementation(project(":api"))
    implementation("io.quarkus:quarkus-funqy-knative-events")
}