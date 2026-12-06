package io.github.youndie.kompot.playground

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import io.github.youndie.kompot.KompotDegradationKind
import io.github.youndie.kompot.KompotDegradationOutcome

// WHAT THE CLIENT DID NOT UNDERSTAND, in its own words.
//
// Without this the second state of the switch is an empty space, and an empty space is not a
// mechanism: a hole says nothing about itself, which is exactly why the toolkit grew a degradation
// sink in the first place. Here it is the difference between "the screen is broken" and "this node
// was unfamiliar and the screen survived it".
public class DegradationLog {
    private val entries = mutableStateListOf<String>()

    // The wire types this client did not draw properly, as the sink named them. The tree marks its
    // nodes from this rather than from a guess at the profile, so the two halves of the page cannot
    // disagree about what was unfamiliar.
    //
    // BOTH kinds now, which they could not be before B-34: UNRENDERABLE_COMPONENT used to report the
    // Kotlin class name, matching no "type" in the body, so including it would have been a mark that
    // silently never fires. Both kinds name the wire type now, and both mean the same thing to the
    // reader of a tree — this node is not on screen the way the body asked for.
    private val unknown = mutableStateListOf<String>()

    public val lines: List<String> get() = entries

    public val unknownTypes: Set<String> get() = unknown.toSet()

    public fun clear() {
        entries.clear()
        unknown.clear()
    }

    // Called from inside composition, by the render pane, and read by a composable beside it. Appending
    // unconditionally would append again on every recomposition — including the one the append itself
    // causes — and the page would grow a line per frame for ever. Distinct entries make the write
    // idempotent, and that is also the honest shape of the thing: the log answers what this client
    // failed to understand, not how many times the pane was composed.
    public fun report(
        kind: KompotDegradationKind,
        originalType: String,
        outcome: KompotDegradationOutcome,
    ) {
        // The toolkit's own words, taken from the default sink in Degradation.kt rather than invented
        // here: what a deployment reads in its logs and what this page shows should be one sentence,
        // or the page teaches a vocabulary nobody else uses.
        val line = "$kind  \"$originalType\"  ${outcome.name.lowercase()}"
        if (line !in entries) entries += line
        if (kind != KompotDegradationKind.UNKNOWN_ACTION && originalType !in unknown) unknown += originalType
    }
}

// The report sits right under the switch rather than below the screen: the switch is the cause and this
// is the effect, and a reader who had to scroll between the two never connected them.
//
// Three colours for three answers, and they are a traffic light on purpose: everything understood,
// a type the server had an equivalent for, a hole. A fallback drawn is the protocol doing its job, and
// painting it the red of a hole would say the opposite of what the page is there to say. The scheme has
// no green or amber of its own, so the two are the page's — they colour the page's verdict, never the
// client's screen.
@Composable
internal fun DegradationLogPane(
    log: DegradationLog,
    modifier: Modifier = Modifier,
) {
    val lines = log.lines
    val replaced =
        lines.isNotEmpty() && lines.all { it.endsWith(KompotDegradationOutcome.SERVER_FALLBACK.name.lowercase()) }
    val verdict =
        when {
            lines.isEmpty() -> {
                UNDERSTOOD
            }

            replaced -> {
                REPLACED
            }

            else -> {
                Verdict(
                    MaterialTheme.colorScheme.errorContainer,
                    MaterialTheme.colorScheme.onErrorContainer,
                    MaterialTheme.colorScheme.error,
                )
            }
        }

    Surface(
        color = verdict.container,
        contentColor = verdict.content,
        shape = MaterialTheme.shapes.medium,
        modifier = modifier,
    ) {
        Column(
            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Dot(verdict.mark)
                Text(
                    when {
                        lines.isEmpty() -> "Nothing to report — every type on the wire was known to it."
                        replaced -> "The client drew the server's equivalent for a type it does not know:"
                        else -> "The client reported what it could not draw:"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            // The toolkit's own words, verbatim and in monospace: they are what a deployment greps its
            // logs for, so the page shows them rather than a paraphrase.
            lines.forEach { line ->
                Text(
                    line,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(start = 16.dp),
                )
            }
        }
    }
}

private class Verdict(
    val container: Color,
    val content: Color,
    val mark: Color,
)

private val UNDERSTOOD = Verdict(Color(0xFFDDF0DA), Color(0xFF12381A), Color(0xFF2E7D32))
private val REPLACED = Verdict(Color(0xFFFFEFC4), Color(0xFF4A3500), Color(0xFFB98900))
