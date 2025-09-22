rootProject.name = "store"

plugins {
    //Pinned versions for globally consistent versioning
    kotlin("jvm") version "2.1.20" apply false
    kotlin("plugin.serialization") version "2.1.20" apply false
}



include("api")
include("core")
include("binding-quarkus")
include("docs")
include("evaluation:loadtest")
include("minio-adapter")


val baseDir = file("functions")

// First-level function projects (directly in functions/)
baseDir.listFiles()
    ?.filter { it.isDirectory && File(it, "build.gradle.kts").exists() }
    ?.forEach {
        val projectPath = "functions:${it.name}"
        include(projectPath)
    }

// Second-level: functions/workflow-*/[a,b,c,...]
baseDir.listFiles()
    ?.filter { it.isDirectory && it.name.startsWith("workflow") }
    ?.forEach { workflowDir ->
        workflowDir.listFiles()
            ?.filter { it.isDirectory && File(it, "build.gradle.kts").exists() }
            ?.forEach { funcDir ->
                val projectPath = "functions:${workflowDir.name}:${funcDir.name}"
                include(projectPath)
            }
    }
// Convention plugins
includeBuild("functions/gradle/build-conventions")