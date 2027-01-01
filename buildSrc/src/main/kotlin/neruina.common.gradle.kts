import neruina.utils.deps
import neruina.utils.gameTestReport
import neruina.utils.mod

plugins {
    idea
    java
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

val main = sourceSets.main.get()
val gametest = sourceSets.create("gametest") {
    compileClasspath += main.output
    runtimeClasspath += main.output
    configurations[compileClasspathConfigurationName].extendsFrom(configurations[main.compileClasspathConfigurationName])
    configurations[runtimeClasspathConfigurationName].extendsFrom(configurations[main.runtimeClasspathConfigurationName])
}

tasks.named<ProcessResources>(gametest.processResourcesTaskName) {
    when (loader) {
        "fabric" -> include("fabric.mod.json")
        "forge" -> {
            include("META-INF/mods.toml", "pack.mcmeta", "data/*/structure/**")
            eachFile { path = path.replace("/structure/", "/structures/") }
        }
        "neoforge" -> {
            include("META-INF/neoforge.mods.toml", "data/**")
            if (minecraft == "1.21.1") exclude("data/*/test_instance/**")
        }
    }
}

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
    val report = gameTestReport

    named("check") {
        dependsOn("runGameTestServer")
    }

    matching { it.name == datagen || it.name == "runGameTestServer" }.configureEach {
        val testing = name == "runGameTestServer"
        inputs.files(main.allSource).withPropertyName("mainSources").withPathSensitivity(PathSensitivity.RELATIVE)
        if (loader != "fabric") {
            inputs.files(named(if (testing) "prepareGameTestServerRun" else "prepareDataRun"))
                .withPropertyName("launchArguments")
        }

        if (testing) {
            inputs.files(gametest.allSource).withPropertyName("gameTestSources").withPathSensitivity(PathSensitivity.RELATIVE)
            outputs.file(report)
            doFirst {
                report.get().asFile.delete()
            }
            doLast {
                check(report.get().asFile.readText().contains("<testcase ")) { "No Neruina GameTests ran" }
            }
        } else {
            outputs.file(metadata)
        }
    }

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
