// Paints orchard specs with Skia. This build is separate from the Compose app in :app.
// From the repo root:
//   ./gradlew -p skia test
//   ./gradlew -p skia run --args="--page counter"
//   ./gradlew -p skia run --args="--page counter --png counter.png"

plugins {
    kotlin("jvm") version "2.0.21"
    application
}

application {
    mainClass.set("dev.catalog.orchard.skia.MainKt")
    applicationDefaultJvmArgs = listOf("-Dskiko.renderApi=SOFTWARE_FAST")
}

val skikoVersion = "0.8.18"
val osName = System.getProperty("os.name")
val targetOs = when {
    osName == "Mac OS X" -> "macos"
    osName.startsWith("Win") -> "windows"
    osName.startsWith("Linux") -> "linux"
    else -> error("Unsupported OS: $osName")
}
val targetArch = when (val arch = System.getProperty("os.arch")) {
    "x86_64", "amd64" -> "x64"
    "aarch64" -> "arm64"
    else -> error("Unsupported arch: $arch")
}

dependencies {
    implementation("org.jetbrains.skiko:skiko-awt-runtime-$targetOs-$targetArch:$skikoVersion")
    implementation("org.json:json:20240303")
    testImplementation(kotlin("test-junit5"))
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

tasks.named<JavaExec>("run") {
    workingDir = rootProject.projectDir.parentFile
}

tasks.test {
    useJUnitPlatform()
    systemProperty("java.awt.headless", "true")
}
