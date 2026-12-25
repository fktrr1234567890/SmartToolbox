# 智能工具箱 · Smart Toolbox

一个仓库放两端：电脑端（pc）与手机端（mobile）。启动都先过一张约 2 秒的启动页：应用图标 + 「让功能变为免费」，接着过一遍权限，然后进主界面。主界面是四个板块 + 底部毛玻璃栏，只有第一个板块能拉出侧边抽屉。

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
│   ├── permissions.py        权限页（扫五项权限 + 跳真实系统设置）
│   ├── main.py               入口：启动页 2 秒 → 权限 → 主界面
│   └── ui/                   主界面，一个文件管一件事
│       ├── theme.py          颜色 / 尺寸（跟手机端 UiTheme.kt 对应）
│       ├── render.py         把整页画成图（毛玻璃、按钮网格、抽屉）
│       └── shell.py          Tk 外壳：贴图、点选、切板块、开合抽屉
└── mobile/                   安卓工程（Gradle + Kotlin，能直接出 apk）
    ├── settings.gradle.kts     工程入口，include(":app")
    ├── build.gradle.kts        插件版本（AGP 8.5.2 / Kotlin 1.9.24）
    ├── gradle.properties
    └── app/
        ├── build.gradle.kts    包名、SDK 版本、签名都在这里
        ├── proguard-rules.pro
        └── src/main/
            ├── AndroidManifest.xml   启动页当桌面入口
            ├── java/com/smarttoolbox/app/
            │   ├── SplashActivity.kt       2 秒启动页
            │   ├── PermissionActivity.kt   权限页：扫描 + 要权限
            │   ├── MainActivity.kt         主界面外壳：切板块 + 开抽屉
            │   ├── ui/                     界面零件，一个文件一个控件
            │   │   ├── UiTheme.kt          颜色 / 尺寸 / 画法
            │   │   ├── BlurKit.kt          毛玻璃模糊（纯自算，无依赖）
            │   │   ├── NotDoneButton.kt    写「未完成」的占位按钮
            │   │   ├── FrostedBar.kt       底部毛玻璃栏 + 四个板块
            │   │   └── SideDrawer.kt       左侧抽屉（遮罩 + 面板）
            │   └── page/                   四个板块，一页一个文件
            │       ├── BasePage.kt         页面骨架：标题 + 按钮网格
            │       ├── HomePage.kt         板块一（唯一带抽屉入口）
            │       ├── ToolsPage.kt        板块二
            │       ├── HistoryPage.kt      板块三
            │       └── MinePage.kt         板块四
            └── res/
                ├── drawable/ic_launcher_foreground.xml   矢量工具箱（纯 path）
                ├── mipmap-anydpi-v26/ic_launcher.xml     自适应图标（8.0+）
                ├── mipmap-anydpi/ic_launcher.xml         低版本兜底（矢量叠图）
                ├── layout/activity_splash.xml            启动页布局
                ├── layout/activity_permission.xml        权限页布局
                ├── layout/item_permission.xml            权限页每一行
                └── values/styles.xml                     SplashTheme 主题
```

## 启动页（约 2 秒）

进入应用先显示：深蓝底 + 应用图标卡片 + 下面一行字「让功能变为免费」，停了约 2000ms 后自动进权限页，图标和字带淡入。

| 端 | 文件 | 怎么调 |
| --- | --- | --- |
| 电脑 | `pc/splash.py` | `show_then(start, duration_ms=2000)`；时长改 `duration_ms`，字改 `SLOGAN` |
| 手机 | `SplashActivity.kt` | 改 `SPLASH_MS`（默认 2000L）；字在 `res/values/strings.xml` 的 `splash_slogan` |

两端用同一套坐标的同一只工具箱，颜色、间距一一对得上；启动页不读任何图片文件。

## 权限（首次进入先扫一遍）

顺序是：启动页 2 秒 → 权限页 → 主界面。权限页先扫一遍当前系统到底给了哪些，缺哪项才要哪项；全都齐了这页一闪而过，直接进主界面。

| 权限 | 手机端（Android） | 电脑端（Windows） |
| --- | --- | --- |
| 存储 | 13+ 申请三个媒体权限；11~12 跳「所有文件访问」设置页；更早申请读写存储 | 无系统级开关，直接读写用户目录（标记为无需授权） |
| 位置信息 | 系统定位弹窗；权限给了但定位开关关着就跳 `ACTION_LOCATION_SOURCE_SETTINGS` | 读注册表 ConsentStore 的 location，跳 `ms-settings:privacy-location` |
| 麦克风 | 系统录音弹窗 | 读 ConsentStore 的 microphone，跳 `ms-settings:privacy-microphone` |
| 悬浮窗 | 跳 `ACTION_MANAGE_OVERLAY_PERMISSION`（本应用那一页） | 桌面端靠窗口置顶，不需要系统授权 |
| 消息 | 13+ 先弹通知权限，再跳通知开关页 | 读 `PushNotifications` 的 ToastEnabled，跳 `ms-settings:notifications` |

要点：

- 都是系统自己的授权弹窗／设置页，没有自制对话框冒充。
- 跳出去回来会自动重扫（安卓在 `onResume` / `onActivityResult`，电脑端在窗口重新获得焦点时）。
- 每一行都有「去设置」，「一键开启」会按顺序逐项弹，中途退出不会卡死。
- 「消息」这里做的是通知/消息提醒权限；若要读取短信（`READ_SMS`），把 `PermissionActivity.items()` 里那一项换掉即可，流程不用动。

## 主界面（四个板块 + 底部毛玻璃栏 + 侧边抽屉）

进主界面后看到的就是这套：

| 设计点 | 实际做法 |
| --- | --- |
| 底部毛玻璃 | 把身后的内容截一张小图模糊掉，再叠一层半透明白 + 上沿高光，栏是浮起来的圆角块，不是一条实色 |
| 四个板块 | 首页 / 工具 / 记录 / 我的，选中的那个有一块主题红药丸 |
| 抽屉入口 | **只有第一个板块（首页）** 左上角有三道杠；二、三、四没有入口，也不会滑出 |
| 按钮文字 | 所有按钮上写的字统一是「未完成」，功能接上后把 `label` 换掉就行 |
| 配色 | 深蓝底 `#0E1422` + 主题红 `#C8332B`，两端同一套色值 |
| 代码分文件 | 一个文件一个东西：主题、模糊、按钮、底栏、抽屉、页面骨架、四个板块页、外壳 |

| 端 | 文件 | 作用 |
| --- | --- | --- |
| 手机 | `ui/UiTheme.kt` | 颜色 / 尺寸 / 画字画圆角，改色只改这里 |
| 手机 | `ui/BlurKit.kt` | 缩小 + 两遍方框模糊，不用 RenderEffect（老系统和软件画布用不了） |
| 手机 | `ui/NotDoneButton.kt` | 占位按钮：深色卡片 + 左侧红竖条 + 居中「未完成」+ 右侧小箭头 |
| 手机 | `ui/FrostedBar.kt` | 底部毛玻璃栏 + 四个板块 + 自绘图标（房子 / 四格 / 时钟 / 人像） |
| 手机 | `ui/SideDrawer.kt` | 抽屉：遮罩 + 从左滑入的面板，条目也写「未完成」 |
| 手机 | `page/BasePage.kt` | 页面骨架：标题 + 说明 + 小标题 + 按钮网格（窄屏 2 列） |
| 手机 | `page/Home* Tools* History* Mine*` | 四个板块各自一个文件，只描述自己 |
| 手机 | `MainActivity.kt` | 外壳：内容铺满、底栏浮在上面、切页后重新截模糊底图、返回键关抽屉 |
| 电脑 | `ui/theme.py` | 跟 Kotlin 一一对应的色值 / 尺寸 / 字体候选 |
| 电脑 | `ui/render.py` | 用 PIL 按同一套 dp 几何画整页（真 GaussianBlur + 白色蒙版 + 抽屉位移） |
| 电脑 | `ui/shell.py` | Tk 外壳：图片贴 Canvas、点击命中、切板块、抽屉动画（Esc 关） |

电脑端窗口默认 860×700（density 1.4，宽屏按钮排三列）。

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

## 编译 / 运行

手机端出包：

```bash
cd mobile
gradle assembleDebug     # app/build/outputs/apk/debug/app-debug.apk
gradle assembleRelease   # app/build/outputs/apk/release/app-release.apk
```

需要 JDK 17 + Android SDK（platform 34、build-tools 34.0.0）。推 `main` 时 `.github/workflows/android-build.yml` 会自动编一遍；打 `mobile-v*` 的 tag 会再把 apk 发成 Release 并同步进 `build-mobile` 分支的 `packages/mobile/`。

电脑端不用编：

```bash
pip install pillow      # 主界面用 PIL 画图（启动页和权限页本身不需要）
python3 pc/main.py
```

要 exe 就 `pyinstaller --onefile --icon pc/assets/icon/SmartToolbox.ico pc/main.py`（记得带上 `ui` 这个包）。

## 约定

- 打包产物只放打包分支，不进 `main`，避免仓库体积变大、克隆变慢。
- 每次发版在对应打包分支打 tag：`pc-v1.0.0`、`mobile-v1.0.0`。
