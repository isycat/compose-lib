import org.gradle.api.artifacts.CacheableRule
import org.gradle.api.artifacts.ComponentMetadataContext
import org.gradle.api.artifacts.ComponentMetadataRule
import org.gradle.api.attributes.Attribute
import javax.inject.Inject

// The ditto design standard's parts, one of each for every ditto app. On Compose foundation alone, with no Material, so
// the native desktops can take them too: material3 is published for none of them.
plugins {
    kotlin("multiplatform")
    kotlin("plugin.compose")
    `maven-publish`
}

group = rootProject.group
version = rootProject.version

val compose = "1.12.2"
val skiko = "0.150.2"

kotlin {
    jvmToolchain(21)
    explicitApi()
    jvm()
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs { browser { testTask { enabled = false } } }
    // macOS on Compose's own publication, Linux and Windows on compose-kmp's (NativeDesktops below).
    macosArm64()
    linuxX64()
    mingwX64()

    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.compose.foundation:foundation:$compose")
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

/**
 * Compose for the native desktops JetBrains does not publish (Linux, Windows): each module compose-kmp builds
 * (https://github.com/isycat/compose-kmp) becomes a variant of Compose's own module, as ditto-editor-module-host's
 * ComposeNativeVariants does it, so this build names Compose's coordinates only.
 */
@CacheableRule
abstract class NativeDesktops @Inject constructor(private val module: String, private val revision: Int, private val targets: Map<String, String>) :
    ComponentMetadataRule {
    override fun execute(context: ComponentMetadataContext) {
        val version = context.details.id.version
        for ((target, konan) in targets) context.details.addVariant("${target}ApiElements-published") {
            attributes {
                attribute(Attribute.of("org.gradle.category", String::class.java), "library")
                attribute(Attribute.of("org.gradle.jvm.environment", String::class.java), "non-jvm")
                attribute(Attribute.of("org.gradle.usage", String::class.java), "kotlin-api")
                attribute(Attribute.of("org.jetbrains.kotlin.platform.type", String::class.java), "native")
                attribute(Attribute.of("org.jetbrains.kotlin.native.target", String::class.java), konan)
            }
            withDependencies { add("com.isycat.compose:$module-${target.lowercase()}:$version-$revision") }
        }
    }
}

dependencies {
    val targets = mapOf("linuxX64" to "linux_x64", "mingwX64" to "mingw_x64")
    val modules = mapOf(
        "ui-util" to "ui", "ui-geometry" to "ui", "ui-unit" to "ui", "ui-graphics" to "ui", "ui-text" to "ui",
        "ui-skiko" to "ui", "ui-backhandler" to "ui", "ui" to "ui", "animation-core" to "animation", "animation" to "animation",
        "foundation-layout" to "foundation", "foundation" to "foundation",
    )
    for ((module, group) in modules) {
        components.withModule("org.jetbrains.compose.$group:$module", NativeDesktops::class.java) { params(module, 10, targets) }
    }
    components.withModule("org.jetbrains.skiko:skiko", NativeDesktops::class.java) { params("skiko", 1, mapOf("mingwX64" to "mingw_x64")) }
}
