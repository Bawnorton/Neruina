import neruina.utils.*

plugins {
    `java-library`
    `maven-publish`
    id("net.neoforged.moddev")
    id("neruina.common")
    id("me.modmuss50.mod-publish-plugin")
    id("dev.kikugie.fletching-table.mixin")
    id("dev.isxander.secrets")
}

val minecraft = property("minecraft") as String
val loader = property("loader") as String

sc.properties.tags(minecraft)

base.archivesName = "${mod("id")}-${mod("version")}+$minecraft-$loader"

dependencies {
    reportingLibraries().forEach { library ->
        jarJar(implementation(library) { isTransitive = false })
    }

    configureConfigurable("implementation")
}

java {
    withSourcesJar()
    if (stonecutter.eval(minecraft, "<=1.21.11")) {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    } else {
        sourceCompatibility = JavaVersion.VERSION_25
        targetCompatibility = JavaVersion.VERSION_25
    }
}

neoForge {
    version = deps("neoforge")

    mods {
        register(mod("id")!!) {
            sourceSet(sourceSets["main"])
        }
        register("neruina_test") {
            sourceSet(sourceSets["gametest"])
        }
    }

    deps("parchment") {
        if (stonecutter.eval(stonecutter.current.version, "<=1.21.11")) {
            parchment {
                val (mc, version) = it.split(':')
                mappingsVersion = version
                minecraftVersion = mc
            }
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
            ideName = "NeoForge Client $minecraft"
            client()

            programArgument("--username=Bawnorton")
            programArgument("--uuid=17c06cab-bf05-4ade-a8d6-ed14aaf70545")
        }

        register("server") {
            ideName = "NeoForge Server $minecraft"
            server()
        }

        register("gameTestServer") {
            ideName = "NeoForge GameTest Server $minecraft"
            type = "gameTestServer"
            sourceSet = sourceSets["gametest"]
            gameDirectory = layout.buildDirectory.dir("run/gameTestServer")
            if (stonecutter.eval(minecraft, ">=1.21.5")) {
                programArguments.addAll("--tests", "neruina_test:*", "--report", "reports/gameTest.xml")
            } else {
                systemProperty("neoforge.enabledGameTestNamespaces", "neruina_test")
            }
        }

        register("data") {
            gameDirectory = layout.projectDirectory.dir("run/datagen")
            ideName = "NeoForge Data Generation $minecraft"

            if (stonecutter.eval(minecraft, ">1.21.1")) {
                serverData()
            } else {
                data()
            }
            programArguments.addAll(
                "--mod", "${mod("id")}",
                "--output", layout.projectDirectory.dir("src/main/generated").asFile.absolutePath
            )
        }

    }

    afterEvaluate {
        runs.matching { it.name == "client" || it.name == "server" }.configureEach {
            applyMixinDebugSettings(jvmArguments, systemProperties)
        }
    }
}

fletchingTable {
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
    named("createMinecraftArtifacts") {
        dependsOn("stonecutterGenerate")
    }

    register<Copy>("buildAndCollect") {
        group = "build"
        from(jar.map { it.archiveFile })
        into(rootProject.layout.buildDirectory.file("libs/${project.property("mod.version")}"))
        dependsOn("build")
    }

    processResources {
        exclude("fabric.mod.json", "META-INF/mods.toml", "${mod("id")}-forge.mixins.json")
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
    additionalFiles.from(tasks.named<org.gradle.jvm.tasks.Jar>("sourcesJar").map { it.archiveFile.get() })

    displayName = "${mod("name")} Neoforge ${mod("version")} for $minecraft"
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
