# 手机端 / Mobile

智能工具箱手机端源码目录（Android 原生）。

- 启动页：`SplashActivity.kt`，约 2 秒，图标 + 「让功能变为免费」
- 打包产物：请到 `build-mobile` 分支的 `packages/mobile/` 目录取

## 启动页

| 文件 | 作用 |
| --- | --- |
| `java/com/smarttoolbox/app/SplashActivity.kt` | 启动页逻辑，`SPLASH_MS = 2000L`，到点进 `MainActivity` |
| `res/layout/activity_splash.xml` | 布局：132dp 图标卡片 + 下面一行字 |
| `res/drawable/splash_card.xml` | 图标卡片底（深蓝圆角 + 竖向渐变） |
| `res/values/styles.xml` / `values-v31/styles.xml` | SplashTheme，先把窗口铺成深蓝再上内容；Android 12+ 系统启动图也调成同一个 |
| `AndroidManifest.xml` | `.SplashActivity` 设为 LAUNCHER，`.MainActivity` 普通页 |

要改那行字：`res/values/strings.xml` 里的 `splash_slogan`。要改停留时间：`SPLASH_MS`。

Android 12+ 的系统启动图是强制的，所以 `values-v31` 里把 `windowSplashScreenBackground` 也设成了 `#0E1422`、图标用同一个 `@mipmap/ic_launcher`，两段衔接不会跳颜色。

## 应用图标（矢量，不用位图）

| 文件 | 作用 |
| --- | --- |
| `res/drawable/ic_launcher_foreground.xml` | 工具箱前景，纯 VectorDrawable |
| `res/drawable/ic_launcher_background.xml` | 深蓝竖向渐变底 |
| `res/mipmap-anydpi-v26/ic_launcher.xml` | 自适应图标（Android 8.0+） |
| `res/mipmap-anydpi-v26/ic_launcher_round.xml` | 圆形同款 |

Android 7 及以下要位图兜底：`python3 icons/make_icon.py --deploy` 会生成 `mobile/assets/icon/mipmap-mdpi…xxxhdpi/ic_launcher.png`，拷进 `res/` 即可。
