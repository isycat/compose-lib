// The ditto design standard's parts, one of each for every ditto app. On Compose foundation alone, with no Material, so
// the native desktops can take them too: material3 is published for none of them.
plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    `maven-publish`
}

group = rootProject.group
version = rootProject.version

val compose = "1.13.0"
/** isycat's build of Compose for native Linux and Windows, and JetBrains' own for every other target (https://github.com/isycat/compose-kmp). */
val composeKmp = "$compose-17"
val skiko = "0.156.1"

kotlin {
    jvmToolchain(21)
    explicitApi()
    jvm {
        // Lambdas as classes of their own, which a program's class archive keeps: linked at each start, they hold up its first window.
        compilerOptions { freeCompilerArgs.addAll("-Xlambdas=class", "-Xsam-conversions=class") }
    }
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs { browser { testTask { enabled = false } } }
    // macOS on Compose's own publication, Linux and Windows on compose-kmp's.
    macosArm64()
    linuxX64()
    mingwX64()

    sourceSets {
        commonMain.dependencies {
            api("com.isycat.compose:foundation:$composeKmp")
        }
        // compose-kmp's own API for files carried over a window, which only these two have.
        for (target in listOf("linuxX64Main", "mingwX64Main")) named(target) { kotlin.srcDir("src/desktopNativeMain/kotlin") }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            implementation("org.jetbrains.compose.ui:ui-test-junit4-desktop:$compose")
            runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-linux-x64:$skiko")
            runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-windows-x64:$skiko")
            runtimeOnly("org.jetbrains.skiko:skiko-awt-runtime-macos-arm64:$skiko")
        }
    }
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
    // Where GalleryTest leaves the pictures it draws, to be looked at beside the mocks: -Pditto.pictures=<dir>.
    providers.gradleProperty("ditto.pictures").orNull?.let { systemProperty("ditto.pictures", it) }
    providers.gradleProperty("ditto.only").orNull?.let { systemProperty("ditto.only", it) }
}
