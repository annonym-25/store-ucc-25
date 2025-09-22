import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.kotlin.dsl.getByType

class KotlinConventionPlugin : Plugin<Project> {
    override fun apply(project: Project): Unit = with(project) {
        plugins.apply("org.jetbrains.kotlin.jvm")
        plugins.apply("org.jetbrains.kotlin.plugin.serialization")

        group = "kotlin"
        version = "1.0.0"

        repositories.apply {
            add(mavenCentral())
        }

        extensions.getByType<JavaPluginExtension>().toolchain {
            languageVersion.set(JavaLanguageVersion.of(21))
        }

        dependencies.apply {
            add("implementation", "org.jetbrains.kotlinx:kotlinx-serialization-cbor:1.8.1")
        }

        // Set Kotlin toolchain (optional but good for consistency)
        extensions.extraProperties["kotlin.jvmToolchain"] = 21

        extensions.extraProperties["kotlinVersion"] = "2.1.20"
    }
}