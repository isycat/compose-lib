plugins {
    kotlin("multiplatform")
    id("org.jetbrains.compose")
    kotlin("plugin.compose")
    kotlin("plugin.serialization")
    `maven-publish`
}

group = "com.isycat.compose"
version = findProperty("version")?.toString()?.takeIf { it.isNotBlank() && it != "unspecified" } ?: "1.0.2-SNAPSHOT"

// The components (commonMain) run wherever Compose does: the desktop (jvm) and the browser (wasmJs). What only a
// desktop has (the embedded browser, speech, the native file dialogs and the Windows integrations) is in jvmMain.
kotlin {
    jvmToolchain(21)
    compilerOptions {
        // FileTypeFilter is an expected class, so the desktop keeps the one it always had.
        freeCompilerArgs.add("-Xexpect-actual-classes")
    }
    jvm()
    @OptIn(org.jetbrains.kotlin.gradle.ExperimentalWasmDsl::class)
    wasmJs {
        browser {
            // No browser tests: the components are tested on the desktop.
            testTask { enabled = false }
        }
    }

    sourceSets {
        commonMain.dependencies {
            // The ditto design standard's parts, which an app takes with this library.
            api(project(":compose-lib-ditto"))
            implementation(compose.runtime)
            implementation(compose.foundation)
            implementation(compose.ui)
            implementation(compose.material3)
            implementation(compose.materialIconsExtended)
            // Fonts bundled with the components, so they draw the same on every platform.
            implementation(compose.components.resources)
            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.10.2")
            // Code themes: VS Code's theme and settings files are JSON with comments.
            implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.12.0")
        }
        jvmMain.dependencies {
            // For every system alike: a program names the library of the systems it runs on (compose.desktop.currentOs).
            implementation(compose.desktop.common)

            // Embedded browser
            implementation("io.github.kevinnzou:compose-webview-multiplatform:2.0.3")

            implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.10.2")


            // For TTS and native integration
            implementation("net.java.dev.jna:jna:5.14.0")
            implementation("net.java.dev.jna:jna-platform:5.14.0")
        }
        jvmTest.dependencies {
            implementation(kotlin("test"))
            // Skia's native code for the system the tests run on.
            runtimeOnly(compose.desktop.currentOs)
            // runComposeUiTest: drive real components (clicks, right-clicks, popups) in tests.
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
    }
}

compose.resources {
    packageOfResClass = "com.isycat.compose.resources"
    publicResClass = false
}

tasks.named<Test>("jvmTest") {
    useJUnitPlatform()
}

// Wasm browser tests are intentionally disabled above; skip Compose's wasm test-bundle preflight check.
tasks.matching { it.name == "checkComposeUiTestConfigurationForWasmJs" }.configureEach {
    enabled = false
}

// Kotlin Multiplatform makes a publication per target (compose-lib, compose-lib-jvm, compose-lib-wasm-js); a desktop
// app asking for com.isycat.compose:compose-lib gets the jvm one through Gradle's module metadata.
allprojects {
    plugins.withId("maven-publish") {
        extensions.configure<PublishingExtension> {
            repositories {
                fun isycat(id: String, address: String) = maven {
                    name = id
                    url = uri(address)
                    credentials(HttpHeaderCredentials::class) {
                        name = "Authorization"
                        value = "Bearer " + (System.getenv("ISYCAT_REPO_MASTER_TOKEN") ?: "")
                    }
                    authentication { create<HttpHeaderAuthentication>("header") }
                }
                isycat("Isycat", "https://repo.isycat.com")
                isycat("IsycatPrivate", "https://repo.isycat.com/private")
            }
            publications.withType<MavenPublication>().configureEach {
                pom {
                    name.set(if (project == rootProject) "Compose Lib" else "Compose Lib ditto")
                    description.set(if (project == rootProject) "Reusable Compose components and utilities, for the desktop and the browser" else "The ditto design standard's parts for Compose, on foundation alone")
                    url.set("https://github.com/isycat/compose-lib")

                    licenses {
                        license {
                            name.set("MIT License")
                            url.set("https://opensource.org/licenses/MIT")
                        }
                    }

                    developers {
                        developer {
                            id.set("isycat")
                            name.set("isycat")
                        }
                    }

                    scm {
                        connection.set("scm:git:git://github.com/isycat/compose-lib.git")
                        developerConnection.set("scm:git:ssh://github.com/isycat/compose-lib.git")
                        url.set("https://github.com/isycat/compose-lib")
                    }
                }
            }
        }
    }
}
