# 贡献指南

感谢愿意参与这个项目。

## 报告问题

- 先搜一遍已有的 issue，避免重复。
- 缺陷请用「Bug 报告」模板，写清楚复现步骤、预期结果和实际结果，并附上手机系统版本与 App 版本。
- 功能建议请用「功能建议」模板，说明想解决的问题。
- 安全问题不要开公开 issue，按 [SECURITY.md](SECURITY.md) 私下报告。

## 开发环境

- JDK 17
- Android Studio（最新稳定版），或命令行 + Android SDK（compileSdk 35）
- 首次同步会下载 Gradle 8.13 和依赖；国内网络慢时，按 `settings.gradle.kts` 里的注释换阿里云镜像

```bash
./gradlew :app:assembleDebug          # 构建调试包
./gradlew :app:testDebugUnitTest      # 单元测试
./gradlew :app:lintDebug              # Lint
```

调试包默认连 `https://xin.lt`。要连自己的后端，构建时传站点地址：

```bash
./gradlew :app:assembleDebug -PsiteUrl=http://localhost:3000
```

模拟器上连本机后端时，先执行 `adb reverse tcp:3000 tcp:3000`。

## 提交改动

1. Fork 仓库，从 `main` 拉一个分支，名字用 `fix/xxx`、`feat/xxx` 这样的前缀。
2. 一个 PR 只做一件事，改动尽量小而集中。
3. 提交前跑一遍上面的三条命令。
4. 提交信息写清楚做了什么、为什么这么做，中英文都可以。
5. 发起 PR，描述改动与动机，关联相关的 issue。

## 代码约定

- 单模块，按包分层：`core`（网络、会话、草稿、工具）、`data`（接口与仓库）、`ui`（页面与自建组件）。
- 界面全部用 Jetpack Compose，自建组件放在 `ui/components`，不用 Material 的现成控件外观。
- 不引入 Hilt、Room 这类框架：依赖由 `AppContainer` 手工装配，草稿存 DataStore。
- 不加任何动画：页面切换、点击反馈、提示、面板都即时出现和消失。加载转圈是唯一保留的动效。
- 列表操作不用乐观更新：操作成功后重新拉取。
- 界面文案是中文，直接写在代码里。
- 包名 `com.example.blogadmin` 是示例命名空间；改成自己的域名反写时，需要同时改 `app/build.gradle.kts` 的 `namespace` / `applicationId` 和源码里的包声明。

## 现状

单元测试覆盖网络层解包、Markdown 工具、地址处理、图片占位与提示条。
界面和真实后端的联调需要手动验证，欢迎补充截图测试或端到端测试。
