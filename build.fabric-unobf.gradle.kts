@file:Suppress("UnstableApiUsage")

import neruina.utils.*

plugins {
    `java-library`
    `maven-publish`
    id("neruina.common")
    id("net.fabricmc.fabric-loom")
    id("me.modmuss50.mod-publish-plugin")
    id("dev.kikugie.fletching-table.mixin")
    id("dev.kikugie.fletching-table.fabric")
    id("dev.isxander.secrets")
}

val minecraft = property("minecraft") as String
val loader = property("loader") as String

sc.properties.tags(minecraft)

base.archivesName = "${mod("id")}-${mod("version")}+$minecraft-$loader"

dependencies {
    minecraft("com.mojang:minecraft:$minecraft")

    implementation("net.fabricmc:fabric-loader:${deps("fabric_loader")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${deps("fabric_api")}")

    reportingLibraries().forEach { library ->
        include(implementation(library) { isTransitive = false })
    }

    configureConfigurable("implementation")
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

loom {
    fabricApi {
        configureDataGeneration {
            createRunConfiguration = true
            addToResources = false
            client = true
            modId = mod("id")
        }
    }

    runConfigs.all {
        generateRunConfig = true
        runDirectory = rootProject.layout.projectDirectory.dir("run")
        appendProjectPathToDisplayName = false
    }

    runConfigs["client"].apply {
        programArguments.addAll("--username=Bawnorton", "--uuid=17c06cab-bf05-4ade-a8d6-ed14aaf70545")
        displayName = "Fabric Client $minecraft"
    }

    runConfigs["server"].apply {
        displayName = "Fabric Server $minecraft"
    }

    mods.register("neruina_test") {
        sourceSet("gametest")
    }

    runConfigs.create("gameTestServer") {
        server()
        displayName = "Fabric Game Tests $minecraft"
        sourceSet = "gametest"
        runDirectory = fabricBuildRunDirectory("gameTestServer")
        systemProperties.put("fabric-api.gametest", "")
        systemProperties.put("fabric-api.gametest.filter", "neruina_test:*")
        systemProperties.put("fabric-api.gametest.report-file", gameTestReport.map { it.asFile.absolutePath })
    }

    runConfigs["datagen"].apply {
        runDirectory = fabricBuildRunDirectory("datagen")
        displayName = "Fabric Data Generation $minecraft"
    }

    afterEvaluate {
        runConfigs.matching { it.name == "client" || it.name == "server" }.configureEach {
            applyMixinDebugSettings(jvmArguments, systemProperties)
        }
    }
}

fletchingTable {
    fabric.configure(sourceSets.main) {}
    mixins.configure(sourceSets.main) {
        mixin("${mod("id")}.mixins.json")
    }
}

stonecutter {
    replacements.string(eval(current.version, ">=1.21.11")) {
        replace("net.minecraft.resources.ResourceLocation", "net.minecraft.resources.Identifier")
    }
    replacements.string(eval(current.version, ">=1.21.11")) {
        replace("ResourceLocation", "Identifier")
    }
}

tasks {
    register<Copy>("buildAndCollect") {
        group = "build"
        from(jar.map { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${mod("version")}"))
        dependsOn("build")
    }

    processResources {
        exclude("META-INF/neoforge.mods.toml", "META-INF/mods.toml", "${mod("id")}-forge.mixins.json")
    }
}

extensions.configure<PublishingExtension> {
    repositories {
        maven {
            name = "bawnorton"
            url = uri("https://maven.bawnorton.com/releases")

            if (isPublishing()) {
                credentials {
                    username = onePassword["op://Private/Maven API Key/username"].get()
                    password = onePassword["op://Private/Maven API Key/credential"].get()
                }
            }
        }
    }
    publications {
        create<MavenPublication>("maven") {
            groupId = "${mod("group")}.${mod("id")}"
            artifactId = "${mod("id")}-$loader"
            version = "${mod("version")}+$minecraft"

            from(components["java"])
        }
    }
}

publishMods {
    val mrTokenProvider = onePassword["op://Private/Modrinth API Key/credential"]
    val cfTokenProvider = onePassword["op://Private/Curseforge API Key/credential"]

    type = STABLE
    file = tasks.jar.map { it.archiveFile.get() }
    additionalFiles.from(tasks.named<Jar>("sourcesJar").map { it.archiveFile.get() })

    displayName = "${mod("name")} Fabric ${mod("version")} for $minecraft"
    version = mod("version")
    changelog = provider { rootProject.file("CHANGELOG.md").readText() }
    modLoaders.add(loader)

    val compatibleVersions = sc.properties.raw("mod", "compatible_versions").to<List<String>>()

    modrinth {
        projectId = property("publishing.modrinth") as String
        accessToken = mrTokenProvider
        minecraftVersions.addAll(compatibleVersions)
        requires("configurable")
    }

    curseforge {
        projectId = property("publishing.curseforge") as String
        accessToken = cfTokenProvider
        minecraftVersions.addAll(compatibleVersions)
        server.set(true)
        requires("configurable")
    }
}
