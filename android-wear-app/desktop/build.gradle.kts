import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import java.io.File

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.compose)
}

kotlin {
    jvm("desktop") {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_17)
        }
    }

    sourceSets {
        getByName("desktopMain").dependencies {
            implementation(project(":shared"))
            implementation(project(":shared-ui"))
            implementation("org.jetbrains.compose.desktop:desktop-jvm-macos-arm64:1.10.0")
            implementation("org.jetbrains.compose.ui:ui-tooling-preview:1.12.0")
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.8.1")
            implementation("com.github.ajalt.mordant:mordant:3.1.0")
            implementation("com.github.ajalt.mordant:mordant-coroutines:3.1.0")
        }

        getByName("desktopTest").dependencies {
            implementation(kotlin("test"))
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

composeCompiler {
    stabilityConfigurationFiles.add(rootProject.layout.projectDirectory.file("compose_compiler_config.conf"))
}

tasks.register<JavaExec>("runDesktop") {
    group = "application"
    description = "Runs the MarketWear KMP Desktop application for local testing."
    val desktopCompilation = kotlin.targets.getByName("desktop").compilations.getByName("main")
    classpath(
        desktopCompilation.output.allOutputs,
        configurations.getByName("desktopRuntimeClasspath")
    )
    mainClass.set("com.marketwear.desktop.MainKt")
}

tasks.register<JavaExec>("runHeadlessBridge") {
    group = "application"
    description = "Runs the headless MarketWear KMP bridge server for native macOS SwiftUI."
    val desktopCompilation = kotlin.targets.getByName("desktop").compilations.getByName("main")
    classpath(
        desktopCompilation.output.allOutputs,
        configurations.getByName("desktopRuntimeClasspath")
    )
    mainClass.set("com.marketwear.desktop.MainKt")
    args("--headless")
}

tasks.register<JavaExec>("runTui") {
    group = "application"
    description = "Runs the interactive MarketWear KMP Terminal UI dashboard."
    val desktopCompilation = kotlin.targets.getByName("desktop").compilations.getByName("main")
    classpath(
        desktopCompilation.output.allOutputs,
        configurations.getByName("desktopRuntimeClasspath")
    )
    mainClass.set("com.marketwear.desktop.MainKt")
    args("--tui")
    standardInput = System.`in`
}

tasks.register("generateCliLauncher") {
    val binDir = layout.buildDirectory.dir("cli-bin")
    outputs.dir(binDir)
    doLast {
        val dir = binDir.get().asFile
        dir.mkdirs()
        val launcherFile = File(dir, "marketwear")
        launcherFile.writeText(
            """
            #!/usr/bin/env bash
            set -euo pipefail
            DIR="$(cd "${'$'}(dirname "${'$'}0")/.." && pwd)"

            if [[ -z "${'$'}{JAVA_HOME:-}" ]]; then
              if [[ -x /usr/libexec/java_home ]]; then
                export JAVA_HOME="${'$'}(/usr/libexec/java_home -v 17+ 2>/dev/null || /usr/libexec/java_home 2>/dev/null || true)"
              fi
            fi
            if [[ -z "${'$'}{JAVA_HOME:-}" && -d /opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home ]]; then
              export JAVA_HOME=/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home
            elif [[ -z "${'$'}{JAVA_HOME:-}" && -d /opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home ]]; then
              export JAVA_HOME=/opt/homebrew/opt/openjdk@21/libexec/openjdk.jdk/Contents/Home
            fi

            JAVACMD="${'$'}{JAVA_HOME:+${'$'}JAVA_HOME/bin/}java"
            exec "${'$'}JAVACMD" -cp "${'$'}DIR/lib/*:${'$'}DIR/lib" com.marketwear.desktop.MainKt --tui "${'$'}@"
            """.trimIndent() + "\n"
        )
        launcherFile.setExecutable(true)
    }
}

tasks.register<Tar>("packageCliDistribution") {
    group = "distribution"
    description = "Assembles standalone marketwear-cli distribution tarball for Homebrew formula."
    dependsOn("desktopJar", "generateCliLauncher")

    archiveFileName.set("marketwear-cli-1.0.0.tar.gz")
    destinationDirectory.set(rootProject.layout.projectDirectory.dir("../dist").asFile)
    compression = Compression.GZIP
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE

    val desktopCompilation = kotlin.targets.getByName("desktop").compilations.getByName("main")
    val runtimeClasspath = configurations.getByName("desktopRuntimeClasspath")

    into("marketwear-cli-1.0.0") {
        from(tasks.named("desktopJar")) {
            into("lib")
        }
        from(runtimeClasspath) {
            into("lib")
        }
        from(tasks.named("generateCliLauncher")) {
            into("bin")
        }
    }
}
