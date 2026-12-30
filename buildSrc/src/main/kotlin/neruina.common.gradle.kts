import neruina.utils.deps
import neruina.utils.mod

plugins {
    idea
}

idea {
    module {
        isDownloadJavadoc = true
        isDownloadSources = true
    }
}

val split = name.lastIndexOf('-')
val minecraft: String = name.substring(0, split)
val loader = name.substring(split + 1)

repositories {
    mavenCentral()
    exclusiveContent {
        forRepositories(
            maven("https://maven.kikugie.dev/snapshots"),
            maven("https://maven.kikugie.dev/releases")
        )
        filter { includeGroup("dev.kikugie.fletching-table") }
    }
    maven("https://maven.bawnorton.com/releases") {
        content { includeGroup("com.bawnorton.configurable") }
    }
    maven("https://maven.quiltmc.org/repository/release/") {
        content { includeGroup("org.quiltmc.parsers") }
    }
    maven("https://maven.neoforged.net/releases/") {
        content { includeGroup("org.parchmentmc.data") }
    }
    maven("https://api.modrinth.com/maven") {
        content { includeModule("maven.modrinth", "configurable") }
    }
}

tasks {
    val datagen = when (loader) {
        "forge" -> ":${minecraft}-fabric:runDatagen"
        "fabric" -> "runDatagen"
        else -> "runData"
    }
    val packDir = if (loader == "forge") "../${minecraft}-fabric" else "."
    val metadata = layout.projectDirectory.file("$packDir/src/main/generated/pack.mcmeta")
    withType<Jar>().matching { it.name == "jar" || it.name == "sourcesJar" }.configureEach {
        dependsOn(datagen)
        inputs.file(metadata)
        val description = requireNotNull(mod("description"))
        inputs.property("mod_description", description)
        from(metadata) {
            expand("mod_description" to description)
        }
    }

    named<ProcessResources>("processResources") {
        exclude {
            val awExclude = it.name.endsWith(".accesswidener") && it.name != "$minecraft.accesswidener"
            val atExclude = it.name.endsWith("-accesstransformer.cfg") && it.name != "$minecraft-accesstransformer.cfg"
            awExclude || atExclude
        }

        fun listProp(name: String): List<String> {
            var index = 0;
            var list = mutableListOf<String>()
            while (true) {
                val element = project.findProperty("$name.$index") ?: break
                list.add(element as String)
                index++
            }
            return list
        }

        val configurableDep = if (loader == "fabric" && deps("configurable_mc") != null) {
            "\", \"configurable\": \"~${deps("configurable")}"
        } else ""

        val props = mapOf(
            "mod_id" to mod("id"),
            "mod_name" to mod("name"),
            "mod_version" to mod("version"),
            "mod_description" to mod("description"),
            "mod_license" to mod("license"),
            "minecraft_version" to minecraft,
            "configurable" to deps("configurable"),
            "minecraft_dependency" to listProp("mod.compatible_versions").first() + configurableDep,
        )

        inputs.properties(props)
        filesMatching(listOf("fabric.mod.json", "META-INF/neoforge.mods.toml", "META-INF/mods.toml")) {
            expand(props)
        }
    }
}

apply {
    project.extensions.extraProperties.set("minecraft", minecraft)
    project.extensions.extraProperties.set("loader", loader)
}
