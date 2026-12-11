package com.example.blogadmin.core.util

/** 一次编辑的结果：新的全文，以及编辑后应该选中的范围。 */
data class Edit(val text: String, val start: Int, val end: Int)

/** 用 before / after 包住选区；没有选区时放占位文字。 */
fun wrap(value: String, start: Int, end: Int, before: String, after: String, placeholder: String): Edit {
    val inner = value.substring(start, end).ifEmpty { placeholder }
    val text = value.replaceRange(start, end, before + inner + after)
    val from = start + before.length
    return Edit(text, from, from + inner.length)
}

/** 给光标所在行加前缀；这一行已经有同样的前缀就去掉（标题、引用、列表）。 */
fun prefixLine(value: String, start: Int, end: Int, prefix: String): Edit {
    val lineStart = value.lastIndexOf('\n', start - 1).let { if (it < 0) 0 else it + 1 }
    val lineEnd = value.indexOf('\n', end).let { if (it < 0) value.length else it }
    val hasPrefix = value.substring(lineStart, lineEnd).startsWith(prefix)
    val text = if (hasPrefix) {
        value.replaceRange(lineStart, lineStart + prefix.length, "")
    } else {
        value.replaceRange(lineStart, lineStart, prefix)
    }
    // 选区跟着文字一起移动，始终停在原来的字符上
    val delta = if (hasPrefix) -prefix.length else prefix.length
    return Edit(text, (start + delta).coerceAtLeast(lineStart), (end + delta).coerceAtLeast(lineStart))
}

/** 在选区处插入一段文字，光标落在插入内容之后。 */
fun insertAt(value: String, start: Int, end: Int, snippet: String): Edit {
    val text = value.replaceRange(start, end, snippet)
    val caret = start + snippet.length
    return Edit(text, caret, caret)
}

/** 把选中的内容（没有选区时用占位文字）放进代码块围栏里。 */
fun codeBlock(value: String, start: Int, end: Int): Edit {
    val inner = value.substring(start, end).ifEmpty { "代码" }
    val text = value.replaceRange(start, end, "```\n$inner\n```")
    val from = start + 4
    return Edit(text, from, from + inner.length)
}
