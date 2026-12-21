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
    iosArm64()
    iosSimulatorArm64()
    wasmJs { browser() }

    sourceSets {
        commonMain {
            dependencies {
                api(projects.kompotCore)
                // TextComponent.styleKey(): unwrapping a TypographyToken (see KompotTokenBridge).
                api(projects.kompotStandard)
                api(projects.formCore)
                // KompotFormResponse and FormPatchRequest travel through the JSON bridge.
                api(projects.kompotForms)
                // An image's tint is a ColorToken, erased at the ObjC export boundary.
                api(projects.kompotImages)
                // UpdateComponentMessage needs the same non-generic escape hatch as a component does.
                api(projects.kompotRealtime)
                // The wizard actions and WizardResumeRequest travel through the bridge as well.
                api(projects.kompotWizard)
                api(projects.wizardCore)
                api(libs.kotlinx.serialization.json)
                api(libs.kotlinx.coroutines.core)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
            }
        }
    }
}
