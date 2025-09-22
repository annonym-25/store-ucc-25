import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.withType
import org.gradle.process.ExecOperations
import javax.inject.Inject

class KnativeFuncConventionPlugin @Inject constructor(
    private val execOperations: ExecOperations
) : Plugin<Project> {
    override fun apply(project: Project): Unit = with(project) {
        plugins.apply("io.quarkus")
        plugins.apply("kotlin")


        group = "store.func"
        version = "1.0.0"

        dependencies.apply {
            add("implementation", "io.quarkus:quarkus-container-image-docker")
            add("implementation", "io.quarkus:quarkus-funqy-http")
            add("implementation", "io.quarkus:quarkus-opentelemetry")
            add("api", platform("io.quarkus:quarkus-bom:3.21.3"))
            add("testImplementation", "io.quarkus:quarkus-junit5")
            add("testImplementation", "io.rest-assured:rest-assured")
            add("testImplementation", "org.assertj:assertj-core:3.25.3")
        }

        extensions.extraProperties["quarkusPlatformVersion"] = "3.21.3"

        tasks.withType<Test>().configureEach {
            systemProperty("java.util.logging.manager", "org.jboss.logmanager.LogManager")
        }

        tasks.register("printFunqy") {
            doLast {
                println("✅ Funqy Function scaffold applied with Kotlin Quarkus")
            }
        }

        val dockerImageName = "${project.name}"
        val dockerImageTag = "latest" // or use version: "$version"



        tasks.register("buildAndPushImage") {
            group = "build"
            description = "Builds the Quarkus app, Docker image, and pushes it to the registry"

            dependsOn("quarkusBuild")

            doLast {
                val image = "$dockerImageName:$dockerImageTag"

                println("📦 Building Docker image: $image")
                execOperations.exec {
                    commandLine("docker", "build", "-f", "src/main/docker/Dockerfile.jvm", "-t", image, ".")
                }

                println("🚀 Pushing Docker image: $image")
                execOperations.exec {
                    commandLine("docker", "push", image)
                }
            }
        }

        tasks.register("buildAndPushNative") {
            group = "build"
            description = "Builds the Quarkus app, Docker image, and pushes it to the registry"

            doLast {
                val image = "$dockerImageName:$dockerImageTag"

                println("📦 Building Docker image: $image")
                execOperations.exec {
                    commandLine("docker", "build", "-f", "src/main/docker/Dockerfile.native-micro", "-t", image, ".")
                }

                println("🚀 Pushing Docker image: $image")
                execOperations.exec {
                    commandLine("docker", "push", image)
                }
            }
        }
    }
}