plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.kotlin.serialization)
    `maven-publish`
}

group = "com.netonstream"
version = providers.gradleProperty("adapterVersion").getOrElse("1.0.0-beta25")
val netonVersion = providers.gradleProperty("netonVersion").getOrElse("1.0.0-beta25")

repositories {
    providers.gradleProperty("neton.repository").orNull?.let { path ->
        exclusiveContent {
            forRepository { maven { url = uri(path) } }
            filter { includeModuleByRegex("com[.]netonstream", "neton-.*") }
        }
    }
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation { keepLocallyUnsupportedTargets.set(false) }
    if (org.gradle.internal.os.OperatingSystem.current().isMacOsX) {
        val sdk = providers.exec { commandLine("xcrun", "--sdk", "macosx", "--show-sdk-path") }
            .standardOutput.asText.get().trim()
        targets.withType<org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget>().configureEach {
            if (konanTarget.family.isAppleFamily) binaries.all { linkerOpts("-L$sdk/usr/lib/swift") }
        }
    }
}

publishing { repositories { maven { name = "stagingLocal"; url = uri(layout.buildDirectory.dir("staging-repo")) } } }
tasks.withType<org.gradle.api.publish.maven.tasks.AbstractPublishToMaven>().configureEach {
    doFirst { require(providers.gradleProperty("neton.local").orNull != "true") { "Publish only against packaged Neton dependencies" } }
}

repositories {
    // Explicit artifact verification, never an implicit mavenLocal fallback.
    providers.gradleProperty("hyper4k.repository").orNull?.let { path ->
        val repository = rootProject.file(path)
        require(repository.isDirectory) { "Hyper4k artifact repository does not exist: $repository" }
        exclusiveContent {
            forRepository {
                maven { url = repository.toURI() }
            }
            filter { includeModuleByRegex("com[.]netonstream", "hyper4k(-.*)?") }
        }
    }
    mavenCentral()
}

kotlin {
    macosArm64()
    macosX64()
    linuxX64()
    linuxArm64()
    mingwX64()

    sourceSets {
        val nativeMain by creating {
            dependsOn(commonMain.get())
            dependencies {
                api("com.netonstream:neton-http:$netonVersion")
                api("com.netonstream:neton-core:$netonVersion")
                implementation("com.netonstream:neton-logging:$netonVersion")
                // 0.9.2 includes peerAddress. Source substitution is explicit opt-in.
                implementation("com.netonstream:hyper4k:0.9.5")
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
            }
        }
        val nativeTest by creating {
            dependsOn(commonTest.get())
            dependencies {
                implementation(kotlin("test"))
            }
        }
        // The client conformance suite's origin talks BSD sockets: POSIX targets.
        val posixTest by creating {
            dependsOn(nativeTest)
        }
        // The server-side streaming checks use an Apple-only socket client for now.
        val appleTest by creating {
            dependsOn(posixTest)
        }

        macosArm64Main.get().dependsOn(nativeMain)
        macosX64Main.get().dependsOn(nativeMain)
        linuxX64Main.get().dependsOn(nativeMain)
        linuxArm64Main.get().dependsOn(nativeMain)
        mingwX64Main.get().dependsOn(nativeMain)
        macosArm64Test.get().dependsOn(appleTest)
        macosX64Test.get().dependsOn(appleTest)
        linuxX64Test.get().dependsOn(posixTest)
        linuxArm64Test.get().dependsOn(posixTest)
        mingwX64Test.get().dependsOn(nativeTest)
    }
}
