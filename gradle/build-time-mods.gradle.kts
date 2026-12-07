import org.gradle.api.tasks.SourceSetContainer
import java.io.File

// ---------------------------------------------------------------------------
// Build-time mod integration
//
// A mod lives in mods/<folder>/ and contains:
//   mod.json                        metadata and entry point
//   src/main/java/...               Java sources
//
// This script:
//   1. adds every mod's sources to the client compilation,
//   2. generates net.minecraft.client.mod.generated.ModBootstrap, which
//      registers each mod and calls its entry point at startup.
//
// Fabric .jar mods cannot be loaded by this client at runtime (it is compiled
// ahead of time to WebAssembly/JavaScript), so mods are compiled in instead.
// See mods/README.md.
// ---------------------------------------------------------------------------

val modsRoot = rootProject.file("mods")
val generatedModRoot = layout.buildDirectory.dir("generated/mods/java").get().asFile
val bootstrapFile = File(generatedModRoot, "net/minecraft/client/mod/generated/ModBootstrap.java")

fun readModJsonString(json: String, key: String): String? {
    val match = Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"([^\"]*)\"").find(json)
    return match?.groupValues?.get(1)
}

fun javaLiteral(value: String): String {
    return value.replace("\\", "\\\\").replace("\"", "\\\"")
}

fun discoverMods(): List<Map<String, String>> {
    if (!modsRoot.isDirectory) {
        return emptyList()
    }
    val mods = ArrayList<Map<String, String>>()
    // Sort so the generated bootstrap, and therefore the mod menu, is stable.
    for (dir in (modsRoot.listFiles() ?: emptyArray()).sortedBy { it.name }) {
        if (!dir.isDirectory) {
            continue
        }
        val descriptor = File(dir, "mod.json")
        if (!descriptor.isFile) {
            continue
        }
        val json = descriptor.readText()
        val id = readModJsonString(json, "id")
        val entrypoint = readModJsonString(json, "entrypoint")
        if (id == null || id.isEmpty()) {
            throw GradleException("Mod at ${dir.path} is missing \"id\" in mod.json")
        }
        if (!id.matches(Regex("[a-z0-9_\\-]+"))) {
            throw GradleException("Invalid mod id \"$id\" in ${descriptor.path}")
        }
        if (entrypoint == null || entrypoint.isEmpty()) {
            throw GradleException("Mod \"$id\" is missing \"entrypoint\" in mod.json")
        }
        if (!entrypoint.matches(Regex("[A-Za-z_$][A-Za-z0-9_$]*(\\.[A-Za-z_$][A-Za-z0-9_$]*)*"))) {
            throw GradleException("Invalid entrypoint \"$entrypoint\" in ${descriptor.path}")
        }
        mods.add(mapOf(
            "id" to id,
            "name" to (readModJsonString(json, "name") ?: id),
            "version" to (readModJsonString(json, "version") ?: "1.0.0"),
            "description" to (readModJsonString(json, "description") ?: ""),
            "category" to (readModJsonString(json, "category") ?: "Utility"),
            "entrypoint" to entrypoint,
            "source" to dir.name
        ))
    }
    return mods
}

val discoveredMods = discoverMods()

val sourceSets = extensions.getByType(SourceSetContainer::class.java)
val mainSourceSet = sourceSets.getByName("main")
mainSourceSet.java.srcDir(layout.buildDirectory.dir("generated/mods/java"))
for (mod in discoveredMods) {
    mainSourceSet.java.srcDir(File(modsRoot, mod.getValue("source")).resolve("src/main/java"))
}

val generateModBootstrap = tasks.register("generateModBootstrap") {
    group = "build"
    description = "Generates the build-time client mod bootstrap"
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
