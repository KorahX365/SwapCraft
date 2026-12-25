pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        maven("https://maven.fabricmc.net/") { name = "FabricMC" }
        maven("https://maven.kikugie.dev/releases") { name = "KikuGie Releases" }
        maven("https://maven.kikugie.dev/snapshots") { name = "KikuGie Snapshots" }
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.10.1"
    id("dev.kikugie.loom-back-compat") version "0.4.3"
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

stonecutter {
    create(rootProject) {
        val only = providers.gradleProperty("swapcraft.variants").orNull.orEmpty().split(',').filter { it.isNotBlank() }
        val versions = listOf("1.20.1", "1.21.1", "1.21.11", "26.1.2", "26.2", "26.3", "26.4.1")
        for (v in versions) {
            val name = "$v-fabric"
            if (name != "26.4.1-fabric" && only.isNotEmpty() && only.none { name.startsWith(it) }) continue
            version(name, v).buildscript("build.fabric.gradle.kts")
        }
        vcsVersion = "26.4.1-fabric"
    }
}

rootProject.name = "swapcraft"
