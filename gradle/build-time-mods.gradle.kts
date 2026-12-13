import groovy.json.JsonSlurper
import org.gradle.api.tasks.SourceSetContainer
import java.io.File

// Only entries explicitly classified as "updraft-feature" in mods/catalog.json
// are compiled into the client. Other legacy entries are audit-only.
val modsRoot = rootProject.file("mods")
val catalogFile = File(modsRoot, "catalog.json")
val generatedModRoot = layout.buildDirectory.dir("generated/mods/java").get().asFile
val bootstrapFile = File(generatedModRoot, "net/minecraft/client/mod/generated/ModBootstrap.java")

fun readModJsonString(json: String, key: String): String? {
    val match = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"([^\"]*)\"").find(json)
    return match?.groupValues?.get(1)
}

fun javaLiteral(value: String): String {
    return value.replace("\\", "\\\\").replace("\"", "\\\"")
}

fun readCatalog(): Map<String, String> {
    if (!catalogFile.isFile) {
        throw GradleException("Missing mod audit catalog: " + catalogFile.path)
    }
    val parsed = JsonSlurper().parse(catalogFile) as? Map<*, *>
        ?: throw GradleException("Mod audit catalog must be a JSON object")
    val catalog = LinkedHashMap<String, String>()
    val validStatuses = setOf("updraft-feature", "builtin", "dependency", "planned", "unsupported")
    for ((rawId, rawStatus) in parsed) {
        val id = rawId as? String ?: throw GradleException("Mod catalog IDs must be strings")
        val status = rawStatus as? String ?: throw GradleException("Mod catalog status for '" + id + "' must be a string")
        if (!id.matches(Regex("[a-z0-9_\\-]+"))) {
            throw GradleException("Invalid mod catalog ID '" + id + "'")
        }
        if (status !in validStatuses) {
            throw GradleException("Unknown support status '" + status + "' for '" + id + "'")
        }
        catalog[id] = status
    }
    if (catalog.isEmpty()) {
        throw GradleException("Mod audit catalog is empty: " + catalogFile.path)
    }
    return catalog
}

val modCatalog = readCatalog()

fun discoverMods(): List<Map<String, String>> {
    if (!modsRoot.isDirectory) return emptyList()

    val mods = ArrayList<Map<String, String>>()
    val discoveredIds = LinkedHashSet<String>()

    for (dir in (modsRoot.listFiles() ?: emptyArray()).sortedBy { it.name }) {
        if (!dir.isDirectory) continue
        val descriptor = File(dir, "mod.json")
        if (!descriptor.isFile) continue

        val json = descriptor.readText()
        val id = readModJsonString(json, "id")
            ?: throw GradleException("Mod at " + dir.path + " is missing 'id' in mod.json")
        if (!id.matches(Regex("[a-z0-9_\\-]+"))) {
            throw GradleException("Invalid mod id '" + id + "' in " + descriptor.path)
        }
        if (!discoveredIds.add(id)) {
            throw GradleException("Duplicate mod id '" + id + "' in " + descriptor.path)
        }

        val status = modCatalog[id]
            ?: throw GradleException("Mod '" + id + "' is missing from " + catalogFile.path)
        if (status != "updraft-feature") {
            throw GradleException("Only updraft-feature entries may have active descriptors: '" + id + "' is '" + status + "'")
        }
        if (readModJsonString(json, "status") != status) {
            throw GradleException("Mod '" + id + "' must declare status '" + status + "' in mod.json")
        }

        val entrypoint = readModJsonString(json, "entrypoint")
        if (entrypoint.isNullOrEmpty()) {
            throw GradleException("Updraft feature '" + id + "' is missing 'entrypoint' in mod.json")
        }
        if (!entrypoint.matches(Regex("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*"))) {
            throw GradleException("Invalid entrypoint '" + entrypoint + "' in " + descriptor.path)
        }
        val entrypointSource = File(dir, "src/main/java/" + entrypoint.replace('.', '/') + ".java")
        if (!entrypointSource.isFile) {
            throw GradleException("Missing entrypoint source for '" + id + "': " + entrypointSource.path)
        }

        mods.add(mapOf(
            "id" to id,
            "name" to (readModJsonString(json, "name") ?: id),
            "version" to (readModJsonString(json, "version") ?: "1.0.0"),
            "description" to (readModJsonString(json, "description") ?: ""),
            "category" to (readModJsonString(json, "category") ?: "Utility"),
            "entrypoint" to entrypoint,
            "folder" to dir.name,
            "source" to "updraft"
        ))
    }

    val expectedIds = modCatalog.filterValues { it == "updraft-feature" }.keys
    if (discoveredIds != expectedIds) {
        val missing = expectedIds - discoveredIds
        val unexpected = discoveredIds - expectedIds
        throw GradleException("Updraft feature catalog mismatch. Missing descriptors: " + missing + "; unexpected descriptors: " + unexpected)
    }
    return mods
}

val discoveredMods = discoverMods()
val sourceSets = extensions.getByType(SourceSetContainer::class.java)
val mainSourceSet = sourceSets.getByName("main")
mainSourceSet.java.srcDir(layout.buildDirectory.dir("generated/mods/java"))
for (mod in discoveredMods) {
    mainSourceSet.java.srcDir(File(modsRoot, mod.getValue("folder")).resolve("src/main/java"))
}

val generateModBootstrap = tasks.register("generateModBootstrap") {
    group = "build"
    description = "Generates the bootstrap for Updraft's built-in feature modules"
    inputs.files(rootProject.fileTree("mods"))
    outputs.file(bootstrapFile)

    doLast {
        bootstrapFile.parentFile.mkdirs()
        val source = StringBuilder()
        source.append("package net.minecraft.client.mod.generated;\n\n")
        source.append("import net.minecraft.client.mod.ClientMod;\n")
        source.append("import net.minecraft.client.mod.ClientModRegistry;\n\n")
        source.append("public final class ModBootstrap {\n\n")
        source.append("   private ModBootstrap() {\n")
        source.append("   }\n\n")
        source.append("   public static void init() {\n")
        for (mod in discoveredMods) {
            source.append("      ClientModRegistry.register(\"")
                .append(javaLiteral(mod.getValue("id"))).append("\", \"")
                .append(javaLiteral(mod.getValue("name"))).append("\", \"")
                .append(javaLiteral(mod.getValue("version"))).append("\", \"")
                .append(javaLiteral(mod.getValue("description"))).append("\", \"")
                .append(javaLiteral(mod.getValue("source"))).append("\", \"")
                .append(javaLiteral(mod.getValue("category"))).append("\");\n")
        }
        for (mod in discoveredMods) {
            source.append("      ClientModRegistry.setLoadingMod(\"")
                .append(javaLiteral(mod.getValue("id"))).append("\");\n")
            source.append("      {\n")
            source.append("         ClientMod ")
                .append("mod = new ").append(mod.getValue("entrypoint")).append("();\n")
            source.append("         mod.onInitializeClient();\n")
            source.append("      }\n")
            source.append("      ClientModRegistry.setLoadingMod(null);\n")
        }
        source.append("   }\n\n")
        source.append("}\n")
        bootstrapFile.writeText(source.toString())
    }
}

tasks.named("compileJava") {
    dependsOn(generateModBootstrap)
}
