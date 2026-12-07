import com.resentclient.oss.eaglercraft.build.impl.js
import org.gradle.api.tasks.compile.JavaCompile
import org.teavm.gradle.api.OptimizationLevel
import org.teavm.gradle.tasks.GenerateJavaScriptTask

buildscript {
	dependencies {
		classpath(files("../src/teavmc-classpath/resources"))
	}
}

plugins {
	id("java")
	id("org.teavm") version "0.9.2"

	id("com.resentclient.oss.eaglercraft.build") version "0.0.0"
}

java {
	sourceCompatibility = JavaVersion.VERSION_17
	targetCompatibility = JavaVersion.VERSION_17
}

sourceSets {
	named("main") {
		java.srcDirs(
			"../src/main/java",
			"../src/teavm/java",
			layout.buildDirectory.dir("generated/modruntime/java")
		)
		resources.srcDirs(
			"../src/teavm/resources"
		)
	}
}

dependencies {
	teavm(teavm.libs.jso)
	teavm(teavm.libs.jsoApis)
	compileOnly("org.teavm:teavm-core:0.9.2") // workaround for a few hacks
	implementation(libs.jorbis)
	implementation(libs.bundles.common)
}

// ---------------------------------------------------------------------------
// Browser mod runtime embedding
//
// The runtime is plain JavaScript under src/teavm/javascript/runtime/ so it can
// be executed and tested directly with Node. TeaVM's @JSBody needs the script
// as a compile-time Java string, so each runtime file is turned into one
// generated native method. Splitting across files also keeps every string
// constant below the JVM's 64 KiB constant-pool limit.
// ---------------------------------------------------------------------------
val modRuntimeSourceDir = rootProject.file("src/teavm/javascript/runtime")
val modRuntimeGenerated = layout.buildDirectory.dir("generated/modruntime/java").get().asFile
val modRuntimeClassFile = File(modRuntimeGenerated, "net/lax1dude/eaglercraft/internal/ModRuntimeScript.java")

fun escapeJavaString(value: String): String {
	val out = StringBuilder(value.length + 64)
	for (ch in value) {
		when (ch) {
			'\\' -> out.append("\\\\")
			'"' -> out.append("\\\"")
			'\n' -> out.append("\\n")
			'\r' -> out.append("\\r")
			'\t' -> out.append("\\t")
			'\b' -> out.append("\\b")
			'\u000c' -> out.append("\\f")
			else -> {
				if (ch.code in 0x20..0x7e) out.append(ch)
				else out.append(String.format("\\u%04x", ch.code))
			}
		}
	}
	return out.toString()
}

val generateModRuntimeScript = tasks.register("generateModRuntimeScript") {
	group = "build"
	description = "Generates the TeaVM bridge that installs the browser mod runtime"
	inputs.dir(modRuntimeSourceDir)
	outputs.file(modRuntimeClassFile)

	doLast {
		val files = (modRuntimeSourceDir.listFiles() ?: emptyArray())
			.filter { it.isFile && it.name.endsWith(".js") }
			.sortedBy { it.name }
		if (files.isEmpty()) {
			throw GradleException("No mod runtime JavaScript found in ${modRuntimeSourceDir.path}")
		}
		val source = StringBuilder()
		source.append("package net.lax1dude.eaglercraft.internal;\n\n")
		source.append("import org.teavm.jso.JSBody;\n\n")
		source.append("/** Generated from src/teavm/javascript/runtime/*.js. Do not edit. */\n")
		source.append("final class ModRuntimeScript {\n\n")
		source.append("   private static boolean installed = false;\n\n")
		source.append("   private ModRuntimeScript() {\n")
		source.append("   }\n\n")
		source.append("   static void install() {\n")
		source.append("      if (installed) {\n")
		source.append("         return;\n")
		source.append("      }\n")
		source.append("      installed = true;\n")
		for (index in files.indices) {
			source.append("      part").append(index).append("();\n")
		}
		source.append("   }\n")
		for ((index, file) in files.withIndex()) {
			val script = file.readText(Charsets.UTF_8)
			source.append("\n   @JSBody(params = {}, script = \"")
				.append(escapeJavaString(script))
				.append("\")\n")
			source.append("   private static native void part").append(index).append("();\n")
		}
		source.append("}\n")
		modRuntimeClassFile.parentFile.mkdirs()
		modRuntimeClassFile.writeText(source.toString(), Charsets.UTF_8)
	}
}

tasks.named<JavaCompile>("compileJava") {
	dependsOn(generateModRuntimeScript)
}

val jsFolder = "javascript"
val jsFileName = "classes.js"

teavm.js {
	obfuscated = true
	sourceMap = true
	targetFileName = "../$jsFileName"
	optimization = OptimizationLevel.BALANCED // Change to "AGGRESSIVE" for release
	outOfProcess = false
	fastGlobalAnalysis = false
	processMemory = 512
	entryPointName.set("main")
	mainClass = "net.lax1dude.eaglercraft.internal.teavm.MainClass"
	outputDir = file(jsFolder)
	properties = mapOf("java.util.TimeZone.autodetect" to "true")
	debugInformation = false
}

tasks.withType<JavaCompile> {
	options.encoding = "UTF-8"
}

tasks.named<GenerateJavaScriptTask>("generateJavaScript") {
	doLast {
		try {
			// NOTE: This step may break at any time, and is not required for 99% of browsers

			var phile = file("$jsFolder/$jsFileName")
			var dest = phile.readText()
			var i = dest.substring(0, dest.indexOf("=\$rt_globals.Symbol('jsoClass');")).lastIndexOf("let ")
			dest = dest.substring(0, i) + "var" + dest.substring(i + 3)
			var j = dest.indexOf("function(\$rt_globals,\$rt_exports){")
			dest = dest.substring(
					0,
					j + 34
			) + "\n" + file("$jsFolder/ES6ShimScript.txt").readText() + "\n" + dest.substring(j + 34)
			phile.writeText(dest)
		} catch (ex: Exception) {
			if (!teavm.js.obfuscated.get()) {
				logger.info("Error occured while adding support for old browsers failed!", ex)
				logger.info("This was probably caused by building with non-obfuscated javascript, " +
						"you can probably safely ignore this!")
				logger.info("If this error persists with obfuscated javascript, report to ayunami2000!")
			} else {
				logger.info("Adding support for old browsers failed!", ex)
				logger.info("Please contact ayunami2000 and report this!")
			}
		}
	}
}

eaglercraftBuild {
	suites {
		js("main") {
			sourceGeneratorOutput = file("$jsFolder/$jsFileName")
			offlineDownloadTemplate = file("javascript/OfflineDownloadTemplate.txt")
			mainOutput = file("$jsFolder/EaglercraftX_1.8_Offline_en_US.html")
			internationalOutput = file("$jsFolder/EaglercraftX_1.8_Offline_International.html")
		}.apply {
			epkSources = file("../desktopRuntime/resources")
			epkOutput = file("$jsFolder/assets.epk")

			languageMetadataInput = file("$jsFolder/lang")
			languageEpkOutput = file("$jsFolder/lang.tmp.epk")

			sourceGeneratorTaskName = "generateJavaScript"
		}
	}
}

// Updraft-native feature modules: compile the audited mods/*/ feature sources.
apply(from = rootProject.file("gradle/build-time-mods.gradle.kts"))
