import neruina.utils.*

plugins {
    `java-library`
    `maven-publish`
    id("net.neoforged.moddev.legacyforge")
    id("neruina.common")
    id("me.modmuss50.mod-publish-plugin")
    id("dev.kikugie.fletching-table.mixin")
    id("dev.isxander.secrets")
}

repositories {
    maven("https://maven.minecraftforge.net")
}

val minecraft = property("minecraft") as String
val loader = property("loader") as String

sc.properties.tags(minecraft)

base.archivesName = "${mod("id")}-${mod("version")}+$minecraft-$loader"

dependencies {
    reportingLibraries().forEach { library ->
        jarJar(implementation(library) { isTransitive = false })
    }

    implementation(annotationProcessor("io.github.llamalad7:mixinextras-common:${deps("mixinextras")}")!!)
    jarJar(implementation("io.github.llamalad7:mixinextras-forge:${deps("mixinextras")}")!!)

    annotationProcessor("org.spongepowered:mixin:0.8.5:processor")
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

legacyForge {
    version = deps("forge")

    mods {
        register(mod("id")!!) {
            sourceSet(sourceSets["main"])
        }
        register("neruina_test") {
            sourceSet(sourceSets["gametest"])
        }
    }

    deps("parchment") {
        parchment {
            val (mc, version) = it.split(':')
            mappingsVersion = version
            minecraftVersion = mc
        }
    }

    runs {
        all {
            gameDirectory = rootProject.file("run")
            if (name != "gameTestServer") {
                loadedMods.set(listOf(mods.getByName(mod("id")!!)))
            }
        }

        register("client") {
            ideName = "Forge Client $minecraft"
            client()

            programArgument("--username=Bawnorton")
            programArgument("--uuid=17c06cab-bf05-4ade-a8d6-ed14aaf70545")

            systemProperty("terminal.ansi", "true")
        }

        register("gameTestServer") {
            ideName = "Forge GameTest Server $minecraft"
            type = "gameTestServer"
            sourceSet = sourceSets["gametest"]
            gameDirectory = layout.buildDirectory.dir("run/gameTestServer")
            systemProperty("forge.enabledGameTestNamespaces", "neruina_test")
        }
    }

    afterEvaluate {
        runs.named("client") {
            applyMixinDebugSettings(jvmArguments, systemProperties)
        }
    }
}

mixin {
    add(sourceSets["main"], "${mod("id")}.refmap.json")
    config("${mod("id")}-forge.mixins.json")
}

fletchingTable {
    mixins.configure(sourceSets.main) {
        mixin("${mod("id")}-forge.mixins.json")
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
    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        from(named<Jar>("reobfJar").map { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${project.property("mod.version")}"))
        dependsOn("build")
    }

    processResources {
        exclude("fabric.mod.json", "**/neoforge.mods.toml", "${mod("id")}.mixins.json")
    }

    named<Jar>("jar") {
        manifest {
            attributes(
                "Specification-Title" to mod("name")!!,
                "Specification-Vendor" to "${mod("author")}",
                "Specification-Version" to "1",
                "Implementation-Title" to project.name,
                "Implementation-Version" to mod("version")!!,
                "Implementation-Vendor" to "${mod("author")}",
                "MixinConfigs" to listOf(
                    "${mod("id")}-forge.mixins.json"
                ).joinToString(", ")
            )
        }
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

    type = BETA
    file = tasks.named<Jar>("reobfJar").map { it.archiveFile.get() }
    additionalFiles.from(tasks.named<Jar>("sourcesJar").map { it.archiveFile.get() })

    displayName = "${mod("name")} Forge ${mod("version")} for $minecraft"
    version = mod("version")
    changelog = provider { rootProject.file("CHANGELOG.md").readText() }
    modLoaders.add(loader)

    val compatibleVersions = sc.properties.raw("mod", "compatible_versions").to<List<String>>()

    modrinth {
        projectId = property("publishing.modrinth") as String
        accessToken = mrTokenProvider
        minecraftVersions.addAll(compatibleVersions)
    }

    curseforge {
        projectId = property("publishing.curseforge") as String
        accessToken = cfTokenProvider
        server.set(true)
        minecraftVersions.addAll(compatibleVersions)
    }
}
