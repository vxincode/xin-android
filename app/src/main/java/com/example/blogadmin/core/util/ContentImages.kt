package com.example.blogadmin.core.util

/** 正文里的一张图片：保留原始写法（Markdown 或 HTML），以及用来显示缩略图的地址。 */
data class ContentImage(val raw: String, val url: String) {
    companion object {
        /** 新插入的图片：Markdown 写法，替代文字里的方括号会破坏语法，先去掉。 */
        fun markdown(alt: String, url: String): ContentImage {
            val safeAlt = alt.filter { it != '[' && it != ']' && it != '\n' && it != '\r' }
            return ContentImage("![$safeAlt]($url)", url)
        }
    }
}

/**
 * 富文本模式下的图片占位。
 *
 * richeditor-compose 1.0.0-rc12 不支持图片：解析 `![alt](url)` 之后，它在正文里放一个 U+FFFD
 * 占位字符（界面上就是一个方块问号），导出 Markdown 时还会把图片丢掉或写成乱码。
 * 所以富文本模式里把图片换成「〔图片 N〕」这样的普通文字，导出时再还原成原来的写法。
 * N 是 [tokenize] 返回的图片列表里的下标。
 */
object ContentImages {

    private val TOKEN = Regex("""〔图片 (\d+)〕""")
    private val MARKDOWN_IMAGE = Regex("""!\[([^\]\n]*)\]\(([^)\s]+)(?:\s+"[^"]*")?\)""")
    private val HTML_IMAGE = Regex("""<img\b[^>]*?\bsrc\s*=\s*["']([^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)

    /** 第 index 张图片的占位文字。 */
    fun token(index: Int): String = "〔图片 $index〕"

    /** 把正文里的图片换成占位文字，返回处理后的正文和图片列表（按出现顺序）。 */
    fun tokenize(markdown: String): Pair<String, List<ContentImage>> {
        val images = mutableListOf<ContentImage>()
        val text = rewrite(markdown, ::matchImage) { raw, url ->
            images += ContentImage(raw, url)
            token(images.lastIndex)
        }
        return text to images
    }

    /** 把占位文字还原成图片原来的写法；下标对不上的占位原样保留。 */
    fun restore(markdown: String, images: List<ContentImage>): String =
        rewrite(markdown, ::matchToken) { raw, index ->
            images.getOrNull(index.toIntOrNull() ?: -1)?.raw ?: raw
        }

    /** 正文里的图片（按出现顺序），用来在编辑器下方显示缩略图。 */
    fun extract(markdown: String): List<ContentImage> {
        val images = mutableListOf<ContentImage>()
        rewrite(markdown, ::matchImage) { raw, url ->
            images += ContentImage(raw, url)
            raw
        }
        return images
    }

    private data class Hit(val raw: String, val value: String)

    private fun matchImage(text: String, index: Int): Hit? {
        MARKDOWN_IMAGE.matchAt(text, index)?.let { return Hit(it.value, it.groupValues[2]) }
        HTML_IMAGE.matchAt(text, index)?.let { return Hit(it.value, it.groupValues[1]) }
        return null
    }

    private fun matchToken(text: String, index: Int): Hit? =
        TOKEN.matchAt(text, index)?.let { Hit(it.value, it.groupValues[1]) }

    /**
     * 从头扫一遍正文，在代码围栏和行内代码之外，把 [find] 命中的片段换成 [transform] 的结果。
     * [transform] 收到原始片段和 [find] 抽出的值（图片地址或占位下标）。
     */
    private fun rewrite(text: String, find: (String, Int) -> Hit?, transform: (raw: String, value: String) -> String): String {
        val out = StringBuilder(text.length)
        var index = 0
        var lineStart = true
        var indent = 0
        while (index < text.length) {
            val char = text[index]
            if (char == '\n') {
                out.append(char)
                index++
                lineStart = true
                indent = 0
                continue
            }
            if (lineStart && char == ' ') {
                indent++
                out.append(char)
                index++
                continue
            }
            // 代码围栏：整段原样保留
            if (lineStart && indent <= 3 && (text.startsWith("```", index) || text.startsWith("~~~", index))) {
                val end = fenceEnd(text, index)
                out.append(text, index, end)
                index = end
                lineStart = false
                continue
            }
            // 行内代码：整段原样保留
            if (char == '`') {
                val end = inlineCodeEnd(text, index)
                out.append(text, index, end)
                index = end
                lineStart = false
                continue
            }
            val hit = find(text, index)
            if (hit != null) {
                out.append(transform(hit.raw, hit.value))
                index += hit.raw.length
                lineStart = false
                continue
            }
            out.append(char)
            index++
            lineStart = false
        }
        return out.toString()
    }

    /** 代码围栏的结束位置（不含结尾换行）；没有闭合围栏时到文末。 */
    private fun fenceEnd(text: String, start: Int): Int {
        val fence = text.substring(start, start + 3)
        var line = text.indexOf('\n', start)
        while (line >= 0) {
            var index = line + 1
            var spaces = 0
            while (index < text.length && text[index] == ' ' && spaces < 4) {
                index++
                spaces++
            }
            if (text.startsWith(fence, index)) {
                val lineEnd = text.indexOf('\n', index + 3)
                return if (lineEnd < 0) text.length else lineEnd
            }
            line = text.indexOf('\n', line + 1)
        }
        return text.length
    }

    /** 行内代码的结束位置（不含）；没有闭合的反引号时只跳过开头那一串。 */
    private fun inlineCodeEnd(text: String, start: Int): Int {
        var run = 0
        while (start + run < text.length && text[start + run] == '`') run++
        val closing = text.indexOf("`".repeat(run), start + run)
        return if (closing < 0) start + run else closing + run
    }
}
