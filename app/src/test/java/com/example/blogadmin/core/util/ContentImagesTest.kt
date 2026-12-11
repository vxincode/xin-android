package com.example.blogadmin.core.util

import com.mohamedrejeb.richeditor.model.RichTextState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentImagesTest {

    @Test
    fun tokenizeThenRestoreKeepsTheOriginal() {
        val markdown = "前\n\n![IMG_1.jpg](/api/media/a.jpg)\n\n后"
        val (text, images) = ContentImages.tokenize(markdown)
        assertEquals("前\n\n〔图片 0〕\n\n后", text)
        assertEquals(listOf(ContentImage("![IMG_1.jpg](/api/media/a.jpg)", "/api/media/a.jpg")), images)
        assertEquals(markdown, ContentImages.restore(text, images))
    }

    @Test
    fun imagesAreNumberedInOrder() {
        val markdown = "![a](1.jpg) 中间 ![b](2.jpg)\n\n![c](3.jpg)"
        val (text, images) = ContentImages.tokenize(markdown)
        assertEquals("〔图片 0〕 中间 〔图片 1〕\n\n〔图片 2〕", text)
        assertEquals(listOf("1.jpg", "2.jpg", "3.jpg"), images.map { it.url })
        assertEquals(markdown, ContentImages.restore(text, images))
    }

    @Test
    fun fencedCodeIsLeftAlone() {
        val markdown = "```\n![a](b)\n```\n\n![c](d)"
        val (text, images) = ContentImages.tokenize(markdown)
        assertEquals("```\n![a](b)\n```\n\n〔图片 0〕", text)
        assertEquals(listOf("d"), images.map { it.url })
        assertEquals(markdown, ContentImages.restore(text, images))
    }

    @Test
    fun inlineCodeIsLeftAlone() {
        val markdown = "行内 `![a](b)` 之后 ![c](d)"
        val (text, images) = ContentImages.tokenize(markdown)
        assertEquals("行内 `![a](b)` 之后 〔图片 0〕", text)
        assertEquals(listOf("d"), images.map { it.url })
        assertEquals(markdown, ContentImages.restore(text, images))
    }

    @Test
    fun htmlImageKeepsItsOriginalTag() {
        val markdown = """<p><img src="/api/media/x.jpg" alt="a" width="600"></p>"""
        val (text, images) = ContentImages.tokenize(markdown)
        assertEquals("<p>〔图片 0〕</p>", text)
        assertEquals("/api/media/x.jpg", images.single().url)
        assertEquals(markdown, ContentImages.restore(text, images))
    }

    @Test
    fun imageTitleIsPreserved() {
        val markdown = """![a](/x.jpg "标题")"""
        val (text, images) = ContentImages.tokenize(markdown)
        assertEquals("〔图片 0〕", text)
        assertEquals("/x.jpg", images.single().url)
        assertEquals(markdown, ContentImages.restore(text, images))
    }

    @Test
    fun unknownTokenStaysAsText() {
        assertEquals("〔图片 3〕", ContentImages.restore("〔图片 3〕", emptyList()))
        assertEquals("〔图片 x〕", ContentImages.restore("〔图片 x〕", listOf(ContentImage("![a](b)", "b"))))
    }

    @Test
    fun extractListsImagesOutsideCode() {
        val markdown = "![a](1.jpg)\n\n```\n![b](2.jpg)\n```\n\n![c](3.jpg)"
        assertEquals(listOf("1.jpg", "3.jpg"), ContentImages.extract(markdown).map { it.url })
    }

    @Test
    fun markdownFactoryDropsBracketsFromAlt() {
        assertEquals("![ab](u)", ContentImage.markdown("a]b[", "u").raw)
        assertEquals("u", ContentImage.markdown("a]b[", "u").url)
    }

    /**
     * richeditor-compose 1.0.0-rc12 会把图片丢掉：这是占位方案存在的原因。
     * 升级编辑器库后如果这里失败，说明库已经支持图片，可以去掉占位方案。
     */
    @Test
    fun libraryDropsImageMarkdown() {
        val out = RichTextState().apply { setMarkdown("![a](b)") }.toMarkdown()
        assertTrue("期望库丢掉图片，实际输出：$out", out.isBlank())
    }

    /** 占位文字经过富文本编辑器往返后必须原样回来，图片才不会被改坏。 */
    @Test
    fun tokenSurvivesRichEditorRoundTrip() {
        val tokenized = listOf(
            "〔图片 0〕",
            "前\n\n〔图片 0〕\n\n后",
            "**粗** 〔图片 0〕 *斜*",
            "- 甲\n- 〔图片 0〕",
            "## 标题\n\n〔图片 0〕",
            "〔图片 0〕 〔图片 1〕",
        )
        tokenized.forEach { text ->
            val out = RichTextState().apply { setMarkdown(text) }.toMarkdown()
            assertFalse("输出里不应有替换字符：$out", out.contains('\uFFFD'))
            assertEquals(text, out)
        }
    }

    /** 完整链路：正文 → 占位 → 富文本编辑器 → 导出 → 还原，图片必须回到原样。 */
    @Test
    fun imagesSurviveRichEditorRoundTrip() {
        val samples = listOf(
            "![a](/api/media/a.jpg)",
            "前\n\n![a](/api/media/a.jpg)\n\n后",
            "**粗** ![a](/api/media/a.jpg) *斜*",
            "- 甲\n- ![a](/api/media/a.jpg)",
            "## 标题\n\n![a](/api/media/a.jpg)",
            "![a](/api/media/a.jpg) ![b](/api/media/b.jpg)",
        )
        samples.forEach { markdown ->
            val (text, images) = ContentImages.tokenize(markdown)
            val out = RichTextState().apply { setMarkdown(text) }.toMarkdown()
            assertFalse("输出里不应有替换字符：$out", out.contains('\uFFFD'))
            assertEquals(markdown, ContentImages.restore(out, images))
        }
    }

    /** 上传后走的路径：把占位文字插到光标处，再导出。 */
    @Test
    fun insertedTokenIsExported() {
        val state = RichTextState().apply { insertMarkdownAfterSelection("\n〔图片 0〕\n") }
        val out = state.toMarkdown()
        assertTrue("输出里应包含占位文字：$out", out.contains("〔图片 0〕"))
        assertFalse("输出里不应有替换字符：$out", out.contains('\uFFFD'))
    }
}
