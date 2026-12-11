package com.example.blogadmin.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class MarkdownToolsTest {

    @Test
    fun `wrap wraps the selection`() {
        val edit = wrap("hello world", 0, 5, "**", "**", "粗体")
        assertEquals("**hello** world", edit.text)
        assertEquals(2, edit.start)
        assertEquals(7, edit.end)
    }

    @Test
    fun `wrap without selection inserts the placeholder`() {
        val edit = wrap("abc", 3, 3, "**", "**", "粗体")
        assertEquals("abc**粗体**", edit.text)
        assertEquals(5, edit.start)
        assertEquals(7, edit.end)
    }

    @Test
    fun `prefixLine adds the prefix and moves the selection with the text`() {
        val edit = prefixLine("hello", 2, 2, "## ")
        assertEquals("## hello", edit.text)
        assertEquals(5, edit.start)
        assertEquals(5, edit.end)
    }

    @Test
    fun `prefixLine removes an existing prefix`() {
        val edit = prefixLine("## hello", 5, 5, "## ")
        assertEquals("hello", edit.text)
        assertEquals(2, edit.start)
        assertEquals(2, edit.end)
    }

    @Test
    fun `prefixLine only touches the line under the cursor`() {
        val edit = prefixLine("a\nb", 2, 2, "- ")
        assertEquals("a\n- b", edit.text)
        assertEquals(4, edit.start)
    }

    @Test
    fun `prefixLine at the very start of the text`() {
        val edit = prefixLine("hello", 0, 0, "> ")
        assertEquals("> hello", edit.text)
        assertEquals(2, edit.start)
    }

    @Test
    fun `prefixLine keeps a different prefix`() {
        val edit = prefixLine("- hello", 2, 2, "## ")
        assertEquals("## - hello", edit.text)
        assertEquals(5, edit.start)
    }

    @Test
    fun `insertAt puts the caret after the snippet`() {
        val edit = insertAt("ab", 1, 1, "![图](/x.png)")
        assertEquals("a![图](/x.png)b", edit.text)
        assertEquals(13, edit.start)
        assertEquals(13, edit.end)
    }

    @Test
    fun `codeBlock wraps the selection in fences`() {
        val edit = codeBlock("x", 0, 0)
        assertEquals("```\n代码\n```x", edit.text)
        assertEquals(4, edit.start)
        assertEquals(6, edit.end)
    }
}
