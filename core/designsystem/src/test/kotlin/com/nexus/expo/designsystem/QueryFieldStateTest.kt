package com.nexus.expo.designsystem

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.nexus.expo.designsystem.component.QueryFieldState
import org.junit.Assert.assertEquals
import org.junit.Test

class QueryFieldStateTest {
    private val sent = mutableListOf<String>()

    private fun QueryFieldState.type(text: String) = onEdit(TextFieldValue(text, TextRange(text.length))) { sent += it }

    @Test
    fun lateEchoesKeepTheCaretAtTheEnd() {
        val field = QueryFieldState("")
        field.type("r")
        field.type("ro")
        field.type("rob")
        // the ViewModel flow hands the keystrokes back one by one, after the visitor typed on
        field.sync("r")
        field.sync("ro")
        assertEquals("rob", field.value.text)
        assertEquals(TextRange(3), field.value.selection)
        field.type("robo")
        field.sync("rob")
        field.type("robot")
        field.sync("robot")
        assertEquals("robot", field.value.text)
        assertEquals(TextRange(5), field.value.selection)
        assertEquals(listOf("r", "ro", "rob", "robo", "robot"), sent)
    }

    @Test
    fun clearingFromOutsideEmptiesTheField() {
        val field = QueryFieldState("")
        field.type("robot")
        field.sync("")
        assertEquals("", field.value.text)
    }

    @Test
    fun aRestoredQueryIsShownWithTheCaretAtTheEnd() {
        val field = QueryFieldState("")
        field.sync("R14")
        assertEquals("R14", field.value.text)
        assertEquals(TextRange(3), field.value.selection)
    }

    @Test
    fun movingTheCaretDoesNotSendTheQueryAgain() {
        val field = QueryFieldState("robot")
        field.onEdit(TextFieldValue("robot", TextRange(2))) { sent += it }
        assertEquals(emptyList<String>(), sent)
        assertEquals(TextRange(2), field.value.selection)
    }
}
