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

// JVM only, as it was: this DSL builds a form on the server, and nothing in the iOS framework exports
// it. Widening the target set is a decision for whoever needs it, not a side effect of a move.
kotlin {
    @OptIn(org.jetbrains.kotlin.gradle.dsl.abi.ExperimentalAbiValidation::class)
    abiValidation { }

    jvm()

    sourceSets {
        commonMain {
            dependencies {
                api(projects.kompotCore)
                api(projects.kompotStandard)
                api(projects.kompotForms)
                api(projects.formCore)
                api(projects.formStandard)
                api(libs.kotlinx.serialization.json)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
            }
        }
    }
}
