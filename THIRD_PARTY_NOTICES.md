# 第三方许可

本项目以 [MIT](LICENSE) 许可发布。下面列出随应用分发或构建进 APK 的第三方组件。

## 随应用打包

| 组件 | 许可 | 说明 |
| --- | --- | --- |
| Geist Sans / Geist Mono 字体 | SIL Open Font License 1.1 | 字体文件在 `app/src/main/res/font/`，许可证全文见 `licenses/Geist-OFL.txt` |

## 依赖

| 组件 | 许可 |
| --- | --- |
| JetBrains Compose Multiplatform（运行时、基础库、Material 3） | Apache-2.0 |
| AndroidX（core-ktx、lifecycle、activity-compose、navigation-compose、paging、datastore、exifinterface） | Apache-2.0 |
| Kotlin 标准库、`kotlinx.coroutines`、`kotlinx.serialization` | Apache-2.0 |
| Retrofit、OkHttp | Apache-2.0 |
| Coil | Apache-2.0 |
| `com.mohamedrejeb.richeditor:richeditor-compose` | Apache-2.0 |
| `com.composables:icons-lucide`（Lucide 图标） | MIT |

## 只在测试与构建时使用

| 组件 | 许可 |
| --- | --- |
| JUnit 4 | EPL-1.0 |
| `kotlinx-coroutines-test`、MockWebServer | Apache-2.0 |
| Android Gradle Plugin、Gradle、Kotlin 编译器与 Compose 编译器插件 | Apache-2.0 |

精确版本见 `gradle/libs.versions.toml`，每个组件的许可证以它自己的仓库为准。
