rootProject.name = "kompot"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
    repositories {
        // First, and filtered: an error from any repository in front of it (Central answers GitHub
        // runners 429) fails the plugin lookup as "was not found", with no status code, though the
        // plugin is right here. See sborka's docs/migration.md.
        // Where the build conventions come from. Written out by hand, and it has to be:
        // `pluginManagement` is evaluated before any settings plugin is applied — including the
        // sborka one, which is fetched through it.
        maven("https://reposilite.kotlin.website/snapshots") {
            name = "wip-snapshots"
            // Both groups. The portfolio moved to `io.github.youndie` and sborka is already there —
            // the plugin marker and the jar behind it are under the new one. The old group is still
            // needed for the libraries published before the move: those files did not go anywhere
            // and still resolve under the name they went up with.
            content {
                includeGroupByRegex("io\\.github\\.youndie.*")
                includeGroupByRegex("ru\\.workinprogress.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
        // The Android Gradle plugin is published here and nowhere else. Filtered like every
        // third-party repository in this file: an unfiltered one takes part in resolving EVERY
        // plugin, and when it is unreachable Gradle disables it and fails plugins it never served.
        //
        // Three groups rather than com.android alone: the plugin's own classpath reaches into
        // androidx.databinding and com.google.*, and a filter that admits the plugin but not what it
        // is made of fails at the same point with a longer message.
        google {
            content {
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.google")
            }
        }
    }
}

plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
    // google() and mavenCentral() with their content filters, the snapshot repository, the shared
    // `wip` catalog, and the check that this repository's `.editorconfig` is the one the rest of the
    // portfolio uses. What this file keeps is what is kompot's: Compose's own plugin repository
    // above, and the two ivy repositories the wasmJs toolchain needs below.
    id("io.github.youndie.sborka.settings") version "0.5.0.155"
}

dependencyResolutionManagement {
    // Settings repositories win over module ones — `sborka.repositoriesMode=PREFER_SETTINGS` in
    // gradle.properties, where the reason is written. Nothing here declares its own `repositories`
    // block, and nothing should: a module-level block silently overrides this list, and a
    // dependency declared only here then fails to resolve in exactly that module — with an error
    // that reads "artifact not found" while it resolves fine for the module next door.
    //
    // google() and mavenCentral() are the settings plugin's, with the same group filters this file
    // used to carry.
    repositories {
        // The pictures behind Jewel's icon keys. Jewel itself is on Maven Central; the SVG bundle
        // its standalone theme draws with is published only here, and without it every chevron and
        // combo-box arrow in the studio is a magenta square. Filtered to the one group it serves,
        // for the reason written under the ivy repositories below.
        maven("https://www.jetbrains.com/intellij-repository/releases") {
            name = "IntelliJ platform"
            content { includeGroup("com.jetbrains.intellij.platform") }
        }

        // The Kotlin plugin registers its own repository for the Node and Yarn distributions the
        // wasmJs/js test infrastructure runs on. PREFER_SETTINGS above overrides it, so the lookup
        // falls through to Maven Central and fails with "Could not find org.nodejs:node".
        //
        // Filtered, and that is not decoration: an unfiltered repository takes part in resolving
        // EVERY dependency, and when it is unreachable Gradle disables it and fails everything that
        // had not resolved earlier in the list — including artifacts that are perfectly fine.
        ivy("https://nodejs.org/dist/") {
            name = "Node distributions"
            patternLayout { artifact("v[revision]/[artifact](-v[revision]-[classifier]).[ext]") }
            metadataSources { artifact() }
            content { includeModule("org.nodejs", "node") }
        }
        ivy("https://github.com/yarnpkg/yarn/releases/download") {
            name = "Yarn distributions"
            patternLayout { artifact("v[revision]/[artifact](-v[revision]).[ext]") }
            metadataSources { artifact() }
            content { includeModule("com.yarnpkg", "yarn") }
        }

        // The wasm optimiser a PRODUCTION distribution runs — the first executable wasm target in this
        // build is what asked for it (:kompot-playground). Same story as the two above: the Kotlin
        // plugin registers its own repository for it, PREFER_SETTINGS overrides that, and the lookup
        // falls through to Maven Central, where "com.github.webassembly:binaryen" has never existed.
        ivy("https://github.com/WebAssembly/binaryen/releases/download") {
            name = "Binaryen distributions"
            patternLayout { artifact("version_[revision]/[artifact]-version_[revision]-[classifier].[ext]") }
            metadataSources { artifact() }
            content { includeModule("com.github.webassembly", "binaryen") }
        }
    }
}

// The protocol core: the component tree, actions, modifiers, design-system tokens. Depends on
// nothing else here.
include(":kompot-core")

// The KSP pair. A module marks its components with @KompotComponentMarker and the processor
// generates that module's polymorphic registration and renderer map, so nothing has to be listed
// by hand. Generated code compiles into the marked module's own artifact, which is why a consumer
// never applies KSP itself.
include(":kompot-registry-annotations")
include(":kompot-registry-processor")

// The standard component set — text, containers, lists, pagination — and the form components on
// top of form-core. Both are plug-ins over :kompot-core rather than part of it: an application may
// take one, the other or neither.
include(":kompot-standard")
include(":kompot-forms")

// An image by URL, as a component plug-in of its own. Fetching and caching are the client's
// business; nothing here knows about an image library.
include(":kompot-images")

// The one action that touches authentication: the server hands the client a new session. It
// describes the wire and nothing else — no token storage, no refresh logic.
include(":kompot-auth")

// Server-driven theming: the values a client resolves design-system tokens into. Deliberately free
// of any UI toolkit, because the server that serves a theme has no business depending on Compose.
include(":kompot-theme")

// The reference token set for a Material3 client: ColorToken/TypographyToken constants and nothing
// else. A server authors trees with the same constants a client resolves, which is what an open
// string token is for (SPEC.md §6).
include(":kompot-ds-material")

// The Ktor side: helpers that serialise a polymorphic root correctly, which a plain call.respond
// does not.
include(":kompot-ktor")

// The live-update channel contract. The transport is the application's to implement.
include(":kompot-realtime")

// The server side of that channel: delivery to the subscribers of one instance, plus the bus
// contract between instances. The in-memory bus is the default, so a single-instance application
// needs no infrastructure at all; :kompot-realtime-redis is the multi-instance backend.
include(":kompot-realtime-server")
include(":kompot-realtime-redis")

// Form state: validation, visibility conditions, cross-field rules and server patches. Usable
// without any of the Kompot components — it knows nothing about them.
include(":form-core")

// The standard field set over form-core: text, amount, checkbox, autocomplete, selection, plus the
// rules and conditions that go with them. A plug-in like any other — an application may take it,
// replace it, or add its own field types beside it.
include(":form-standard")

// The glue between the two: one call declares a field and draws the component that fills it, so a
// fieldId cannot drift between the schema and the UI (SPEC.md §9.2 asks for that connectivity; this
// makes breaking it unrepresentable).
include(":kompot-forms-standard")

// Deterministic A/B assignment from (experiment, subject) with no assignment storage, plus the
// header codec that carries the result beside a response.
include(":experiments-core")

// The wire specification: the JSON Schema generator, the validator for the subset it prints, and
// the spec-module definitions of every module above. An application assembles its own spec from
// these plus its own modules — the closed list of types is a property of a build, not of the
// toolkit.
include(":kompot-spec")

// The Compose client. The toolkit ships renderers after all: a registry keyed by wire type, the
// renderers of the standard and form components, the Compose side of a server-driven theme, and the
// Material3 design system they resolve tokens through. What an application still writes is its own
// components and their renderers — the registry is open, the same way the wire types are.
include(":kompot-analytics")
include(":kompot-client")
include(":kompot-forms-client")
include(":kompot-wizard-client")
include(":kompot-theme-client")
include(":kompot-images-client-coil")
include(":kompot-ds-material-compose")

// The preview harness: a response body, rendered by the real renderers, so a server can see the
// screen it just built without a device or a client release in the loop. It photographs nothing
// itself — the screenshot tester does that, and the goldens are the deployment's.
include(":kompot-preview")

// Offline-first screen cache: the store contract plus a cache-first provider with ETag
// revalidation. The concrete storage backend is the application's.
include(":kompot-client-cache")

// The conformance kit: the portable half of it. It walks a server over HTTP and checks the rules a
// schema cannot express — unique ids, form connectivity, ETag revalidation, terminating pagination,
// the idempotency contract. It is the only level that tests a running server rather than a
// description, and the only one that runs against an implementation on any stack.
include(":kompot-tck")

// The same idea pointed the other way: a corpus that holds a CLIENT to the rules it alone carries.
// Data plus an adapter contract, in the toolkit's own vocabulary, so it needs no application to run.
include(":kompot-client-tck")

// The Swift bridge: non-generic wrappers over the reified and suspend calls that the Kotlin/Native
// ObjC export does not publish, plus the unwrapping of value-class tokens that erode at that
// boundary. It builds no Json of its own — which types an application speaks is the application's.
include(":kompot-swift-interop")

// Multi-step flows. wizard-core is the step machine — a pure function of (session, transition,
// draft), with no HTTP, no storage and no idea what a component is — and kompot-wizard is its wire
// side: the step screen, the three transition actions and the resume request.
include(":wizard-core")
include(":kompot-wizard")

// The navigation graph: which deeplink a plain screen answers to and where its tree is fetched
// from. Only for screens that need no client code of their own.
include(":kompot-navigation")

// The version-aligned list of everything published here. Last on purpose: it reads the publications of
// every other module, so it has to be configured after them.
include(":kompot-bom")

// Acting on one item of a list without a form around it. One action, and it is here rather than in
// :kompot-standard so that a profile of "core + standard" keeps its promise of needing no form
// vocabulary at all.
include(":kompot-commands")

// The screen editor. The one module here that is an application rather than a library, and the only
// one with a single target: it draws a screen through the CONSUMER's renderers, which puts it in the
// consumer's classpath and on the desktop JVM. It is not published yet — B-08 asks whether the window
// can exist at all, and publishing it is the next question, not this one.
include(":kompot-studio")

// The build plugin that opens it: one task instead of a `main` and a run configuration in each
// consumer's IDE. Separate from the studio because it runs in Gradle rather than in the window, and a
// module cannot be both.
include(":kompot-studio-gradle-plugin")

// The public showcase: one page in a browser, drawn by the client's own renderers. An application
// like the studio, and like it not a library — but published NOWHERE, which is why it carries no
// publish plugin: a page has no coordinate, and a module in :kompot-bom that nobody resolves is a
// promise to keep for no one. Its single target is the one the client already declares, so the page
// costs a distribution rather than a port.
include(":kompot-playground")
