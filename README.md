# XIN（Android）

[![CI](https://github.com/vxincode/xin-android/actions/workflows/ci.yml/badge.svg)](https://github.com/vxincode/xin-android/actions/workflows/ci.yml)

`https://xin.lt` 的专用安卓后台客户端：管理文章、写文章、发说说、看运维。

接口复用博客现有的 `/api/v1`（博客仓库是 [vxincode/xin-blog](https://github.com/vxincode/xin-blog)）。后端另有三处小改动：

- 登录接口支持 `rememberMe`：安卓端带这个字段时签发 180 天的令牌（Web 后台的 Cookie 仍是 7 天）。
- 新增公开的健康探针 `GET /api/v1/health`：返回应用、数据库、Redis 三项的状态与延迟。
- AI 摘要的输出额度从 400 提到 1600，被截断时加倍重试。原因是推理模型（如 deepseek-flash）会先「思考」再写正文，额度太小会让正文被截断成空，然后回退到本地摘要；现在回退时还会写一条运维日志。

设计文档见 [`docs/android-admin-client.md`](docs/android-admin-client.md)。

## 打开与构建

1. 用 Android Studio 打开仓库根目录（需要 JDK 17+）。
2. 首次同步会下载 Gradle 8.13 和依赖。国内网络慢时，按 `settings.gradle.kts` 里的注释把仓库换成阿里云镜像。
3. 运行 `app`（调试包）。命令行构建：`./gradlew :app:assembleDebug`。

工具链：AGP 8.10.1、Kotlin 2.1.21、Compose Multiplatform 1.8.2（Android 端对应 androidx Compose 1.8.2 与 Material3 1.3.2）。

工程没有配置签名，`release` 构建产出的是未签名 APK。需要发布时在 `app/build.gradle.kts` 里加 `signingConfigs`。

## 使用

1. 启动后进入登录页，填写用户名和密码。
2. 登录状态会长期保留（服务端签发 180 天令牌，本地用 Android Keystore 加密保存），不需要每次打开都登录。

站点地址内置在应用里（`app/build.gradle.kts` 的 `siteUrl`，默认 `https://xin.lt`），登录页不需要填写。构建时可以用 `-PsiteUrl=...` 覆盖。

| 页面 | 能做什么 |
| --- | --- |
| 概览 | 文章 / 说说 / 浏览 / 待处理数量，探针摘要（应用、数据库、Redis 与往返耗时），最近更新的文章，快捷入口 |
| 文章 | 搜索、状态与分类筛选、排序、分页加载；发布 / 撤回、置顶、删除、重新生成 AI 摘要、复制链接、在浏览器打开 |
| 文章编辑器 | 富文本 / Markdown 源码 / 服务端预览三种模式；格式工具栏、插图（相册 / 拍照 / 媒体库）、分类、标签、摘要、封面、发布时间、置顶；本地草稿 |
| 说说 | 列表、发布（最多 9 张图）、编辑、置顶、删除；本地草稿 |
| 运维 | 探针与系统状态（应用、数据库、Redis、存储、日志、备份）、日志筛选与分页、备份列表与立即备份、缓存清理 |
| 我的 | 账号、登录有效期、清理草稿、退出登录；内容管理入口 |
| 留言审核 | 全部 / 待审核 / 已通过 / 垃圾 筛选，留言板与文章评论；通过、标记垃圾、回复、删除 |
| 友链 | 全部 / 待审核 / 已通过 / 已拒绝 筛选；通过、拒绝、新增、编辑、删除 |
| 分类 | 列表（含文章数）；新增、编辑、删除 |

留言、友链、分类三个页面从「我的」进入，概览页的「待处理」卡片直接进入留言审核。

## 本地联调

后端在 [vxincode/xin-blog](https://github.com/vxincode/xin-blog) 仓库，`npm run dev` 启动后默认 3000 端口。构建时把站点地址指到本地：

- 模拟器：`adb reverse tcp:3000 tcp:3000`，然后 `./gradlew :app:assembleDebug -PsiteUrl=http://localhost:3000`。
- 真机：手机与电脑在同一网段，`./gradlew :app:assembleDebug -PsiteUrl=http://<电脑 IP>:3000`。

调试包放行明文 HTTP；正式包只允许 HTTPS（`app/src/main/res/xml/network_security_config.xml`）。

## 界面

对齐博客前端的黑白极简风格，不使用安卓原生的控件观感：

- **配色**：博客 `globals.css` 的 zinc 语义色（背景、前景、卡片、弱化、边框、主色、危险色、成功色），深浅两套。
- **字体**：Geist Sans / Geist Mono（随应用打包，许可证见 `licenses/Geist-OFL.txt`）。
- **图标**：Lucide（`com.composables:icons-lucide`），与博客的 lucide-react 同一套。
- **组件**：`ui/components` 下自建，形状与尺寸对齐 shadcn/ui（按钮 6dp 圆角、卡片 8dp、细边框、14sp 中等字重），没有用 Material 的 OutlinedTextField、NavigationBar 等。
- **编辑器**：`com.mohamedrejeb.richeditor` 富文本编辑器，工具栏支持标题、粗斜体、删除线、行内代码、列表、链接、图片；内容以 Markdown 导入导出。图片在富文本里显示为「〔图片 N〕」占位（原因见「已知限制」）。

## 工程结构

单模块，按包分层：

```
app/src/main/java/com/example/blogadmin/
├── BlogAdminApp.kt        应用入口，异步载入会话
├── AppContainer.kt        手工依赖容器（没有用 Hilt）
├── core/
│   ├── network/           OkHttp / Retrofit、响应包校验、Bearer 鉴权、站点地址替换
│   ├── model/             接口数据类（含运维与探针）
│   ├── session/           会话存储，token 用 Android Keystore 加密
│   ├── draft/             本地草稿（DataStore）
│   └── util/              图片压缩、地址、时间与格式化
├── data/                  接口定义与各个 Repository
└── ui/
    ├── theme/             色板、字体、圆角
    ├── components/        按钮、输入框、卡片、顶栏 / 底栏、对话框、面板、提示等
    ├── nav/               路由、底部导航、导航图
    └── login/ dashboard/ posts/ moments/ media/ ops/ messages/ links/ categories/ settings/
```

几个约定：

- 所有接口返回 `{ code, message, data }`。接口方法声明的返回类型是 `ApiEnvelope<T>`，`EnvelopeCallAdapter` 把 HTTP 失败或 `code !== 0` 统一转成 `ApiException`（`message` 是后端的中文提示，可以直接展示），业务数据用 `requireData()` 取出。
- 新建与修改的请求体用 `JsonObject` 手工组装：PATCH 里没传的字段不动，需要清空某个字段时显式写 `null`。
- 预览不在本地渲染：用后端返回的 HTML，在 WebView 里套 `assets/typeset.css`（移植自站点 `globals.css`）。
- 接口数据类里的时间字段是 `java.time.Instant`，用 `InstantSerializer` 按 ISO-8601 解析。
- 性能：列表用 Paging 3 + 稳定 key 与 `contentType`；搜索输入防抖后再请求；图片压缩在 IO 线程；会话异步载入，启动不阻塞主线程；富文本到 Markdown 的同步做了防抖。

## 与设计文档的差异

- 登录页不填写站点地址：专用客户端，地址内置为 `BuildConfig.SITE_URL`。
- 登录状态长期保留：登录请求带 `rememberMe`，服务端签发 180 天令牌。
- 编辑器以富文本为主，Markdown 源码为辅：含代码块、表格或 HTML 的文章默认用源码模式打开。
- 留言、友链、分类三个管理模块是在设计文档之后补上的。
- 「重新生成 AI 摘要」会显示实际使用的模型；服务端回退到本地摘要时提示「AI 接口没有返回内容，已改用本地摘要」。
- 没有拆多模块，没有用 Hilt 和 Room：依赖由 `AppContainer` 手工装配，草稿用 DataStore 存一份 JSON。
- 图片上传只显示「上传中」，没有做百分比进度。
- 列表里的发布 / 撤回 / 置顶不是乐观更新：操作成功后重新拉取列表。
- 编辑已有文章时，保存前会先比对服务端的更新时间；发现被别处改过就提示「覆盖」或「重新载入」。后端仍然没有乐观锁。
- 说说没有单条查询接口，编辑时取列表里缓存的条目；缓存里没有就翻页查找（最多 1000 条）。

## 已知限制

- 富文本编辑器不能表达代码块、表格、引用等结构：在富文本模式下它们以原文显示，保存时 Markdown 会被重写。需要保留原样时请用源码模式。
- 富文本编辑器内核（richeditor-compose 1.0.0-rc12）不支持图片：它给图片占位时插入的是 U+FFFD（界面上的方块问号），导出 Markdown 时还会把图片丢掉或写成乱码。所以富文本模式里图片显示为「〔图片 N〕」占位，保存时自动还原成原来的写法，编辑器下方给出正文图片的缩略图；预览和发布后的页面正常显示图片。想在富文本里直接看到图片，需要升级编辑器库（1.0.0-rc14 起支持），而它要求 Kotlin 2.3+ 与 Compose Multiplatform 1.10+。
- 退出登录只清本地 token：后端的登出接口只认 Cookie，服务端会话要等令牌过期（设计文档 §11.1 给了改法）。
- 没有定时发布：后端不按发布时间过滤。
- 界面文案直接写在代码里，没有做多语言。

## 测试

```
./gradlew :app:testDebugUnitTest
```

- `EnvelopeCallAdapterTest`：用 MockWebServer 走完整的 Retrofit 链路（转换器 + 解包器），验证响应包的处理——成功、401 带中文提示、`code` 非 0、缺少 `data`、列表里的时间与嵌套对象。
- `MarkdownToolsTest`、`UrlsTest`：纯函数。
- `ContentImagesTest`：图片占位的替换与还原（代码块、行内代码、HTML 图片、带标题的图片），以及经过富文本库往返后图片不丢、不出现替换字符。
- `MomentBodyTest`：说说请求体里 `createdAt` 的取值。
- `ToastHostStateTest`：提示条按时消失、互相顶替，以及调用方离开后仍然按时消失。

界面和真实后端的联调需要手动验证。

## 开源

- 许可：[MIT](LICENSE)。字体与依赖的许可证见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。
- 贡献：见 [CONTRIBUTING.md](CONTRIBUTING.md)。安全问题请按 [SECURITY.md](SECURITY.md) 私下报告。
- 包名 `com.example.blogadmin` 是示例命名空间。要发布自己的版本，把它改成自己的域名反写：同时改 `app/build.gradle.kts` 的 `namespace` / `applicationId` 和源码里的包声明。
- 站点地址默认是 `https://xin.lt`，构建时用 `-PsiteUrl=...` 覆盖。
