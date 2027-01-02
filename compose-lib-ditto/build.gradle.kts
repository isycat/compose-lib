// The ditto design standard's parts were here. They are in a repository of their own now, as com.isycat:ditto-compose-components
// (https://github.com/isycat/ditto-compose-components), in the same package. This brings them, so that a program naming this
// module as well as the new one has each part once.
plugins {
    kotlin("multiplatform")
    `maven-publish`
}

group = rootProject.group
version = rootProject.version

kotlin {
    jvmToolchain(21)
    jvm()
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs { browser { testTask { enabled = false } } }
    macosArm64()
    linuxX64()
    mingwX64()

    sourceSets {
        commonMain.dependencies {
            api("com.isycat:ditto-compose-components:0.73.0")
        }
    }
}
