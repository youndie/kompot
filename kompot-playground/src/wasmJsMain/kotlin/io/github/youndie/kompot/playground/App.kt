package io.github.youndie.kompot.playground

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.youndie.kompot.KompotActionHandler
import io.github.youndie.kompot.KompotDegradationSink
import io.github.youndie.kompot.LocalKompotDesignSystem
import io.github.youndie.kompot.LocalKompotRegistry
import io.github.youndie.kompot.ds.material.KompotOverlayHost
import io.github.youndie.kompot.ds.material.KompotOverlays
import io.github.youndie.kompot.ds.material.Material3DesignSystem
import io.github.youndie.kompot.ds.material.withOverlays
import io.github.youndie.kompot.ds.material.withSnackbarMessages
import io.github.youndie.kompot.preview.KompotPreview
import io.github.youndie.kompot.preview.decodeKompotBody

// The page, read left to right in three numbered steps: which body (1), what it says (2), and which
// client reads it — with the screen that client draws (3). Body on the left, screen on the right, as
// it always was; what changed is that each step is a pane of its own instead of every control on the
// page competing in one grey register.
//
// Nothing here assembles a registry or a Json of its own: both belong to a ClientMode, because "which
// client" is the question the page asks. See ClientSwitch.kt.
@Composable
public fun PlaygroundApp() {
    MaterialTheme {
        Surface(Modifier.fillMaxSize()) {
            var mode by remember { mutableStateOf(ClientMode.CURRENT) }

            // What is being typed, and what was last understood. They are the same string almost
            // always, and the whole reason for keeping two is the gap between them: a person adding a
            // property has an unparseable body between two keystrokes, and a page that blanked the
            // screen on every keystroke would be unusable exactly while it is being used.
            var example by remember { mutableStateOf(EXAMPLES.first()) }
            var text by remember { mutableStateOf(example.body) }
            var drawn by remember { mutableStateOf(example.body) }
            var failure by remember { mutableStateOf<String?>(null) }

            // Whether the reader has typed into the body since it was last chosen: what makes "Reset"
            // mean something. The switch rewriting the body is not an edit — it is the server's half.
            var edited by remember { mutableStateOf(false) }

            // The word the other clients do not know. Chosen among the types the body sends, and
            // re-chosen only when a new body no longer sends it.
            var word by remember { mutableStateOf(example.body.chooseWord(null) ?: "") }
            val client = remember(mode, word) { PlaygroundClient(mode, word) }

            val log = remember { DegradationLog() }

            // Which node the reader is pointing at. Null is a real state and the common one: the page
            // is read before it is poked.
            var selectedId by remember { mutableStateOf<String?>(null) }

            // The decode happens HERE, on the edit, rather than inside the composition of the right
            // pane: a throw during composition takes the whole page down, and a page that dies on a
            // missing brace tells a stranger the toolkit is broken when what broke is their comma.
            fun offer(
                next: String,
                reading: PlaygroundClient = client,
            ) {
                text = next
                val error = runCatching { reading.json.decodeKompotBody(next) }.exceptionOrNull()
                failure = error?.let { it.message ?: it.toString() }
                if (error == null) drawn = next
            }

            fun type(next: String) {
                edited = true
                offer(next)
            }

            // The client changes, and with it one thing in the BODY: whether the server named an
            // equivalent. That half is not the client's to decide (SPEC.md §2.1), so it happens to the
            // text in the editor where it can be seen, rather than quietly inside the render.
            fun switchTo(next: ClientMode) {
                mode = next
                offer(text.withServerFallback(next.serverNamesFallback, word), PlaygroundClient(next, word))
            }

            // Another word taken away moves the server's half with it: the equivalent belongs to the
            // nodes of the type this client cannot read.
            fun takeAway(next: String) {
                word = next
                offer(text.withServerFallback(mode.serverNamesFallback, next), PlaygroundClient(mode, next))
            }

            // Choosing an example replaces the body and keeps the client: which client is looking is
            // the reader's other axis, and losing it on every example would make the two impossible to
            // compare.
            fun show(next: Example) {
                example = next
                selectedId = null
                edited = false
                val nextWord = next.body.chooseWord(word) ?: ""
                word = nextWord
                offer(
                    next.body.withServerFallback(mode.serverNamesFallback, nextWord),
                    PlaygroundClient(mode, nextWord),
                )
            }

            val body: @Composable (Modifier) -> Unit = { modifier ->
                BodyPanel(
                    drawn = drawn,
                    text = text,
                    failure = failure,
                    edited = edited,
                    unknownTypes = log.unknownTypes,
                    selectedId = selectedId,
                    onSelect = { selectedId = it },
                    onChange = ::type,
                    onReset = { show(example) },
                    modifier = modifier,
                )
            }

            val clientPane: @Composable (Modifier, Dp?) -> Unit = { modifier, screenHeight ->
                ClientPane(
                    client = client,
                    words = remember(drawn) { drawn.componentTypes() },
                    body = drawn,
                    log = log,
                    selectedId = selectedId,
                    onModeChange = ::switchTo,
                    onWordChange = ::takeAway,
                    screenHeight = screenHeight,
                    modifier = modifier,
                )
            }

            // The pane the client lives in is set apart by its ground: it is the one that shows a RESULT,
            // and everything else on the page is a control or a source.
            val stage = MaterialTheme.colorScheme.surfaceContainerLow

            BoxWithConstraints(Modifier.fillMaxSize()) {
                when {
                    // Three columns: the examples get one of their own, the list being the tour.
                    maxWidth >= WIDE -> {
                        Column(Modifier.fillMaxSize()) {
                            Header(compact = false)
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth().weight(1f)) {
                                Column(
                                    Modifier.width(EXAMPLES_WIDTH).fillMaxHeight().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    StepTitle(1, "Example")
                                    ExampleList(example, ::show, Modifier.fillMaxWidth().weight(1f))
                                }
                                VerticalDivider()
                                body(Modifier.weight(BODY_WEIGHT).fillMaxHeight().padding(16.dp))
                                VerticalDivider()
                                clientPane(
                                    Modifier
                                        .weight(1f - BODY_WEIGHT)
                                        .fillMaxHeight()
                                        .background(stage)
                                        .padding(16.dp),
                                    null,
                                )
                            }
                        }
                    }

                    // Two columns: the examples fold into a menu above the body they choose.
                    maxWidth >= MEDIUM -> {
                        Column(Modifier.fillMaxSize()) {
                            Header(compact = false)
                            HorizontalDivider()
                            Row(Modifier.fillMaxWidth().weight(1f)) {
                                Column(
                                    Modifier.weight(BODY_WEIGHT).fillMaxHeight().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    StepTitle(1, "Example")
                                    ExampleMenu(example, ::show, Modifier.fillMaxWidth())
                                    Spacer(Modifier.height(4.dp))
                                    body(Modifier.fillMaxWidth().weight(1f))
                                }
                                VerticalDivider()
                                clientPane(
                                    Modifier
                                        .weight(1f - BODY_WEIGHT)
                                        .fillMaxHeight()
                                        .background(stage)
                                        .padding(16.dp),
                                    null,
                                )
                            }
                        }
                    }

                    // A phone: one column that scrolls, the three steps in their order, each pane with a
                    // height of its own — a pane that scrolls inside a page that scrolls has to have one.
                    else -> {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                            Header(compact = true)
                            HorizontalDivider()
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                StepTitle(1, "Example")
                                ExampleMenu(example, ::show, Modifier.fillMaxWidth())
                                Spacer(Modifier.height(4.dp))
                                body(Modifier.fillMaxWidth().height(COMPACT_BODY_HEIGHT))
                            }
                            clientPane(Modifier.fillMaxWidth().background(stage).padding(16.dp), COMPACT_SCREEN_HEIGHT)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Header(compact: Boolean) {
    val uri = LocalUriHandler.current
    val links: @Composable () -> Unit = {
        TextButton(onClick = { uri.openUri(SPEC_URL) }) { Text("Spec") }
        OutlinedButton(onClick = { uri.openUri(REPOSITORY_URL) }) { Text("GitHub") }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.Bottom) {
                Text("kompot", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    " playground",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            if (!compact) {
                Text(
                    TAGLINE,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    modifier = Modifier.weight(1f),
                )
                links()
            }
        }
        // On a phone the title alone fills the row: the sentence and the links go under it rather than
        // squeezing a button into a column of single letters.
        if (compact) {
            Text(
                TAGLINE,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
            Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) { links() }
        }
    }
}

@Composable
private fun ClientPane(
    client: PlaygroundClient,
    words: List<String>,
    body: String,
    log: DegradationLog,
    selectedId: String?,
    onModeChange: (ClientMode) -> Unit,
    onWordChange: (String) -> Unit,
    screenHeight: Dp?,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        StepTitle(3, "Client", hint = "Which client reads the body, and what it does with a type it does not know")

        // Cleared HERE rather than in an effect, and the ordering is the whole reason: this runs before
        // the render pane below composes, while a LaunchedEffect would run after it — wiping the very
        // entries the sink had just reported.
        remember(client, body) { log.clear() }

        ClientSwitch(
            client = client,
            words = words,
            onModeChange = onModeChange,
            onWordChange = onWordChange,
            modifier = Modifier.fillMaxWidth(),
        )

        DegradationLogPane(log = log, modifier = Modifier.fillMaxWidth())

        // REMEMBERED, and not for speed: LocalKompotDegradationSink is a static composition local, so a
        // new instance on every composition invalidates the whole render subtree — with a sink that
        // writes state the pane beside it reads, that is a loop rather than a slowdown.
        val sink =
            remember(log) {
                KompotDegradationSink { kind, originalType, outcome -> log.report(kind, originalType, outcome) }
            }

        // The one action the page can answer without a server: show_message is drawn by the design
        // system, so a button whose action is a message shows it here exactly as an app would.
        // Everything else a tap raises still goes nowhere — there is no server behind the page.
        val messages = remember { SnackbarHostState() }
        val scope = rememberCoroutineScope()
        val overlays = remember { KompotOverlays() }
        val actionHandler =
            remember(messages, scope, overlays) {
                // The message's own button goes back to the top of the chain, as it must in an app;
                // so does everything raised inside a presented tree (KompotOverlayHost below).
                lateinit var top: KompotActionHandler
                top =
                    KompotActionHandler {}
                        .withSnackbarMessages(
                            messages,
                            scope,
                        ) { top.handle(it) }
                        .withOverlays(overlays)
                top
            }

        Box(
            Modifier.fillMaxWidth().then(
                if (screenHeight ==
                    null
                ) {
                    Modifier.weight(1f)
                } else {
                    Modifier.height(screenHeight)
                },
            ),
            contentAlignment = Alignment.TopCenter,
        ) {
            Phone(Modifier.fillMaxHeight()) {
                // Scrolls, because a body is as long as its author makes it and a clipped screen looks
                // like a renderer that lost the rest.
                Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    KompotPreview(
                        body = body,
                        actionHandler = actionHandler,
                        // Decorated, not replaced: the outline is added around the renderer the client
                        // really has, so what is drawn inside the frame is still the client's own work.
                        registry = remember(client, selectedId) { client.registry.outlining(selectedId) },
                        designSystem = Material3DesignSystem(),
                        json = client.json,
                        // The WHOLE sink rather than onDegraded, because the page's subject is the one
                        // fact onDegraded drops: whether anything was drawn in the node's place. Without
                        // it the second and third states of the switch report the same line.
                        //
                        // It also replaces the loud default: KompotPreview fails on degradation so that
                        // a screenshot never records a hole as the expected picture, and here the hole
                        // IS the subject — a throw would be a blank page in somebody's browser.
                        degradationSink = sink,
                    )
                }
                // Over the screen's bottom edge, where an app shows it — not in a row of the page.
                SnackbarHost(messages, Modifier.align(Alignment.BottomCenter))
            }
        }

        // With the same registry and design system the screen draws with: a presented tree is the
        // client's own renderers too.
        CompositionLocalProvider(
            LocalKompotRegistry provides client.registry,
            LocalKompotDesignSystem provides Material3DesignSystem(),
        ) {
            KompotOverlayHost(overlays, actionHandler)
        }
    }
}

// The screen, framed as one. Without a frame the client's output sat on the page's own ground in the
// page's own font, and the eye could not tell where the page ended and the server-driven screen began
// — on a page whose claim is that the screen is somebody else's JSON.
@Composable
private fun Phone(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    Surface(
        modifier = modifier.widthIn(max = PHONE_WIDTH).fillMaxWidth(),
        shape = RoundedCornerShape(36.dp),
        color = MaterialTheme.colorScheme.inverseSurface,
        shadowElevation = 6.dp,
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(10.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Box(Modifier.fillMaxSize(), content = content)
        }
    }
}

private const val TAGLINE =
    "Server-driven UI for Kotlin Multiplatform: the server answers with JSON, the client draws it with its own " +
        "Compose renderers — and survives the types it has never heard of."

private const val REPOSITORY_URL = "https://github.com/youndie/kompot"
private const val SPEC_URL = "https://github.com/youndie/kompot/blob/main/kompot-spec/SPEC.md"

// Where the examples get a column of their own, and where the page stops having columns at all.
private val WIDE = 1180.dp
private val MEDIUM = 760.dp

private val EXAMPLES_WIDTH = 272.dp

// Not a golden ratio and not a guess: the body is read in a monospace column where a long line is
// common, and the screen is the thing being looked at.
private const val BODY_WEIGHT = 0.44f

// A phone's width, so that the bodies are drawn the size the clients they describe are.
private val PHONE_WIDTH = 420.dp

private val COMPACT_BODY_HEIGHT = 360.dp
private val COMPACT_SCREEN_HEIGHT = 640.dp
