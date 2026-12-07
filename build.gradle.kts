import org.gradle.api.tasks.compile.JavaCompile

plugins {
	id("java")
}

allprojects {
	apply(plugin = "eclipse")

	repositories {
		mavenCentral()
	}

	// Source files contain non-ASCII literals (e.g. '\u00a7'), so always compile as UTF-8
	// regardless of the platform default charset.
	tasks.withType<JavaCompile> {
		options.encoding = "UTF-8"
	}

	plugins.withId("java") {
		java {
			toolchain {
				languageVersion = JavaLanguageVersion.of(17)
			}
		}
	}
}

java {
	sourceCompatibility = JavaVersion.VERSION_11
	targetCompatibility = JavaVersion.VERSION_11
}

sourceSets {
	named("main") {
		java.srcDirs(
			"src/main/java",
			"src/game/java",
			"src/protocol-game/java",
			"src/protocol-relay/java",
			"src/platform-api/java"
		)
	}
}

dependencies {
	implementation(libs.bundles.common)
}

// ---------------------------------------------------------------------------
// Browser mod-runtime tests
//
// The mod runtime is plain JavaScript under src/teavm/javascript/runtime so it
// can be executed with Node's built-in test runner. `modRuntimeTest` compiles
// the Java fixtures with javac, then runs tests/mod-runtime.
// ---------------------------------------------------------------------------
tasks.register<Exec>("modRuntimeTest") {
	group = "verification"
	description = "Runs the browser mod-runtime parser and interpreter tests"
	workingDir = project.projectDir
	commandLine("node", "--test", "tests/mod-runtime")
}

tasks.withType<Jar> {
	entryCompression = ZipEntryCompression.STORED
	// TeaVM will fail if anything from platform-api is in the JAR
	fileTree("src/platform-api/java").visit {
		if (!isDirectory) {
			if (path.endsWith(".java")) {
				exclude(path.substring(0, path.length - 5) + ".class")
			}
		}
	}
}


// Compile only the queue and its dependency-free harness. The root source set
// includes platform-specific game sources that are not valid in a plain javac
// invocation, so this test source set intentionally stays isolated from main.
val starlightQueueTest = sourceSets.create("starlightQueueTest") {
	java.setSrcDirs(listOf("src/main/java", "src/test/java"))
	java.include(
		"net/minecraft/world/lighting/starlight/StarlightLightQueue.java",
		"net/minecraft/world/lighting/starlight/StarlightLightQueueTest.java",
		"net/minecraft/world/lighting/starlight/StarlightBlockLightPropagator.java",
		"net/minecraft/world/lighting/starlight/StarlightBlockLightPropagatorTest.java",
		"net/minecraft/world/lighting/starlight/StarlightSkyLightPropagator.java",
		"net/minecraft/world/lighting/starlight/StarlightSkyLightPropagatorTest.java",
		"net/minecraft/world/lighting/starlight/StarlightLightingTestSuite.java"
	)
}

tasks.register<JavaExec>("testStarlightLightQueue") {
	group = "verification"
	description = "Runs dependency-free regression tests for the Starlight queue and block-light propagator."
	dependsOn(starlightQueueTest.classesTaskName)
	classpath = starlightQueueTest.runtimeClasspath
	mainClass.set("net.minecraft.world.lighting.starlight.StarlightLightingTestSuite")
}
