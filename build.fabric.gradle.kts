plugins {
    id("dev.kikugie.loom-back-compat")
    kotlin("jvm")
}

group = sc.properties["mod.group"]
version = sc.properties["mod.version"]
base.archivesName = "${sc.properties["mod.id"]}-fabric-${sc.current.version}"

val requiredJava: JavaVersion = when {
    sc.current.parsed >= "26.1" -> JavaVersion.VERSION_25
    sc.current.parsed >= "1.20.5" -> JavaVersion.VERSION_21
    else -> JavaVersion.VERSION_17
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/") { name = "FabricMC" }
    exclusiveContent {
        forRepositories(mavenLocal())
        filter { includeGroup("dev.hopline") }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:${sc.current.version}")
    loomx.applyMojangMappings()

    modImplementation("net.fabricmc:fabric-loader:${sc.properties["deps.fabric_loader"]}")
    modImplementation("net.fabricmc.fabric-api:fabric-api:${sc.properties["deps.fabric_api"]}")
    modImplementation("net.fabricmc:fabric-language-kotlin:${sc.properties["deps.flk"]}")
    modImplementation("dev.hopline:hopline-fabric-${sc.current.version}:${sc.properties["deps.hopline"]}")

    testImplementation(kotlin("test"))
}

loom {
    fabricModJsonPath = rootProject.file("src/main/resources/fabric.mod.json")
}

java {
    sourceCompatibility = requiredJava
    targetCompatibility = requiredJava
    toolchain {
        languageVersion = JavaLanguageVersion.of(requiredJava.majorVersion)
    }
}

kotlin {
    jvmToolchain(requiredJava.majorVersion.toInt())
}

tasks.processResources {
    inputs.property("version", project.version)
    inputs.property("mc_compat", sc.properties["mod.mc_compat"])
    inputs.property("java_ver", requiredJava.majorVersion)
    filesMatching("fabric.mod.json") {
        expand(
            "version" to project.version,
            "mc_compat" to sc.properties["mod.mc_compat"],
            "java_ver" to requiredJava.majorVersion,
        )
    }
}
