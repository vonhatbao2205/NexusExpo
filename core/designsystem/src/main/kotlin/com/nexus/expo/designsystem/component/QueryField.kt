package com.nexus.expo.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue

/**
 * Text and caret of a search box whose query lives in a ViewModel flow.
 *
 * The flow hands each keystroke back a frame or more later. Passing that late value straight to the text field
 * makes it replace the text and move the caret to the start, so the next letters land in front of the first one
 * ("robot" became "obotr"). The field therefore keeps its own value and takes the query from outside only when
 * the caller changed it itself: cleared by a button elsewhere, or restored after the screen was recreated.
 */
@Stable
class QueryFieldState internal constructor(initial: String) {
    var value by mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
        private set

    /** Last text sent to the caller that has not come back yet, or null when both agree. */
    private var sent: String? = null

    fun onEdit(edit: TextFieldValue, onQuery: (String) -> Unit) {
        val textChanged = edit.text != value.text
        value = edit
        if (textChanged) {
            sent = edit.text
            onQuery(edit.text)
        }
    }

    internal fun sync(query: String) {
        when {
            query == value.text -> sent = null
            // nothing in flight, or the caller cleared the query: the change came from outside
            sent == null || query.isEmpty() -> {
                value = TextFieldValue(query, TextRange(query.length))
                sent = null
            }
            // otherwise a late copy of an earlier keystroke: keep what the visitor is typing
        }
    }
}

@Composable
fun rememberQueryFieldState(query: String): QueryFieldState {
    val state = remember { QueryFieldState(query) }
    LaunchedEffect(query) { state.sync(query) }
    return state
}
