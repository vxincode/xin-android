# XIN 安卓客户端设计

> 目标：在手机上完成文章的管理与写作、说说的发布与管理。
>
> 结论：后端已经具备安卓端需要的全部接口（Bearer Token、统一响应包、服务端渲染的正文 HTML、Markdown 预览、图片上传），**客户端不改后端就能落地**。只有三件事需要后端配合，而且都不是必须的：即时吊销自己的登录、定时发布、多端同时编辑时防覆盖（见 [§11](#11-可选的后端增强)）。
>
> 实现位于仓库的 `android/` 目录；与本文档不一致的地方见 [`android/README.md`](../android/README.md) 的「与设计文档的差异」。
>
> 实现时按要求改成了专用客户端：站点地址内置为 `https://xin.lt`，登录页只填用户名和密码，不再填写站点地址（§5.3、§7.2 描述的是可以填写地址的通用版本）。
>
> 后续又按要求做了一轮重做：界面对齐博客的 zinc 配色、Geist 字体与 Lucide 图标，编辑器换成富文本编辑器，新增运维与探针页面，登录状态改为长期保留（服务端支持 `rememberMe`，新增公开探针 `/api/v1/health`）。

## 目录

- [1. 目标与范围](#1-目标与范围)
- [2. 后端现状](#2-后端现状)
- [3. 技术选型](#3-技术选型)
- [4. 架构与工程结构](#4-架构与工程结构)
- [5. 网络层](#5-网络层)
- [6. 数据模型](#6-数据模型)
- [7. 页面与交互](#7-页面与交互)
- [8. 本地草稿与容错](#8-本地草稿与容错)
- [9. 图片处理](#9-图片处理)
- [10. 安全](#10-安全)
- [11. 可选的后端增强](#11-可选的后端增强)
- [12. 实施计划与验收](#12-实施计划与验收)
- [13. 需要你确认的问题](#13-需要你确认的问题)

---

## 1. 目标与范围

### 1.1 要解决的问题

- **文章**：在手机上查看列表、搜索筛选、发布 / 撤回、置顶、删除；用 Markdown 写新文章或改旧文章，边写边预览，插入图片。
- **说说**：随手发一条（文字 + 最多 9 张图 + 位置 + 心情 + 置顶），并管理已发的说说。
- **移动端特有要求**：写一半切走或断网不能丢内容（本地草稿）；相册和相机拍的照片能直接上传；登录 7 天有效，到期后平滑地回到登录页。

### 1.2 一期范围

| 模块 | 内容 |
| --- | --- |
| 登录 | 站点地址 + 用户名 + 密码；token 本地保存；过期或失效后回到登录页 |
| 概览 | 文章 / 说说 / 留言 / 友链计数、总浏览、最近更新的 5 篇文章、快捷入口 |
| 文章管理 | 列表（搜索、状态、分类、排序、分页加载）、发布 / 撤回、置顶、删除、重新生成 AI 摘要、打开线上页面 |
| 文章编辑器 | Markdown 输入 + 工具栏、服务端预览、插图（上传 / 媒体库）、标题 / slug / 分类 / 标签 / 摘要 / 封面 / 发布时间 / 置顶、本地草稿 |
| 说说 | 列表、发布、编辑、置顶、删除、本地草稿 |
| 图片 | 相册 / 拍照上传（压缩、格式转换）、媒体库选图 |
| 我的 | 当前账号、站点地址、退出登录、清理本地草稿 |

### 1.3 不在一期

留言审核与回复、友链审核、分类增删改、媒体删除、站点设置、运维（备份 / 缓存 / 日志 / 任务）、AI 与存储与邮件设置。

这些接口都已存在（`/api/v1/admin/messages`、`/links`、`/categories`、`/settings`、`/ops/*`、`/ai/*`、`/storage`、`/mail`），架构上预留导航位，二期按需接入即可。

### 1.4 明确不做

- **不在客户端本地渲染 Markdown。** 服务端在保存时已经把正文渲染成 HTML（`contentHtml`），Web 与安卓共用同一份结果；本地再渲染一份只会带来不一致。
- **不做定时发布。** 公开列表和详情只按 `status = published` 过滤，不比较发布时间，填未来的时间只会让文章排在最前面，并不会延迟公开（见 [§2.3](#23-客户端必须知道的服务端行为) 第 5 条）。
- **不做离线阅读缓存。** 只保证草稿不丢。

---

## 2. 后端现状

### 2.1 接口清单

| 用途 | 方法与路径 | 备注 |
| --- | --- | --- |
| 登录 | `POST /api/v1/auth/login` | 请求 `{ username, password }`；返回 `{ token, expiresIn, user }`，`expiresIn` 为 7 天（604800 秒） |
| 当前用户 | `GET /api/v1/auth/me` | `{ user }`；启动时用来确认 token 是否还有效 |
| 退出登录 | `POST /api/v1/auth/logout` | 只读取 Cookie 会话，用 Bearer 调用不会吊销 token（§2.3 第 9 条） |
| 概览 | `GET /api/v1/admin/stats` | 文章 / 说说 / 留言 / 友链计数、总浏览、最近 5 篇文章与 5 条留言 |
| 文章列表 | `GET /api/v1/admin/posts` | `status=all\|published\|draft`、`category=<slug>`、`q`、`sort=latest\|oldest\|popular`、`page`、`pageSize`（默认 20，上限 100） |
| 文章详情 | `GET /api/v1/admin/posts/{id}` | 比列表多 `content`、`contentHtml`、`toc` |
| 新建文章 | `POST /api/v1/admin/posts` | 成功返回 201 与完整文章 |
| 修改文章 | `PATCH /api/v1/admin/posts/{id}` | 局部更新；空对象返回 400「没有需要更新的内容」 |
| 删除文章 | `DELETE /api/v1/admin/posts/{id}` | 不可恢复；会连带删除该文章的评论与标签关联 |
| AI 摘要 | `POST /api/v1/admin/posts/{id}/summary` | 强制重新生成，同步返回，可能耗时数秒 |
| Markdown 预览 | `POST /api/v1/admin/preview` | `{ content }`，上限 20 万字符；返回 `html`、`toc`、`wordCount`、`readingTime`、`excerpt` |
| 说说列表 | `GET /api/v1/admin/moments` | `page`、`pageSize`（默认 20，上限 100）；置顶在前 |
| 发说说 | `POST /api/v1/admin/moments` | 成功返回 201 |
| 改说说 | `PATCH /api/v1/admin/moments/{id}` | 局部更新 |
| 删说说 | `DELETE /api/v1/admin/moments/{id}` | 不可恢复 |
| 分类列表 | `GET /api/v1/admin/categories` | 含每个分类的文章数 `postCount` |
| 上传图片 | `POST /api/v1/admin/upload` | `multipart/form-data`，字段名 `file`；返回 `{ id, url, key, name, size, width, height }` |
| 媒体库 | `GET /api/v1/admin/media` | `q`、`storage=all\|local\|s3`、`page`、`pageSize`（默认 24，上限 100） |
| 站点资料 | `GET /api/v1/site` | 公开接口，登录页用它显示站点名 |
| 公开内容 | `GET /api/v1/posts`、`GET /api/v1/moments` | 公开接口，用于「查看线上效果」 |

### 2.2 统一约定

- **响应包**：`{ code, message, data }`。`code === 0` 表示成功；失败时 `code` 等于 HTTP 状态码，`message` 是可以直接展示的中文提示，`data` 为 `null`。
- **分页数据**：`{ items, pagination: { page, pageSize, total, totalPages } }`。
- **鉴权**：`Authorization: Bearer <token>`。服务端的 `requireAdmin` 同时支持 Bearer 和 Cookie。
- **时间**：ISO-8601 的 UTC 字符串，例如 `2026-12-09T11:36:00.000Z`。
- **校验错误**：400，`message` 形如 `title: 请填写标题`（字段路径 + 提示）。

### 2.3 客户端必须知道的服务端行为

1. **slug 不用客户端生成。** 留空时服务端用标题生成（保留中文，最长 80 字符），重名自动追加 `-2`、`-3`。修改时传空串不会改动 slug，只有传入非空且不同的值才会变。
2. **摘要可以留空。** 留空时服务端取正文纯文本前 160 字；正文改动后，如果原摘要与正文纯文本开头一致（即一直是自动生成的），摘要会跟着更新。
3. **字数、阅读时长、目录由服务端算。** 阅读时长 = max(1, 四舍五入(字数 ÷ 300))。需要实时数字时调预览接口，不要在本地另算一套。
4. **发布时不必传发布时间。** `status = published` 且没传 `publishedAt` 时服务端取当前时间；草稿为 `null`。从草稿改成已发布时同样自动补时间。
5. **没有定时发布。** 公开列表和详情只按 `status = published` 过滤，不比较 `publishedAt`，所以填未来的时间只会让文章排在最前面，并不会延迟公开。客户端不要做「定时发布」按钮。
6. **标签是整体替换。** PATCH 带 `tags` 数组时，服务端先清空再写入，最多 10 个、每个最多 40 字。编辑时必须回传全部标签，否则会被清空。
7. **置顶不影响后台列表顺序。** 文章后台列表不会把置顶的排在前面（只有公开列表会）；说说列表则始终置顶优先。
8. **AI 摘要是异步的。** 发布后服务端在后台生成，前提是设置里开启了自动摘要；客户端保存完就返回，稍后刷新才能看到。手动重新生成是同步的，AI 关闭时会返回「AI 摘要已关闭，请先在「设置 → AI 摘要」里开启」。
9. **token 7 天有效，没有刷新令牌。** 登录接口按 IP 限流：5 分钟内最多 10 次，超限返回 429，提示里带剩余秒数。Redis 正常时，删掉服务端的会话记录能让 token 立刻失效；但退出接口只认 Cookie，安卓端自己清掉本地 token 之后，旧 token 在过期前仍然有效（§11.1）。
10. **清空发布时间要显式传 `null`。** 文章 PATCH 里 `publishedAt: null` 会把时间清空；说说的 `createdAt` 传 `null` 或空串则不会改动，只有传有效时间才会改。
11. **错误提示可以直接展示。** 失败时 `message` 是中文；参数校验失败时形如 `字段: 提示`。

### 2.4 字段限制

客户端做预校验时用这一张表，数值与服务端一致，避免把明显不合法的请求发出去。

| 对象 | 字段 | 限制 |
| --- | --- | --- |
| 文章 | `title` | 必填，1–200 字 |
| | `slug` | ≤ 120 字 |
| | `excerpt` | ≤ 500 字 |
| | `content` | 无上限（预览接口 ≤ 20 万字符） |
| | `cover` | ≤ 300 字，`http(s)://` 开头或以 `/` 开头的站内路径 |
| | `categoryId` | 正整数或 `null`（也接受数字字符串） |
| | `tags` | ≤ 10 个，每个 1–40 字 |
| | `status` | `draft` / `published` |
| | `publishedAt` | 日期字符串或 `null`，格式错误返回「日期格式不正确」 |
| 说说 | `content` | 必填，去掉首尾空格后 1–2000 字 |
| | `images` | ≤ 9 张，每张地址限制同 `cover` |
| | `location` | ≤ 60 字 |
| | `mood` | ≤ 20 字 |
| | `createdAt` | 日期字符串 |
| 图片上传 | `file` | PNG / JPG / WebP / GIF / AVIF，≤ 5 MB，按文件头核对真实格式 |

---

## 3. 技术选型

| 层次 | 选择 | 理由 | 备选 |
| --- | --- | --- | --- |
| 语言与界面 | Kotlin + Jetpack Compose + Material 3 | 表单、编辑器这类界面迭代快；站点资料里也已把客户端标为 Kotlin / Android | XML + ViewBinding |
| 网络 | OkHttp + Retrofit + kotlinx.serialization | 可空类型表达准确；拦截器统一鉴权，CallAdapter 统一解包 | Ktor |
| 分页 | Paging 3（`PagingSource`） | 服务端已有 `page / pageSize / totalPages` | 手写分页 |
| 图片 | Coil（`coil-compose`） | 与 Compose 集成好；相对路径自己拼接 | Glide |
| 本地存储 | DataStore（会话、偏好）+ Room（草稿） | 草稿需要查询与排序 | SharedPreferences |
| 依赖注入 | Hilt | | 手动装配 |
| 导航 | Navigation Compose | | |
| Markdown 输入 | 原生文本框 + 自绘工具栏 | 工具栏逻辑与 Web 端一致，可直接移植 | 第三方编辑器（重、难定制） |
| 正文预览 | WebView + 移植的站点排版样式 | 与线上渲染结果一致（代码高亮、表格、任务列表） | Markwon 本地渲染（与服务端结果不一致） |

`minSdk 26`，`compileSdk / targetSdk` 取当前最新稳定版。工程用 Gradle Kotlin DSL + 版本目录（`libs.versions.toml`）。

---

## 4. 架构与工程结构

```mermaid
flowchart LR
  subgraph App["安卓客户端"]
    UI["Compose 界面"] --> VM["ViewModel"]
    VM --> Repo["Repository"]
    Repo --> Api["Retrofit 接口"]
    Repo --> Dao["Room 草稿"]
    Repo --> Ds["DataStore 会话与偏好"]
  end
  Api -->|"Bearer Token + JSON"| Server["Next.js /api/v1"]
  Server --> DB[("PostgreSQL")]
```

```
android/
├── app/                     入口、导航图、DI 装配
├── core/
│   ├── network/             OkHttp / Retrofit、响应包解包、鉴权、站点地址、上传
│   ├── model/               接口数据类与界面模型
│   ├── database/            Room：草稿
│   ├── datastore/           会话、站点地址、偏好
│   └── ui/                  主题、通用组件（空态、错误态、确认弹窗、图片）
└── feature/
    ├── auth/                登录
    ├── dashboard/           概览
    ├── posts/               文章列表、编辑器
    ├── moments/             说说列表、编辑器
    ├── media/               媒体选择器
    └── settings/            我的
```

- **依赖方向**：界面 → ViewModel → Repository →（接口 / Room / DataStore）。Repository 是唯一知道「数据来自网络还是本地」的地方。
- **状态**：每个页面一个不可变的 `UiState`，ViewModel 用 `StateFlow` 暴露，界面用 `collectAsStateWithLifecycle` 收集。
- **一次性事件**（提示、跳转）用 `Channel` 或 `SharedFlow`，不放进 `UiState`。
- **列表**用 `PagingData`；筛选条件变化时用 `flatMapLatest` 重建数据流。

---

## 5. 网络层

### 5.1 响应包解包

```kotlin
@Serializable
data class ApiEnvelope<T>(val code: Int, val message: String, val data: T? = null)

class ApiException(message: String, val status: Int) : Exception(message)
```

用 Retrofit 的 `CallAdapter` 把 `Call<ApiEnvelope<T>>` 适配成 `Call<T>`：HTTP 成功且 `code == 0` 时把 `data` 交给调用方，否则抛 `ApiException(message, status)`。这样接口方法直接写成 `suspend fun list(...): Paged<PostSummary>`，业务代码里不再出现 `code` 判断。

```kotlin
class EnvelopeCallAdapterFactory : CallAdapter.Factory() {
    override fun get(returnType: Type, annotations: Array<Annotation>, retrofit: Retrofit): CallAdapter<*, *>? {
        if (getRawType(returnType) != Call::class.java) return null
        val envelopeType = getParameterUpperBound(0, returnType as ParameterizedType)
        if (getRawType(envelopeType) != ApiEnvelope::class.java) return null
        return EnvelopeCallAdapter<Any>(getParameterUpperBound(0, envelopeType as ParameterizedType))
    }
}

private class EnvelopeCallAdapter<T>(private val dataType: Type) : CallAdapter<ApiEnvelope<T>, Call<T>> {
    override fun responseType(): Type = dataType
    override fun adapt(call: Call<ApiEnvelope<T>>): Call<T> = EnvelopeCall(call)
}

private class EnvelopeCall<T>(private val delegate: Call<ApiEnvelope<T>>) : Call<T> {
    override fun enqueue(callback: Callback<T>) {
        delegate.enqueue(object : Callback<ApiEnvelope<T>> {
            override fun onResponse(call: Call<ApiEnvelope<T>>, response: Response<ApiEnvelope<T>>) {
                val body = response.body()
                val data = body?.data
                if (response.isSuccessful && body?.code == 0 && data != null) {
                    callback.onResponse(this@EnvelopeCall, Response.success(data))
                } else {
                    val message = body?.message ?: "请求失败（${response.code()}）"
                    callback.onFailure(this@EnvelopeCall, ApiException(message, response.code()))
                }
            }

            override fun onFailure(call: Call<ApiEnvelope<T>>, t: Throwable) {
                callback.onFailure(this@EnvelopeCall, t)
            }
        })
    }

    override fun execute(): Response<T> = throw UnsupportedOperationException("只使用 suspend 接口")
    override fun clone(): Call<T> = EnvelopeCall(delegate.clone())
    override fun cancel() = delegate.cancel()
    override fun isExecuted(): Boolean = delegate.isExecuted
    override fun isCanceled(): Boolean = delegate.isCanceled
    override fun request(): Request = delegate.request()
}
```

### 5.2 鉴权与登录失效

```kotlin
class AuthInterceptor(private val session: SessionStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request().newBuilder()
            .header("Authorization", "Bearer ${session.token.orEmpty()}")
            .build()
        return chain.proceed(request)
    }
}
```

- **401 处理**：收到 401 就清空本地会话，发一个「登录失效」事件，根界面跳到登录页并带上提示。后端没有刷新令牌，401 之后只能重新登录。
- **过期预判**：登录时用 `expiresIn` 算出过期时间存起来。启动时如果已过期，直接进登录页，不发请求；剩余不足一天时给一条不打断的提示。
- **启动校验**：本地 token 还在有效期内时，调一次 `GET /api/v1/auth/me` 确认服务端也认。

### 5.3 站点地址

登录页让用户填站点地址（例如 `https://blog.example.com`），规范化成带结尾斜杠的形式存进 DataStore。

Retrofit 用一个占位 baseUrl，再加一个拦截器在每次请求前把 scheme / host / port 换成当前站点地址，这样换站点不需要重建 Retrofit。

### 5.4 错误映射

| 情况 | 界面处理 |
| --- | --- |
| 401「登录已失效，请重新登录」 | 清会话，跳登录页 |
| 400 校验失败（`字段: 提示`） | 直接显示 `message`，尽量定位到对应输入框 |
| 404「文章不存在」/「说说不存在」 | 列表里移除该项；编辑器里提示并返回 |
| 409 冲突 | 显示 `message`（例如分类重名；启用乐观锁后还有「文章已被其他设备修改」） |
| 429 登录限流 | 登录页显示提示，按提示里的秒数倒计时并禁用按钮 |
| 5xx「服务器内部错误」 | 提示 + 重试按钮 |
| 网络不可达 | 提示「网络请求失败，请检查网络连接」；编辑器内容保留在草稿里 |

### 5.5 上传

```kotlin
interface UploadApi {
    @Multipart
    @POST("api/v1/admin/upload")
    suspend fun upload(@Part file: MultipartBody.Part): UploadResult
}

// 调用：compressedFile 是压缩 / 转换后的临时文件
val body = compressedFile.asRequestBody("image/jpeg".toMediaType())
val part = MultipartBody.Part.createFormData("file", compressedFile.name, body)
val result = uploadApi.upload(part)
```

服务端会按文件头核对真实格式，所以 part 的 `Content-Type` 必须和实际字节一致：压缩成 JPEG 就写 `image/jpeg`。

### 5.6 PATCH 请求体

文章和说说的 PATCH 是「没传的字段不动」。为了让「不传」和「显式清空」能区分开，请求体用 `buildJsonObject` 手工组装：没改的字段不写进去；要清空发布时间就写 `JsonNull`。不要用「所有字段给默认值、靠序列化器省略」的方式，那样无法表达显式的 `null`。

```kotlin
fun PostFormState.toPatch(): JsonObject = buildJsonObject {
    if (titleChanged) put("title", title)
    if (contentChanged) put("content", content)
    if (metaChanged) {
        put("slug", slug)
        put("excerpt", excerpt)
        put("cover", cover)
        put("categoryId", categoryId?.let { JsonPrimitive(it) } ?: JsonNull)
        put("tags", JsonArray(tags.map { JsonPrimitive(it) }))
        put("pinned", pinned)
    }
    if (statusChanged) put("status", status.wire)
    if (publishedAtChanged) put("publishedAt", publishedAt?.toString() ?: JsonNull)
}
```

---

## 6. 数据模型

接口数据类用 kotlinx.serialization，字段名与服务端 JSON 一致；服务端返回的 `null` 用可空类型表达。

```kotlin
@Serializable
enum class PostStatus {
    @SerialName("draft") Draft,
    @SerialName("published") Published,
}

@Serializable data class TagLite(val id: Int, val name: String, val slug: String)
@Serializable data class CategoryLite(val id: Int, val name: String, val slug: String)
@Serializable data class TocItem(val id: String, val text: String, val level: Int)

@Serializable
data class PostSummary(
    val id: Int,
    val title: String,
    val slug: String,
    val excerpt: String = "",
    val cover: String = "",
    val categoryId: Int? = null,
    val status: PostStatus,
    val pinned: Boolean = false,
    val views: Int = 0,
    val wordCount: Int = 0,
    val readingTime: Int = 1,
    val aiSummary: String = "",
    val aiSummaryModel: String = "",
    val aiSummaryAt: Instant? = null,
    val publishedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val category: CategoryLite? = null,
    val tags: List<TagLite> = emptyList(),
)

// 服务端的详情是列表项的扩展（多三个字段）。Kotlin 里直接把字段展开写一份最省事。
@Serializable
data class PostDetail(
    val id: Int,
    val title: String,
    val slug: String,
    val excerpt: String = "",
    val cover: String = "",
    val categoryId: Int? = null,
    val status: PostStatus,
    val pinned: Boolean = false,
    val views: Int = 0,
    val wordCount: Int = 0,
    val readingTime: Int = 1,
    val aiSummary: String = "",
    val aiSummaryModel: String = "",
    val aiSummaryAt: Instant? = null,
    val publishedAt: Instant? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val category: CategoryLite? = null,
    val tags: List<TagLite> = emptyList(),
    val content: String,
    val contentHtml: String,
    val toc: List<TocItem> = emptyList(),
)

@Serializable
data class Moment(
    val id: Int,
    val content: String,
    val images: List<String> = emptyList(),
    val location: String = "",
    val mood: String = "",
    val pinned: Boolean = false,
    val createdAt: Instant,
    val updatedAt: Instant,
)

@Serializable
data class Category(
    val id: Int,
    val name: String,
    val slug: String,
    val description: String = "",
    val sortOrder: Int = 0,
    val createdAt: Instant,
    val postCount: Int = 0,
)

@Serializable
data class MediaItem(
    val id: Int,
    val key: String,
    val url: String,
    val name: String = "",
    val mime: String = "",
    val size: Int = 0,
    val width: Int = 0,
    val height: Int = 0,
    val storage: String = "local",   // local | s3
    val createdAt: Instant,
)

@Serializable
data class UploadResult(
    val id: Int,
    val url: String,
    val key: String,
    val name: String,
    val size: Int,
    val width: Int,
    val height: Int,
)

@Serializable
data class Pagination(val page: Int, val pageSize: Int, val total: Int, val totalPages: Int)

@Serializable
data class Paged<T>(val items: List<T>, val pagination: Pagination)

@Serializable
data class PreviewResult(
    val html: String,
    val toc: List<TocItem> = emptyList(),
    val wordCount: Int,
    val readingTime: Int,
    val excerpt: String = "",
)

@Serializable
data class UserInfo(val id: Int, val username: String, val displayName: String = "", val role: String = "admin")

@Serializable
data class LoginResult(val token: String, val expiresIn: Long, val user: UserInfo)

@Serializable
data class DashboardStats(
    val posts: PostCounts,
    val moments: MomentCounts,
    val messages: MessageCounts,
    val links: LinkCounts,
    val views: Int,
    val recentPosts: List<RecentPost>,
    val recentMessages: List<RecentMessage>,
) {
    @Serializable data class PostCounts(val total: Int, val published: Int, val draft: Int)
    @Serializable data class MomentCounts(val total: Int)
    @Serializable data class MessageCounts(val total: Int, val pending: Int)
    @Serializable data class LinkCounts(val total: Int, val pending: Int)
    @Serializable data class RecentPost(
        val id: Int, val title: String, val slug: String, val status: PostStatus,
        val views: Int, val publishedAt: Instant?, val updatedAt: Instant,
    )
    @Serializable data class RecentMessage(
        val id: Int, val nickname: String, val content: String, val status: String,
        val postId: Int?, val createdAt: Instant,
    )
}
```

时间字段统一用 `Instant`，JSON 格式是 ISO-8601。界面展示时转成设备本地时区。

---

## 7. 页面与交互

### 7.1 信息架构

底部导航四项：概览、文章、说说、我的。悬浮按钮随页面变化：文章页是「写文章」，说说页是「发说说」。两个编辑器是全屏页面，不显示底部导航。

```mermaid
flowchart TD
  Login["登录"] --> Dashboard["概览"]
  Dashboard --> Posts["文章列表"]
  Dashboard --> Moments["说说列表"]
  Dashboard --> Me["我的"]
  Posts --> Editor["文章编辑器"]
  Moments --> MomentEditor["说说编辑器"]
  Editor --> Media["媒体选择器"]
  MomentEditor --> Media
```

### 7.2 登录

```
┌──────────────────────────────┐
│            后台              │
│      用 Next.js 搭的博客      │
│                              │
│  站点地址                    │
│  ┌────────────────────────┐  │
│  │ https://blog.example…  │  │
│  └────────────────────────┘  │
│  用户名                      │
│  ┌────────────────────────┐  │
│  │ admin                  │  │
│  └────────────────────────┘  │
│  密码                        │
│  ┌────────────────────────┐  │
│  │ ••••••••               │  │
│  └────────────────────────┘  │
│  ┌────────────────────────┐  │
│  │         登  录         │  │
│  └────────────────────────┘  │
│  用户名或密码错误            │
└──────────────────────────────┘
```

- 站点地址首次为空，之后记住。
- 用公开接口 `GET /api/v1/site` 显示站点名称，顺便确认连对了站点。
- 提交 `POST /api/v1/auth/login`，成功后保存 `token`、过期时间和用户信息，进入概览。
- 错误直接显示服务端 `message`；429 时按提示里的秒数倒计时并禁用按钮。

### 7.3 概览

数据来自 `GET /api/v1/admin/stats`。

- **卡片**：文章（总数 / 已发布 / 草稿）、说说总数、总浏览、待审留言、待审友链。
- **最近更新**：最近 5 篇文章，点进去编辑。
- **快捷入口**：写文章、发说说。
- 待审留言和友链在一期只显示数字（没有对应页面），二期接入后再变成入口。

### 7.4 文章列表

```
┌──────────────────────────────┐
│ 文章                   [＋]  │
│ ┌──────────────────────────┐ │
│ │ 搜索标题或内容…           │ │
│ └──────────────────────────┘ │
│ (全部) (已发布) (草稿) 分类▾ │
│ ──────────────────────────── │
│ 📌 用 Next.js 搭一个前后端…  │
│    /用-next-js-搭一个… 前端  │
│    已发布 · 128 浏览 · 12-08 │
│                          ⋮   │
│ ──────────────────────────── │
│    给文章加一个 AI 摘要      │
│    /给文章加一个-ai-摘要 AI  │
│    草稿 · 0 浏览 · 12-07     │
│                          ⋮   │
└──────────────────────────────┘
```

- **搜索**：服务端按标题、摘要、正文模糊匹配；输入后 300ms 防抖再请求。
- **筛选**：状态（全部 / 已发布 / 草稿）、分类（下拉，传 slug）、排序（最新 / 最旧 / 最热）。
- **列表项**：标题、`/slug`、分类、状态、置顶标记、浏览数、时间（没有发布时间时显示更新时间，与 Web 后台一致）。
- **更多菜单**：编辑、发布 / 撤回、置顶 / 取消置顶、重新生成 AI 摘要、复制链接、在浏览器打开（仅已发布）、删除。
- **分页**：Paging 3，`pageSize = 20`，`initialLoadSize = 20`（默认是 3 倍，首屏会一次请求 60 条），`prefetchDistance = 5`。
- **乐观更新**：发布 / 撤回、置顶先改界面，失败再回滚并提示。
- **删除确认**：文案与 Web 后台一致，「确定要删除《标题》吗？该操作不可恢复。」
- **本地草稿**：列表顶部有「本地草稿」入口，有未提交的草稿时出现（§8）。

### 7.5 文章编辑器

```
┌──────────────────────────────┐
│ ←  写文章        草稿  发布  │
├──────────────────────────────┤
│ ┌──────────────────────────┐ │
│ │ 标题                     │ │
│ └──────────────────────────┘ │
│ ▸ 分类 · 标签 · 摘要 · 封面  │
│ (编辑) (预览)                │
│ H2 B I 🔗 `</>` ``` ❝ • 1. 🖼 │
│ ┌──────────────────────────┐ │
│ │ ## 为什么选择 Next.js     │ │
│ │                          │ │
│ │                          │ │
│ └──────────────────────────┘ │
│ 字数 128 · 约 1 分钟         │
└──────────────────────────────┘
```

- **顶栏**：返回、「存为草稿」、「保存并发布」；溢出菜单里放发布时间、置顶、删除。状态由两个保存按钮决定，不再单独放状态下拉。
- **标题**：大号输入，必填。
- **元信息区**（可折叠）：
  - 链接别名：占位提示「留空自动生成」。
  - 分类：下拉，含「无分类」。
  - 标签：输入后回车或逗号提交成 chip，最多 10 个，可删除。
  - 摘要：占位提示「留空则自动从正文提取」。
  - 封面：上传 / 媒体库 / 手填地址，有值时显示预览。
- **正文**：编辑 / 预览两个标签页。
  - 工具栏：标题、粗体、斜体、链接、行内代码、代码块、引用、无序列表、有序列表、插图、媒体库。逻辑与 Web 端一致（选区包裹、行前缀开关），下面两个纯函数可以直接移植。
  - 预览：内容变化后 300ms 防抖调用 `POST /api/v1/admin/preview`，顶部显示字数、阅读时长、目录节数，正文用 WebView 渲染返回的 HTML。
- **保存**：新建走 POST，编辑走 PATCH；成功后清草稿、返回列表并刷新。

工具栏用到的两个纯函数（对应 Web 端 `markdown-editor.tsx` 的 `wrap` 与 `prefixLine`）：

```kotlin
data class Edit(val text: String, val start: Int, val end: Int)

/** 用 before / after 包住选区；没有选区时放占位文字 */
fun wrap(value: String, start: Int, end: Int, before: String, after: String, placeholder: String): Edit {
    val inner = value.substring(start, end).ifEmpty { placeholder }
    val text = value.replaceRange(start, end, before + inner + after)
    val from = start + before.length
    return Edit(text, from, from + inner.length)
}

/** 给光标所在行加前缀；这一行已经有同样的前缀就去掉（标题、引用、列表） */
fun prefixLine(value: String, start: Int, end: Int, prefix: String): Edit {
    val lineStart = value.lastIndexOf('\n', start - 1).let { if (it < 0) 0 else it + 1 }
    val lineEnd = value.indexOf('\n', end).let { if (it < 0) value.length else it }
    val line = value.substring(lineStart, lineEnd)
    val next = if (line.startsWith(prefix)) "" else prefix
    val text = value.replaceRange(lineStart, lineStart, next)
    val delta = next.length - prefix.length
    return Edit(text, (start + delta).coerceAtLeast(lineStart), (end + delta).coerceAtLeast(lineStart))
}
```

在 Compose 里把结果应用到 `TextFieldValue`：

```kotlin
value = value.copy(text = edit.text, selection = TextRange(edit.start, edit.end))
```

预览的 WebView 装载方式：

```kotlin
val page = """
    <!doctype html>
    <html class="${if (dark) "dark" else ""}">
    <head>
      <meta charset="utf-8">
      <meta name="viewport" content="width=device-width, initial-scale=1">
      <base href="$baseUrl/">
      <style>${typesetCss}</style>
    </head>
    <body><article class="typeset">$html</article></body>
    </html>
""".trimIndent()
webView.loadDataWithBaseURL(baseUrl, page, "text/html", "utf-8", null)
```

- `typesetCss` 从 `assets` 读一次后内联进 `<style>`：把站点 `globals.css` 里的 `.typeset` 段、代码高亮段（`[data-rehype-pretty-code-figure]` 等）和 `:root` / `.dark` 两套颜色变量抄过来。
- 深色模式靠 `<html class="dark">` 切换，与站点一致。代码高亮为每个词法单元输出浅色 / 深色两套颜色变量，切换主题只是换用哪一套。
- `<base href>` 让正文里的相对路径图片（`/api/uploads/...`、`/api/media/...`）能解析到站点。
- WebView 设置：关闭 JavaScript、文件访问、内容访问，禁止混合内容；链接点击交给系统浏览器，不在 WebView 里跳转。

### 7.6 说说列表

```
┌──────────────────────────────┐
│ 说说                   [＋]  │
│ ──────────────────────────── │
│ 📌 今天把安卓端的接口对完了   │
│ ┌────┐ ┌────┐ ┌────┐        │
│ │    │ │    │ │    │        │
│ └────┘ └────┘ └────┘        │
│ 上海 · 开心 · 12-09 21:30     │
│                     编辑 ⋮   │
│ ──────────────────────────── │
│ 周末去爬山，膝盖已废         │
│ 杭州 · 累 · 12-07 18:02       │
│                     编辑 ⋮   │
└──────────────────────────────┘
```

- **顺序**由服务端决定：置顶在前，再按时间倒序。客户端不重排。
- **卡片**：内容（最多 3 行）、图片缩略图（3 列网格）、位置、心情、置顶标记、时间。
- **操作**：编辑、置顶 / 取消置顶、删除（二次确认）。
- **分页**：与文章列表相同。

### 7.7 说说编辑器

- **内容**：多行输入，右下角显示 `n / 2000`。
- **图片**：最多 9 张。来源：相册多选、拍照、媒体库、粘贴地址。每张可删除，上传中显示进度；满 9 张后禁用添加。
- **位置**：文本输入（≤ 60 字）。二期可加「当前位置」。
- **心情**：文本输入（≤ 20 字）加几个预设快捷项。
- **置顶**：开关。
- **发布时间**：折叠项，默认当前时间；补发或改时间时展开。接口支持 `createdAt`，Web 后台没有这个入口。
- **保存**：发布走 POST，编辑走 PATCH。

### 7.8 媒体选择器

- 网格展示，24 张一页；搜索按文件名或存储键；可按存储位置（全部 / 本地磁盘 / 对象存储）筛选。
- 封面场景单选；说说场景多选，剩余名额不足时提示。
- 图片地址可能是站内相对路径，加载前统一拼上站点地址。

### 7.9 我的

当前账号（显示名、用户名）、站点地址（可切换）、退出登录、清理本地草稿、深色模式跟随系统、关于。

---

## 8. 本地草稿与容错

移动端最重要的体验是「写了一半的东西不能丢」。

```kotlin
@Entity(tableName = "drafts")
data class DraftEntity(
    @PrimaryKey val key: String,     // "post:new" | "post:42" | "moment:new" | "moment:7"
    val type: String,                // post | moment
    val targetId: Int?,              // null 表示新建
    val baseUpdatedAt: Instant?,     // 编辑已有内容时：载入时看到的服务端 updatedAt
    val payload: String,             // 表单内容（JSON）
    val updatedAt: Instant,
)
```

- **写入**：编辑器内容变化后 800ms 防抖写入；应用退到后台时立即写入。
- **恢复**：进入编辑器时先查草稿；有草稿就恢复，并显示「已恢复未保存的草稿（保存于 …）」，提供「丢弃」。
- **清除**：保存成功后删除对应草稿。
- **返回拦截**：有未保存改动时弹出「保存草稿 / 放弃 / 继续编辑」。
- **失败保留**：保存或上传失败时不清草稿，提示后允许重试。
- **本地草稿入口**：文章和说说列表顶部显示未提交的草稿，可继续编辑或直接发布。
- **并发编辑**：服务端 PATCH 不校验版本，手机和 Web 同时改同一篇会后写覆盖先写。客户端的缓解办法是载入时记下 `updatedAt`，保存前先 GET 一次比对，不一致就提示「文章已在别处被修改」，让用户选择覆盖或重新载入。彻底解决需要后端加乐观锁（§11.2）。

---

## 9. 图片处理

- **选择**：用 `PickVisualMedia`（Android 13+ 是系统照片选择器，更早版本自动回退到文档选择器），不需要申请存储权限；拍照用 `FileProvider` 写临时文件。
- **格式**：服务端只收 PNG / JPG / WebP / GIF / AVIF，并按文件头核对。相册和相机给出的 HEIC / HEIF 必须先转成 JPEG。
- **体积**：超过 5 MB 会被拒。上传前压缩：长边限制在 2560 像素，JPEG 质量 85；带透明通道的图保留 PNG。
- **方向**：压缩时按 EXIF 旋转摆正，避免上传后图片歪着。
- **地址**：上传返回的 `url` 可能是站内相对路径，展示时拼站点地址；写进文章或说说时原样保存相对路径（服务端允许以 `/` 开头的地址）。
- **重试**：上传失败最多重试 3 次（指数退避），仍失败则保留本地文件并提示。

```kotlin
fun String.absolute(baseUrl: String): String =
    if (startsWith("http://") || startsWith("https://")) this else baseUrl.trimEnd('/') + this
```

---

## 10. 安全

- **token**：加密后落盘（Tink + DataStore，或 `EncryptedSharedPreferences`），不存明文；不存密码。
- **传输**：只允许 HTTPS；调试包才放行明文 HTTP（`network_security_config` 只在 debug 源集里配）。
- **WebView**：关闭 JavaScript、文件访问、内容访问，禁止混合内容，外链交给系统浏览器。
- **日志**：网络日志拦截器只在 debug 构建启用，且不打印 `Authorization` 头。
- **备份**：关闭应用备份（`android:allowBackup="false"`），避免 token 随备份导出。
- **退出登录**：清本地会话。如需服务端立刻吊销，见 §11.1。

---

## 11. 可选的后端增强

以下三项都不是客户端落地的前提，按需要再做。

### 11.1 登出支持 Bearer

现状：`POST /api/v1/auth/logout` 只从 Cookie 取会话，安卓端调用它不会吊销 token，旧 token 要等 7 天自然过期。改动很小（`src/app/api/v1/auth/logout/route.ts`，补 `verifySessionToken` 的引入）：

```ts
export async function POST(request: NextRequest) {
  return handle(async () => {
    const authorization = request.headers.get("authorization");
    if (authorization?.startsWith("Bearer ")) {
      const session = await verifySessionToken(authorization.slice(7).trim());
      if (session) await revokeSession(session.jti);
    } else {
      const session = await getSession();
      if (session) await revokeSession(session.jti);
    }
    const jar = await cookies();
    jar.delete(SESSION_COOKIE);
    return ok({ success: true });
  });
}
```

### 11.2 文章乐观锁

`updatePost` 不检查版本。给 `postSchema` 加一个可选的 `updatedAt`，客户端把它载入时看到的值一起传回来，服务端不一致就返回 409：

```ts
if (input.updatedAt && existing.updatedAt.getTime() !== new Date(input.updatedAt).getTime()) {
  throw new ApiError("文章已被其他设备修改，请刷新后重试", 409);
}
```

客户端收到 409 后提示并重新载入。

### 11.3 定时发布

如果需要，公开列表与详情要增加「发布时间不晚于现在」的过滤：`listPosts` 在 `status === "published"` 时加 `lte(posts.publishedAt, new Date())`，`getPostBySlug` 同理。这是行为变更：现有未来时间的文章会变成到点才可见。

### 11.4 其他（按需）

- 移动端更长的会话或刷新令牌。
- 新留言 / 新友链申请的推送通知（需要设备令牌登记接口）。

---

## 12. 实施计划与验收

| 里程碑 | 内容 | 验收 |
| --- | --- | --- |
| M0 | 工程骨架：Gradle、Compose、主题、Hilt、导航 | 空壳能跑起来 |
| M1 | 网络层 + 登录 + 会话 | 登录成功、密码错误、限流、过期四类路径都正确 |
| M2 | 概览 + 文章列表 + 状态操作 | 搜索、筛选、排序、分页、发布 / 撤回、置顶 / 删除可用 |
| M3 | 文章编辑器 | 新建、编辑、工具栏、预览、插图、草稿恢复、发布 |
| M4 | 说说 | 列表、发布（1 张与 9 张图）、编辑、置顶、删除、草稿 |
| M5 | 媒体选择器 + 体验打磨 | 选图、相对路径图片显示、深色模式、空态与错误态 |
| M6（可选） | 留言 / 友链审核 | 审核与回复可用 |

**联调方式**

- 后端本地：`npm run dev`（默认 3000 端口）。真机走同一网段访问 `http://<电脑 IP>:3000`，模拟器用 `adb reverse tcp:3000 tcp:3000`；调试包放行明文 HTTP。
- 线上：Docker Compose + Caddy，用实际域名和 HTTPS。

**验收清单**

- [ ] 登录成功、密码错误、限流（429）、token 过期后回到登录页
- [ ] 文章：搜索、状态与分类筛选、排序、分页加载、发布、撤回、置顶、删除
- [ ] 编辑器：新建、编辑、工具栏、预览与线上一致、插图、草稿恢复、发布后线上可见
- [ ] 说说：发布（1 张与 9 张图）、2000 字上限提示、编辑、置顶、删除
- [ ] 上传：5 MB 边界、HEIC 转 JPEG、相对路径图片能显示
- [ ] 断网：草稿不丢，恢复网络后能发布
- [ ] 深色模式、空态、错误态

**工具链**

需要 JDK 17+ 与 Android Studio（或命令行 SDK 工具）。当前开发机没有安装 JDK / Gradle / Android SDK，这份设计没有经过编译验证。

---

## 13. 需要你确认的问题

1. 客户端代码放同一仓库的 `android/` 目录，还是单独开一个仓库？（建议同一仓库，接口字段变更时能一起改。）
2. 一期要不要把留言审核和友链审核也带上？手机上审核留言很常见，接口已经现成。
3. 要不要定时发布？要的话需要后端加过滤（§11.3）。
4. 要不要新留言 / 新友链的推送通知？
