plugins {
    id("dev.kikugie.stonecutter")
    id("dev.kikugie.fletching-table.mixin") version "0.2.0" apply false
    id("dev.kikugie.fletching-table.fabric") version "0.2.0" apply false
    id("dev.isxander.secrets") version "0.1.0" apply false
    id("fabric-loom") version "1.20.2" apply false
    id("net.neoforged.moddev") version "2.0.152" apply false
    id("me.modmuss50.mod-publish-plugin") version "2.2.1" apply false
}

stonecutter active "26.4.1-fabric"

stonecutter parameters {
    constants.match(node.metadata.project.substringAfterLast('-'), "fabric", "neoforge", "forge")
}

stonecutter tasks {
    val ordering = versionComparator.thenComparingInt {
        if (it.metadata.project.contains("fabric")) 1
        else if (it.metadata.project.contains("neoforge")) 2
        else if (it.metadata.project.contains("forge")) 3
        else 0
    }

    order("publishMavenPublicationToBawnortonRepository", ordering)
    order("publishModrinth", ordering)
    order("publishCurseforge", ordering)
}


for (version in stonecutter.versions.map { it.version }.distinct()) tasks.register("publish$version") {
    group = "publishing"
    dependsOn(stonecutter.tasks.names("publishMods") { metadata.version == version })
}

for (version in stonecutter.versions.map { it.version }.distinct()) tasks.register("publishAll${version}FabricPublicationsToBawnortonRepository") {
    group = "publishing"
    dependsOn(stonecutter.tasks.names("publishAllPublicationsToBawnortonRepository") {
        metadata.version == version && metadata.project.contains("fabric")
    })
}

for (version in stonecutter.versions.map { it.version }.distinct()) tasks.register("publishAll${version}NeoforgePublicationsToBawnortonRepository") {
    group = "publishing"
    dependsOn(stonecutter.tasks.names("publishAllPublicationsToBawnortonRepository") {
        metadata.version == version && metadata.project.contains("neoforge")
    })
}
