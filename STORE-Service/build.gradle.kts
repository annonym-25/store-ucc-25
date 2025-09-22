plugins {
    kotlin("jvm") version "2.1.21"
    kotlin("plugin.allopen") version "2.1.21"
    kotlin("plugin.serialization") version "2.1.21"
    id("io.quarkus")
}

repositories {
    mavenCentral()
    mavenLocal()
}

val quarkusPlatformGroupId: String by project
val quarkusPlatformArtifactId: String by project
val quarkusPlatformVersion: String by project

dependencies {
    implementation(enforcedPlatform("${quarkusPlatformGroupId}:${quarkusPlatformArtifactId}:${quarkusPlatformVersion}"))
    implementation("io.quarkus:quarkus-kotlin")
    implementation("org.jetbrains.kotlin:kotlin-stdlib-jdk8")
    implementation("io.quarkus:quarkus-arc")
    implementation("io.quarkiverse.minio:quarkus-minio:3.8.4")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.6.3")
    implementation("com.fasterxml.jackson.module:jackson-module-kotlin")
    implementation("org.apache.cassandra:java-driver-core:4.19.0")
    implementation("io.quarkus:quarkus-redis-client")
    implementation("io.quarkus:quarkus-opentelemetry")
    implementation("io.quarkus:quarkus-rest")
    implementation("io.quarkus:quarkus-rest-jackson")
    implementation("io.quarkus:quarkus-reactive-routes")
    testImplementation("io.quarkus:quarkus-junit5")
    testImplementation("io.rest-assured:rest-assured")
}

group = "store"
version = "1.0.0-SNAPSHOT"

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}

tasks.withType<Test> {
    systemProperty("java.util.logging.manager", "org.jboss.logmanager.LogManager")
}

val imageName = "store-service:latest"

val buildDockerImage = tasks.register<Exec>("buildDockerImage") {
    group = "build"
    description = "Builds the Docker image"
    dependsOn("quarkusBuild")
    commandLine("docker", "build", "-f", "src/main/docker/Dockerfile.jvm", "-t", imageName, ".")
}

val buildNativeDockerImage = tasks.register<Exec>("buildNativeDockerImage") {
    group = "build"
    description = "Builds the Docker image"
    commandLine("docker", "build", "-f", "src/main/docker/Dockerfile.native-micro", "-t", imageName, ".")
}

val pushDockerImage = tasks.register<Exec>("pushDockerImage") {
    group = "build"
    description = "Pushes the Docker image"
    dependsOn(buildDockerImage)
    commandLine("docker", "push", imageName)
}

val pushNativeDockerImage = tasks.register<Exec>("pushNativeDockerImage") {
    group = "build"
    description = "Pushes the Docker image"
    dependsOn(buildNativeDockerImage)
    commandLine("docker", "push", imageName)
}

tasks.register("buildAndPushImage") {
    group = "build"
    description = "Builds the Quarkus app, Docker image, and pushes it to the registry"
    dependsOn(pushDockerImage)
}

tasks.register("buildAndPushNative") {
    group = "build"
    description = "You have to build manually!!!.Only builds the Docker image, and pushes it to the registry"
    dependsOn(pushNativeDockerImage)
}


allOpen {
    annotation("jakarta.ws.rs.Path")
    annotation("jakarta.enterprise.context.ApplicationScoped")
    annotation("jakarta.persistence.Entity")
    annotation("io.quarkus.test.junit.QuarkusTest")
}

kotlin {
    compilerOptions {
        jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21
        javaParameters = true
    }
}
