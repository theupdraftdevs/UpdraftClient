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


// Dependency-free regression harness for the primitive Starlight work queue.
tasks.register<JavaExec>("testStarlightLightQueue") {
	group = "verification"
	description = "Runs deterministic regression tests for StarlightLightQueue."
	dependsOn(tasks.named("testClasses"))
	classpath = sourceSets["main"].runtimeClasspath + sourceSets["test"].runtimeClasspath
	mainClass.set("net.minecraft.world.lighting.starlight.StarlightLightQueueTest")
}
