# 智能工具箱 · Smart Toolbox

一个仓库放两端：电脑端（pc）与手机端（mobile）。启动都先过一张约 2 秒的启动页：应用图标 + 「让功能变为免费」，然后进主界面。

![应用图标](icons/icon-source.svg)

## 分支说明

| 分支 | 用途 | 放什么 |
| --- | --- | --- |
| `main` | 源码主分支 | `pc/` 电脑端源码，`mobile/` 手机端源码 |
| `build-pc` | 电脑端打包分支 | `packages/pc/` 电脑端可执行包（exe / zip / 安装包） |
| `build-mobile` | 手机端打包分支 | `packages/mobile/` 手机端安装包（apk） |

## 目录结构（main）

```
SmartToolbox/
├── README.md
├── icons/                    图标：矢量源 + 生成脚本，全是文本
│   ├── icon-source.svg       矢量源文件（浏览器可直接打开预览）
│   └── make_icon.py          生成 PC 的 .ico / 各尺寸 PNG
├── pc/
│   ├── splash.py             启动页（tkinter 画出图标 + 那行字）
│   └── main.py               入口示例：启动页 2 秒 → 主窗口
└── mobile/app/src/main/
    ├── AndroidManifest.xml   启动页当桌面入口
    ├── java/.../SplashActivity.kt
    └── res/
        ├── drawable/ic_launcher_foreground.xml   矢量工具箱（纯 path）
        ├── mipmap-anydpi-v26/ic_launcher.xml     自适应图标
        ├── layout/activity_splash.xml            启动页布局
        └── values/styles.xml                     SplashTheme 主题
```

## 启动页（约 2 秒）

进入应用先显示：深蓝底 + 应用图标卡片 + 下面一行字「让功能变为免费」，停了约 2000ms 后自动进主界面，图标和字带淡入。

| 端 | 文件 | 怎么调 |
| --- | --- | --- |
| 电脑 | `pc/splash.py` | `show_then(build_main_window, duration_ms=2000)`；时改 `duration_ms`，字改 `SLOGAN` |
| 手机 | `SplashActivity.kt` | 改 `SPLASH_MS`（默认 2000L）；字在 `res/values/strings.xml` 的 `splash_slogan` |

两端用同一套坐标的同一只工具箱，颜色、间距一一对得上；启动页不读任何图片文件。

## 应用图标（纯代码，仓库里没有位图）

全项目一个图标：深蓝圆角底 + 一只摆在地上的红色铁皮工具箱（黑提手、中央银色锁扣、两侧扣具）。

| 端 | 怎么用 |
| --- | --- |
| 手机 | 直接编译：`drawable/ic_launcher_foreground.xml`（VectorDrawable）+ `mipmap-anydpi-v26/ic_launcher.xml`（自适应图标，Android 8.0+），任意分辨率不模糊 |
| 电脑 | 打包前跑 `python3 icons/make_icon.py --deploy`（需 `pip install pillow`），生成 `pc/assets/icon/SmartToolbox.ico`（16→256 六档）和 PNG |

生成物（`icons/out/`、`*.ico`、mipmap png）算构建中间物，在 `.gitignore` 里，不进库。

## 目录结构（打包分支）

```
build-pc/
└── packages/pc/        电脑端打包产物

build-mobile/
└── packages/mobile/    手机端打包产物
```

## 约定

- 打包产物只放打包分支，不进 `main`，避免仓库体积变大、克隆变慢。
- 每次发版在对应打包分支打 tag：`pc-v1.0.0`、`mobile-v1.0.0`。
