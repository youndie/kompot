plugins {
    kotlin("multiplatform")
    alias(wip.plugins.androidKotlinMultiplatformLibrary)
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
    androidLibrary {
        namespace = "io.github.youndie.kompot.commands"
        compileSdk = 37
        minSdk = 24
        // The common tests run on this target too. They pass on jvm already and the modules are
        // common code with no expect/actual, so this is not about a second answer — it is about the
        // target that has none: without it the plugin skips them with a warning, and a suite nobody
        // runs on a platform is the same silence as a suite that does not exist.
        withHostTest {}
    }
    iosArm64()
    iosSimulatorArm64()
    wasmJs { browser() }

    sourceSets {
        commonMain {
            dependencies {
                api(projects.kompotCore)
                // form-core, not kompot-forms: this module needs the VALUE vocabulary, not the form
                // envelope. form-core depends on nothing of kompot's, so taking it does not drag a
                // form's UI, its schema or its patch protocol along.
                api(projects.formCore)
                // For UpdateComponentMessage: an `update` carries the frames of the update channel
                // (SPEC.md §10), delivered by an answer rather than by the channel. Not the other way
                // round — the channel module stays free of actions, so nobody assembling a Json has a
                // second module to remember for `update` to decode (see UpdateAction).
                api(projects.kompotRealtime)
                api(libs.kotlinx.serialization.json)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(projects.formStandard)
                // Only to write updates the way a server does, with the screen DSL.
                implementation(projects.kompotStandard)
            }
        }
    }
}
