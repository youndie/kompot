package io.github.youndie.kompot.playground

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

// One node of the body, as the tree shows it.
internal data class BodyNode(
    val type: String,
    val id: String?,
    val words: String?,
    val depth: Int,
)

// THE WALK IS STRUCTURAL: a node is any object carrying a "type", and its children are whatever
// objects hang below it, directly or through arrays.
//
// Not schema-driven, and that is a decision rather than a shortcut. kompot-spec — where childSlots
// lives — is JVM-only by design, and it does not travel to a browser; but the deeper reason is the one
// the toolkit already gives for its own walk: a schema says what a child SLOT is, it does not say what
// EXISTS. A node of a type nobody described, a property a deployment added last week, a body somebody
// pasted in — a schema-driven walk goes quietly blind on each, and "quietly" is the problem on a page
// whose whole subject is the unfamiliar.
internal fun bodyNodes(body: String): List<BodyNode> {
    val root = runCatching { Json.parseToJsonElement(body) }.getOrNull() ?: return emptyList()
    val nodes = mutableListOf<BodyNode>()
    collect(root, depth = 0, into = nodes)
    return nodes
}

private fun collect(
    element: JsonElement,
    depth: Int,
    into: MutableList<BodyNode>,
) {
    when (element) {
        is JsonObject -> {
            val type = (element["type"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            val next = if (type == null) depth else depth + 1
            if (type != null) {
                into +=
                    BodyNode(
                        type = type,
                        id = (element["id"] as? JsonPrimitive)?.takeIf { it.isString }?.content,
                        // The words the node carries, whatever property they live in: a label is what
                        // tells two buttons apart, and asking "is this a text node" would have missed
                        // the button that carries one (the same lesson the studio's tree learned).
                        words =
                            WORD_KEYS.firstNotNullOfOrNull { key ->
                                (element[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
                            },
                        depth = depth,
                    )
            }
            element.values.forEach { collect(it, next, into) }
        }

        is JsonArray -> {
            element.forEach { collect(it, depth, into) }
        }

        else -> {}
    }
}

@Composable
internal fun BodyTree(
    body: String,
    unknownTypes: Set<String>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val nodes = remember(body) { bodyNodes(body) }
    val colors = MaterialTheme.colorScheme

    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(1.dp)) {
        nodes.forEach { node ->
            val unfamiliar = node.type in unknownTypes
            val selected = node.id != null && node.id == selectedId

            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.small)
                    .background(if (selected) colors.secondaryContainer else colors.surface)
                    // A second click on the selected node clears the selection: the outline in the
                    // render is a tool, and a tool you cannot put down is a mode.
                    .clickable { onSelect(node.id.takeIf { !selected }) }
                    .padding(start = 8.dp + (node.depth * 16).dp, top = 3.dp, bottom = 3.dp, end = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text =
                        label(
                            node,
                            unfamiliar,
                            colors.primary,
                            colors.error,
                            colors.outline,
                            colors.onSurfaceVariant,
                        ),
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                // The mark says the CLIENT did not understand this type — taken from what the sink
                // reported rather than guessed from the profile, so the tree and the log cannot
                // disagree. In words, because a colour alone is a mark half the readers cannot see.
                if (unfamiliar) {
                    Text(
                        "not understood",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.onErrorContainer,
                        modifier =
                            Modifier
                                .background(colors.errorContainer, MaterialTheme.shapes.extraSmall)
                                .padding(horizontal = 6.dp, vertical = 1.dp),
                    )
                }
            }
        }
    }
}

// The node, in the reader's vocabulary: the wire type, the id that addresses it, and the first words
// it carries — each in its own colour, so that a column of them reads as three columns.
private fun label(
    node: BodyNode,
    unfamiliar: Boolean,
    type: Color,
    unknown: Color,
    id: Color,
    words: Color,
): AnnotatedString =
    buildAnnotatedString {
        withStyle(SpanStyle(color = if (unfamiliar) unknown else type, fontWeight = FontWeight.SemiBold)) {
            append(node.type)
        }
        node.id?.let { withStyle(SpanStyle(color = id)) { append("  #$it") } }
        node.words?.let {
            withStyle(SpanStyle(color = words)) {
                append(
                    "  \"" + it.take(40) + (
                        if (it.length >
                            40
                        ) {
                            "…"
                        } else {
                            ""
                        }
                    ) + "\"",
                )
            }
        }
    }

private val WORD_KEYS = listOf("text", "title", "label")
