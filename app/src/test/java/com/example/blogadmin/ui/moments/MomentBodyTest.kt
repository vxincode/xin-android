package com.example.blogadmin.ui.moments

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.time.Instant

class MomentBodyTest {

    private fun body(createdAt: Instant?) = buildMomentBody(
        content = "今天天气不错",
        images = listOf("/api/media/a.jpg"),
        location = "北京",
        mood = "开心",
        pinned = false,
        createdAt = createdAt,
    )

    /** 没选发布时间时字段必须整个不传：后端只接受字符串或缺省，传 null 会被校验拦下。 */
    @Test
    fun createdAtIsOmittedWhenNull() {
        val json = body(null)
        assertFalse(json.containsKey("createdAt"))
        assertEquals(
            """{"content":"今天天气不错","images":["/api/media/a.jpg"],"location":"北京","mood":"开心","pinned":false}""",
            json.toString(),
        )
    }

    @Test
    fun createdAtIsAnIsoStringWhenSet() {
        val json = body(Instant.parse("2026-12-09T15:00:00Z"))
        assertEquals("\"2026-12-09T15:00:00Z\"", json["createdAt"].toString())
    }
}
