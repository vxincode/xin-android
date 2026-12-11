package com.example.blogadmin.core.util

import org.junit.Assert.assertEquals
import org.junit.Test

class UrlsTest {

    @Test
    fun `absolute keeps http urls`() {
        assertEquals(
            "https://cdn.example.com/a.png",
            "https://cdn.example.com/a.png".absolute("https://blog.example.com/"),
        )
    }

    @Test
    fun `absolute prefixes site paths`() {
        assertEquals(
            "https://blog.example.com/api/uploads/a.png",
            "/api/uploads/a.png".absolute("https://blog.example.com/"),
        )
    }

    @Test
    fun `absolute handles a base url without trailing slash`() {
        assertEquals(
            "https://blog.example.com/api/media/a.png",
            "/api/media/a.png".absolute("https://blog.example.com"),
        )
    }
}
