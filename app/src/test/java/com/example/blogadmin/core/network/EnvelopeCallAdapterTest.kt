package com.example.blogadmin.core.network

import com.example.blogadmin.core.model.LoginRequest
import com.example.blogadmin.core.model.LoginResult
import com.example.blogadmin.core.model.Paged
import com.example.blogadmin.core.model.PostStatus
import com.example.blogadmin.core.model.PostSummary
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import java.util.concurrent.atomic.AtomicInteger

/**
 * 走完整的 Retrofit 链路（转换器 + EnvelopeCallAdapter）验证响应包的处理。
 *
 * 这层测试是必需的：之前只编译通过，但挂起函数根本没有走到解包器，
 * 转换器把整段响应当成业务数据解析，登录时报「Fields [token, expiresIn, user] are required」。
 */
class EnvelopeCallAdapterTest {

    private interface Api {
        @POST("api/v1/auth/login")
        suspend fun login(@Body body: LoginRequest): ApiEnvelope<LoginResult>

        @GET("api/v1/admin/posts")
        suspend fun posts(): ApiEnvelope<Paged<PostSummary>>
    }

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        explicitNulls = false
    }

    private lateinit var server: MockWebServer
    private lateinit var api: Api
    private val unauthorizedCount = AtomicInteger(0)

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        api = Retrofit.Builder()
            .baseUrl(server.url("/"))
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .addCallAdapterFactory(EnvelopeCallAdapterFactory(json) { unauthorizedCount.incrementAndGet() })
            .build()
            .create(Api::class.java)
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `login decodes the envelope and returns the business data`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {"code":0,"message":"ok","data":{"token":"jwt-token","expiresIn":604800,
                 "user":{"id":1,"username":"admin","displayName":"","role":"admin"}}}
                """.trimIndent(),
            ),
        )

        val result = api.login(LoginRequest("admin", "secret")).requireData()

        assertEquals("jwt-token", result.token)
        assertEquals(604800L, result.expiresIn)
        assertEquals("admin", result.user.username)

        val request = server.takeRequest()
        assertEquals("POST", request.method)
        assertEquals("/api/v1/auth/login", request.path)
        assertEquals("""{"username":"admin","password":"secret"}""", request.body.readUtf8())
    }

    @Test
    fun `http error throws with the message from the error body`() {
        server.enqueue(
            MockResponse()
                .setResponseCode(401)
                .setBody("""{"code":401,"message":"用户名或密码错误","data":null}"""),
        )

        val error = assertThrows(ApiException::class.java) {
            runBlocking { api.login(LoginRequest("admin", "wrong")) }
        }

        assertEquals("用户名或密码错误", error.message)
        assertEquals(401, error.status)
        assertEquals(1, unauthorizedCount.get())
    }

    @Test
    fun `code other than zero throws even with http 200`() {
        server.enqueue(MockResponse().setBody("""{"code":400,"message":"参数错误","data":null}"""))

        val error = assertThrows(ApiException::class.java) {
            runBlocking { api.posts() }
        }

        assertEquals("参数错误", error.message)
        assertEquals(0, unauthorizedCount.get())
    }

    @Test
    fun `success without data is treated as a failure`() {
        server.enqueue(MockResponse().setBody("""{"code":0,"message":"ok","data":null}"""))

        val error = assertThrows(ApiException::class.java) {
            runBlocking { api.posts().requireData() }
        }

        assertEquals("服务器没有返回数据", error.message)
    }

    @Test
    fun `list endpoints decode dates and nested objects`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {"code":0,"message":"ok","data":{"items":[{"id":7,"title":"标题","slug":"slug","status":"published",
                 "createdAt":"2026-12-09T11:36:00.000Z","updatedAt":"2026-12-09T11:36:00.000Z",
                 "category":{"id":2,"name":"前端","slug":"frontend"},"tags":[{"id":3,"name":"Next.js","slug":"next-js"}]}],
                 "pagination":{"page":1,"pageSize":20,"total":1,"totalPages":1}}}
                """.trimIndent(),
            ),
        )

        val page = api.posts().requireData()

        assertEquals(1, page.items.size)
        val post = page.items.first()
        assertEquals(PostStatus.Published, post.status)
        assertEquals("前端", post.category?.name)
        assertEquals("Next.js", post.tags.first().name)
        assertEquals("2026-12-09T11:36:00Z", post.createdAt.toString())
    }
}
