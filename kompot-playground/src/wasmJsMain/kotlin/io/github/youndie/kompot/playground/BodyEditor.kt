package io.github.youndie.kompot.playground

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// THE BODY, in two views of one thing: its shape and its text.
//
// They used to stand one above the other, each with half the height, and neither was readable — the
// tree cut off below the fourth node, the editor showed a dozen lines of a body of a hundred. One at a
// time, at full height, with the switch between them in the pane's heading. The tree comes first: it is
// read far more often than the text is typed, and it is what the outline on the screen answers to.
internal enum class BodyView(
    val title: String,
    val hint: String,
) {
    TREE("Tree", "What the endpoint answers. Click a node to outline it on the screen."),
    JSON("JSON", "The bytes on the wire. Edit them and the screen redraws as you type."),
}

@Composable
internal fun BodyPanel(
    drawn: String,
    text: String,
    failure: String?,
    edited: Boolean,
    unknownTypes: Set<String>,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onChange: (String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var view by remember { mutableStateOf(BodyView.TREE) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // The hint under the heading rather than inside it: beside a switch in a narrow pane it wrapped
        // into a column of single words.
        StepTitle(
            step = 2,
            title = "Server body",
            trailing = {
                SingleChoiceSegmentedButtonRow(Modifier.width(168.dp)) {
                    BodyView.entries.forEachIndexed { index, candidate ->
                        SegmentedButton(
                            selected = candidate == view,
                            onClick = { view = candidate },
                            shape = SegmentedButtonDefaults.itemShape(index, BodyView.entries.size),
                            icon = {},
                            label = {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(candidate.title)
                                    // The text does not parse: said on the switch too, because the reader
                                    // looking at the tree would otherwise not know why it stopped following.
                                    if (candidate == BodyView.JSON &&
                                        failure != null
                                    ) {
                                        Dot(MaterialTheme.colorScheme.error)
                                    }
                                }
                            },
                        )
                    }
                }
            },
        )
        Text(view.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

        when (view) {
            // The tree walks the body that was DRAWN rather than the text being typed: a tree rebuilt from
            // half-written JSON would flicker through shapes nobody sent.
            BodyView.TREE -> {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().weight(1f),
                ) {
                    BodyTree(
                        body = drawn,
                        unknownTypes = unknownTypes,
                        selectedId = selectedId,
                        onSelect = onSelect,
                        modifier = Modifier.fillMaxSize().padding(6.dp),
                    )
                }
            }

            BodyView.JSON -> {
                BodyEditor(
                    text = text,
                    failure = failure,
                    edited = edited,
                    onChange = onChange,
                    onReset = onReset,
                    modifier = Modifier.fillMaxWidth().weight(1f),
                )
            }
        }
    }
}

// TEXT, and not a tree of widgets or a DSL — the same decision the studio took (research §5.3). An
// object and the bytes on the wire can disagree, and the page's whole subject is what a client
// receives, so the thing being edited has to be what travels.
@Composable
private fun BodyEditor(
    text: String,
    failure: String?,
    edited: Boolean,
    onChange: (String) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = text,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth().weight(1f),
            textStyle = TextStyle(fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp),
            isError = failure != null,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            // The message stands next to the editor rather than over the screen, and the screen keeps
            // showing the last body that parsed: "what you typed is not JSON yet" and "the toolkit cannot
            // draw this" are different sentences, and only one of them is true here.
            if (failure != null) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    contentColor = MaterialTheme.colorScheme.onErrorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        failure,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            } else {
                Text(
                    "The screen shows the last text that parsed.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
            }
            // A way back that does not cost the reader the client they chose: the example's body, with
            // whatever the server's half of the current state adds to it.
            TextButton(onClick = onReset, enabled = edited) { Text("Reset") }
        }
    }
}
