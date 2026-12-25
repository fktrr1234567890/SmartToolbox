# 手机端 / Mobile

智能工具箱手机端源码目录（Android 原生）。

- 启动页：`SplashActivity.kt`，约 2 秒，图标 + 「让功能变为免费」
- 权限页：`PermissionActivity.kt`，首进扫描五项权限，缺哪项就要哪项
- 主界面：`MainActivity.kt` + `ui/` + `page/`，四个板块 + 底部毛玻璃栏 + 左侧抽屉
- 打包产物：请到 `build-mobile` 分支的 `packages/mobile/` 目录取

## 怎么编出 apk

工程文件已经齐了（Gradle 8.7 + AGP 8.5.2 + Kotlin 1.9.24），本机装了 JDK 17 就能编：

```bash
cd mobile
# 第一次没有 wrapper 的话用系统 gradle；有 wrapper 就 ./gradlew
gradle assembleDebug        # 产物：app/build/outputs/apk/debug/app-debug.apk
gradle assembleRelease      # 产物：app/build/outputs/apk/release/app-release.apk
```

- `compileSdk 34`、`targetSdk 34`、`minSdk 23`，包名 `com.smarttoolbox.app`
- 没有任何第三方依赖，全是系统原生控件，所以包很小（debug 约 800KB，release 约 625KB）
- release 想用真签名：设置环境变量 `ANDROID_KEYSTORE_PATH` / `ANDROID_KEYSTORE_PASSWORD` / `ANDROID_KEY_ALIAS` / `ANDROID_KEY_PASSWORD`，没配就退回 debug 签名（也能装）
- `gradle/wrapper/gradle-wrapper.jar` 是二进制没法放进这个仓库，要 `./gradlew` 就在本机跑一次 `gradle wrapper` 生成它；不生成也能编，直接把 `gradle` 当命令用

### 自动打包

`.github/workflows/android-build.yml`：推 `main`（动了 `mobile/` 下文件）就跑一次编译；打 `mobile-v*` 的 tag 时会额外

1. 把两个 apk 发成 Release
2. 把 apk 同步进 `build-mobile` 分支的 `packages/mobile/`

所以出正式包就一条命令：

```bash
git tag mobile-v1.0.0 && git push origin mobile-v1.0.0
```

## 权限页

流程：`SplashActivity`（2 秒）→ `PermissionActivity`（扫描 + 要权限）→ `MainActivity`。

| 文件 | 作用 |
| --- | --- |
| `java/.../PermissionActivity.kt` | 扫描 + 要权限的全部逻辑 |
| `res/layout/activity_permission.xml` | 权限页布局（标题 / 进度 / 列表 / 一键开启 / 进入 / 跳过） |
| `res/layout/item_permission.xml` | 列表一行：状态色条 + 标题说明 + 状态药丸 + 去开启 |
| `res/drawable/bg_perm_row.xml` 等 | 行底、按钮、药丸的圆角背景 |

五项权限对应的系统动作：

| 权限 | 怎么要 |
| --- | --- |
| 存储 | 13+：`READ_MEDIA_IMAGES/VIDEO/AUDIO` 弹系统窗；11~12：跳 `ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION`；更早：`READ/WRITE_EXTERNAL_STORAGE` |
| 位置信息 | 定位权限弹窗；权限有了但定位开关关着 → `ACTION_LOCATION_SOURCE_SETTINGS` |
| 麦克风 | `RECORD_AUDIO` 系统弹窗 |
| 悬浮窗 | `ACTION_MANAGE_OVERLAY_PERMISSION`（直接定位到本应用那一页） |
| 消息 | 13+ 先弹 `POST_NOTIFICATIONS`，再跳 `ACTION_APP_NOTIFICATION_SETTINGS` |

进页面先 `allGranted()`，全齐直接进主界面不打扰；「一键开启」按队列逐项弹，从系统页回来接着下一项，中途退出也不会卡。

编译需要 `compileSdk 34`（用到 `READ_MEDIA_*`、`POST_NOTIFICATIONS`、`MANAGE_EXTERNAL_STORAGE` 这些常量），`minSdk 23`。

## 主界面（四个板块 + 底部毛玻璃栏 + 侧边抽屉）

界面全部自绘（Canvas），不引任何三方 UI 库；一个文件一个东西，不堆在一个文件里。

| 文件 | 作用 |
| --- | --- |
| `ui/UiTheme.kt` | 颜色 / 尺寸 / 画字画圆角，改色只改这一个 |
| `ui/BlurKit.kt` | 缩小 + 两遍方框模糊，做毛玻璃用 |
| `ui/NotDoneButton.kt` | 占位按钮：卡片 + 左侧红竖条 + 居中「未完成」+ 右侧小箭头 |
| `ui/FrostedBar.kt` | 底部毛玻璃栏：截身后内容模糊 + 白色蒙版 + 高光，四个 tab + 自绘图标 |
| `ui/SideDrawer.kt` | 抽屉：遮罩 + 面板从左滑入，条目也写「未完成」，高度不够自动少放行 |
| `page/BasePage.kt` | 页面骨架：标题 / 说明 / 提示 / 「功能入口」/ 按钮网格 / 可选抽屉入口 |
| `page/HomePage.kt` | 板块一（`withDrawer = true`，唯一有三道杠的） |
| `page/ToolsPage.kt` | 板块二（6 个占位） |
| `page/HistoryPage.kt` | 板块三（4 个占位） |
| `page/MinePage.kt` | 板块四（3 个占位） |
| `MainActivity.kt` | 外壳：内容铺满、底栏浮在上面、切页、开合抽屉、返回键先关抽屉 |

要点：

- 底部栏真毛玻璃：`contentSource` 回调拿到身后 View，`draw` 到 Bitmap → `BlurKit` 模糊 → 只取底部一条铺到栏上
- 切页后调 `bar.refreshBackdrop()`，否则模糊的是上一页
- 抽屉入口只在 `HomePage` 定义的那一块可点（`BasePage` 的 `withDrawer` 控制）
- 所有按钮上写的字都是「未完成」（`NotDoneButton` 里那个 `label`、抽屉条目同）
- 板块页统一 2 列网格，行距、按钮高跟着 `UiTheme` 走

## 启动页

| 文件 | 作用 |
| --- | --- |
| `java/com/smarttoolbox/app/SplashActivity.kt` | 启动页逻辑，`SPLASH_MS = 2000L`，到点进 `PermissionActivity` |
| `res/layout/activity_splash.xml` | 布局：132dp 图标卡片 + 下面一行字 |
| `res/drawable/splash_card.xml` | 图标卡片底（深蓝圆角 + 竖向渐变） |
| `res/values/styles.xml` / `values-v31/styles.xml` | SplashTheme，先把窗口铺成深蓝再上内容；Android 12+ 系统启动图也调成同一个 |
| `AndroidManifest.xml` | `.SplashActivity` 设为 LAUNCHER，`.PermissionActivity` / `.MainActivity` 普通页 |

要改那行字：`res/values/strings.xml` 里的 `splash_slogan`。要改停留时间：`SPLASH_MS`。

Android 12+ 的系统启动图是强制的，所以 `values-v31` 里把 `windowSplashScreenBackground` 也设成了 `#0E1422`、图标用同一个 `@mipmap/ic_launcher`，两段衔接不会跳颜色。

## 应用图标（矢量，不用位图）

| 文件 | 作用 |
| --- | --- |
| `res/drawable/ic_launcher_foreground.xml` | 工具箱前景，纯 VectorDrawable |
| `res/drawable/ic_launcher_background.xml` | 深蓝竖向渐变底 |
| `res/mipmap-anydpi-v26/ic_launcher.xml` | 自适应图标（Android 8.0+） |
| `res/mipmap-anydpi-v26/ic_launcher_round.xml` | 圆形同款 |
| `res/mipmap-anydpi/ic_launcher.xml`、`ic_launcher_round.xml` | Android 7 及以下的矢量兜底 |

Android 7 及以下走矢量兜底：`res/mipmap-anydpi/ic_launcher.xml`（`layer-list` 叠渐变底 + 工具箱），所以从 minSdk 23 到最新系统都有一套图标，仓库里不需要任何位图。
