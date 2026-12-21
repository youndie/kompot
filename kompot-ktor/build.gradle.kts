plugins {
    kotlin("multiplatform")
    kotlin("plugin.serialization")
    id("io.github.youndie.sborka.kmp")
    id("io.github.youndie.sborka.lint")
    // Mutation testing (kaputt, through sborka): nothing is instrumented until `mutationTest` is named;
    // then the lines changed since origin/main are.
    id("io.github.youndie.sborka.mutation")
    alias(libs.plugins.dokka)
    id("io.github.youndie.sborka.publish")
}

kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation { }

    jvm()

    sourceSets {
        commonMain {
            dependencies {
                // Every function here is an extension on ApplicationCall taking or returning a
                // KompotComponent, so both are part of this module's own API rather than an internal detail.
                api(projects.kompotCore)
                // For respondKompotUpdate: its block is the update builder, so the type is this module's
                // API too. kompot-commands brings the realtime frame and the form values with it.
                api(projects.kompotCommands)
                // Only the header format (ExperimentHeaderCodec). This module neither assigns
                // variants nor decides what to show; it transports a decision the application has
                // already made. See ExperimentHeaders.kt.
                implementation(projects.experimentsCore)
                // Only the presentation header's name and words (PresentationHeader); see PresentationHeaders.kt.
                implementation(projects.kompotNavigation)
                api(libs.ktor.serverCore)
                implementation(libs.ktor.serverContentNegotiation)
                implementation(libs.ktor.serializationJson)
                implementation(libs.ktor.serverStatusPages)

                api(libs.kotlinx.serialization.json)
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(projects.kompotStandard)
                implementation(libs.ktor.serverTestHost)
                implementation(libs.ktor.serverContentNegotiation)
                implementation(libs.ktor.serializationJson)
            }
        }
    }
}
