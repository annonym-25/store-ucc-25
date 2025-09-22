plugins {
    application
    kotlin("jvm") version "2.1.20"
}

repositories {
    maven { // The google mirror is less flaky than mavenCentral()
        url = uri("https://maven-central.storage-download.googleapis.com/maven2/")
    }
    mavenCentral()
    mavenLocal()
}

dependencies {
    implementation("org.virtuslab:pulumi-kotlin:0.11.0.0")
    implementation("com.pulumi:minio:0.17.0-alpha.1732773268")
    implementation("com.pulumi:command:1.1.0")
}

application {
    mainClass.set(
        project.findProperty("mainClass") as? String ?: "myproject.AppKt"
    )
}
