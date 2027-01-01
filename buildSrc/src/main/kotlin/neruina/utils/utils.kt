package neruina.utils

import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency
import org.gradle.api.artifacts.component.ModuleComponentIdentifier
import org.gradle.api.file.Directory
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.Delete

val Project.gameTestReport get() = layout.buildDirectory.file("run/gameTestServer/reports/gameTest.xml")

fun Project.fabricBuildRunDirectory(run: String): Provider<Directory> {
    val scratch = layout.buildDirectory.dir("tmp/loom/$run")
    val results = layout.buildDirectory.dir("run/$run")
    val suffix = run.replaceFirstChar(Char::uppercaseChar)
    val cleanup = tasks.register("clean${suffix}RunDirectory", Delete::class.java) {
        delete(scratch)
        onlyIf { scratch.get().asFile.isDirectory }
        doFirst {
            for (path in listOf("logs", "crash-reports")) {
                val source = scratch.get().dir(path).asFile
                if (source.isDirectory) {
                    source.copyRecursively(results.get().dir(path).asFile, overwrite = true)
                }
            }
        }
    }
    tasks.matching { it.name == "run$suffix" }.configureEach { finalizedBy(cleanup) }
    return scratch
}

fun Project.deps(name: String): String? = findProperty("deps.${name}") as String?
fun Project.deps(name: String, consumer: (prop: String) -> Unit) = deps(name)?.let(consumer)

fun Project.mod(name: String): String? = findProperty("mod.${name}") as String?
fun Project.mod(name: String, consumer: (prop: String) -> Unit) = mod(name)?.let(consumer)

fun Project.isPublishing(): Boolean = with(gradle.startParameter) {
    !isDryRun && taskNames.any { it.contains("publish", ignoreCase = true) }
}

fun Project.reportingLibraries(): List<String> = buildList {
    add("org.kohsuke:github-api:${deps("kohsuke_github")}")
    val minecraftJackson = deps("minecraft_jackson")
    if (minecraftJackson == null) {
        add("com.fasterxml.jackson.core:jackson-annotations:${deps("jackson_annotations")}")
        add("com.fasterxml.jackson.core:jackson-core:${deps("jackson")}")
        add("com.fasterxml.jackson.core:jackson-databind:${deps("jackson")}")
    }
    add("com.fasterxml.jackson.datatype:jackson-datatype-jsr310:${minecraftJackson ?: deps("jackson")}")
    deps("http_client") {
        add("org.apache.httpcomponents:httpclient:$it")
        add("org.apache.httpcomponents:httpcore:${deps("http_core")}")
        add("commons-logging:commons-logging:${deps("commons_logging")}")
    }
}

fun Project.configureConfigurable(configuration: String) {
    val mcVersion = deps("configurable_mc") ?: return
    val configurableVersion = deps("configurable") ?: return
    val loader = property("loader")
    val configurable = dependencies.create("com.bawnorton.configurable:configurable-$loader:$configurableVersion+$mcVersion") as ExternalModuleDependency
    if (loader == "fabric") {
        configurable.exclude(mapOf("group" to "net.fabricmc.fabric-api", "module" to "fabric-api"))
    }
    dependencies.add(configuration, configurable)
    dependencies.add("annotationProcessor", configurable)

    dependencies.add("annotationProcessor", "com.palantir.javapoet:javapoet:${deps("javapoet")}")
    dependencies.add("annotationProcessor", "com.google.auto.service:auto-service:${deps("auto_service")}")
    dependencies.add("compileOnly", "com.google.auto.service:auto-service-annotations:${deps("auto_service")}")
}

fun Project.applyMixinDebugSettings(jvmArguments: ListProperty<String>, systemProperties: MapProperty<String, String>) {
    if (!System.getProperty("java.vm.vendor").startsWith("JetBrains")) return

    systemProperties.put("mixin.hotSwap", "true")
    systemProperties.put("mixin.debug.export", "true")

    val files = configurations.named("runtimeClasspath").get().incoming.artifactView {
        componentFilter {
            it is ModuleComponentIdentifier && it.group == "net.fabricmc" && it.module == "sponge-mixin"
        }
    }.files
    jvmArguments.addAll(files.elements.map { artifacts ->
        val agent = artifacts.firstOrNull()?.asFile ?: return@map emptyList()
        listOf("-javaagent:$agent", "-XX:+AllowEnhancedClassRedefinition")
    })
}
