# 智能工具箱 · Smart Toolbox

一个仓库放两端：电脑端（pc）与手机端（mobile）。启动都先过一张约 2 秒的启动页：应用图标 + 「让功能变为免费」，接着过一遍权限，然后进主界面。主界面是四个板块 + 底部毛玻璃栏，只有第一个板块能拉出侧边抽屉。首页上六个真功能入口，第一个功能 **PC 与手机互联** 已经能用。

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
│   ├── net/                  互联：电脑端这一半
│   │   ├── proto.py          帧格式（4 字节长度 + JSON 头 + 数据）
│   │   ├── server.py         线程服务：发现广播、握手配对、收发文件、投屏、遥控
│   │   ├── convert.py        落地前格式转换（图 / 音 / 视频 → 通用格式）
│   │   ├── screen.py         抓自己屏幕成 JPEG（ImageGrab → scrot → import 三级兜底）
│   │   └── remote.py         代替真人操作鼠标键盘（Windows ctypes / Linux xdotool）
│   └── ui/                   主界面，一个文件管一件事
│       ├── theme.py          颜色 / 尺寸（跟手机端 UiTheme.kt 对应）
│       ├── render.py         把整页画成图（毛玻璃、按钮网格、抽屉）
│       ├── shell.py          Tk 外壳：贴图、点选、切板块、开合抽屉
│       └── link_panel.py     互联面板：绑定 / 传文件 / 投屏 / 遥控 / 记录 五个页签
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
            │   ├── net/                    互联：手机端这一半
            │   │   ├── Proto.kt            帧格式，跟 pc/net/proto.py 一对一
            │   │   ├── Link.kt             连电脑、配对、传文件、发现、遥控、投屏
            │   │   └── Conv.kt             手机上落地前转图片格式
            │   ├── service/
            │   │   ├── RemoteService.kt    无障碍服务：执行电脑发来的点击 / 滑动 / 按键
            │   │   └── ScreenCast.kt       录屏服务：抓屏 → JPEG → 推给电脑
            │   ├── provider/
            │   │   └── FileShareProvider.kt 只读文件出口，收到的文件能被别的应用打开
            │   ├── ui/                     界面零件，一个文件一个控件
            │   │   ├── UiTheme.kt          颜色 / 尺寸 / 画法
            │   │   ├── BlurKit.kt          毛玻璃模糊（纯自算，无依赖）
            │   │   ├── NotDoneButton.kt    写「未完成」的占位按钮
            │   │   ├── FeatureCard.kt      首页真功能卡片（带图标 + 一行说明）
            │   │   ├── FrostedBar.kt       底部毛玻璃栏 + 四个板块
            │   │   └── SideDrawer.kt       左侧抽屉（遮罩 + 面板）
            │   └── page/                   四个板块，一页一个文件
            │       ├── BasePage.kt         页面骨架：标题 + 按钮网格
            │       ├── HomePage.kt         板块一（唯一带抽屉入口，六个真入口）
            │       ├── LinkPage.kt         互联页：绑定 / 传文件 / 投屏 / 遥控 四个页签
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
                ├── xml/remote_service.xml                无障碍服务声明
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
| 按钮文字 | 还没做的功能按钮统一写「未完成」；互联那六个是真入口，接上就换成真名字 |
| 配色 | 深蓝底 `#0E1422` + 主题红 `#C8332B`，两端同一套色值 |
| 代码分文件 | 一个文件一个东西：主题、模糊、按钮、底卡、底栏、抽屉、页面骨架、四个板块页、外壳 |

| 端 | 文件 | 作用 |
| --- | --- | --- |
| 手机 | `ui/UiTheme.kt` | 颜色 / 尺寸 / 画字画圆角，改色只改这里 |
| 手机 | `ui/BlurKit.kt` | 缩小 + 两遍方框模糊，不用 RenderEffect（老系统和软件画布用不了） |
| 手机 | `ui/NotDoneButton.kt` | 占位按钮：深色卡片 + 左侧红竖条 + 居中「未完成」+ 右侧小箭头 |
| 手机 | `ui/FeatureCard.kt` | 首页真功能卡：图标方块 + 名称 + 一行说明，点一下进互联页对应页签 |
| 手机 | `ui/FrostedBar.kt` | 底部毛玻璃栏 + 四个板块 + 自绘图标（房子 / 四格 / 时钟 / 人像） |
| 手机 | `ui/SideDrawer.kt` | 抽屉：遮罩 + 从左滑入的面板 |
| 手机 | `page/BasePage.kt` | 页面骨架：标题 + 说明 + 小标题 + 按钮网格（窄屏 2 列） |
| 手机 | `page/Home* Tools* History* Mine*` | 四个板块各自一个文件，只描述自己 |
| 手机 | `MainActivity.kt` | 外壳：内容铺满、底栏浮在上面、切页后重新截模糊底图、返回键关抽屉 / 关互联页 |
| 电脑 | `ui/theme.py` | 跟 Kotlin 一一对应的色值 / 尺寸 / 字体候选 |
| 电脑 | `ui/render.py` | 用 PIL 按同一套 dp 几何画整页（真 GaussianBlur + 白色蒙版 + 抽屉位移） |
| 电脑 | `ui/shell.py` | Tk 外壳：图片贴 Canvas、点击命中、切板块、抽屉动画（Esc 关） |
| 电脑 | `ui/link_panel.py` | 互联面板：整页 PIL 画好贴上去，五个页签，右上角收起回主窗 |

电脑端窗口默认 860×700（density 1.4，宽屏按钮排三列）。

## PC 与手机互联（第一个真功能）

同一 Wi-Fi 下，手机 → 电脑、电脑 → 手机 都是双向：传文件、投屏、遥控。电脑端入口：主界面首页 → 传文件 / 投屏 / 遥控 / 绑定设备 / 格式转换 / 连接记录，任一个都会打开互联面板并落到对应页签。手机端入口：首页同一个卡片 → 互联页。

### 两种绑定方式

| 方式 | 怎么走 | 适用 |
| --- | --- | --- |
| 六位数配对码 | 电脑面板「绑定」页显示 6 位码；手机「绑定」页填电脑 IP + 这 6 位码，点「配对」。成功后电脑发一个 32 位 token，手机记住，下次自动重连 | 有线 / 跨网段 / 广播看不到也能用 |
| 同一 Wi-Fi 自动发现 | 电脑每 3 秒往 `45790` 广播 `SMARTTOOLBOX|HERE|电脑名|端口|配对码`；手机点「找附近的电脑」发 `SMARTTOOLBOX|WHO`，回包里拿到电脑名、端口、配对码，点一下就连上并自动填码 | 家里 / 办公室同一个路由器，最省事 |

手机同时也会广播自己的名字，所以电脑面板「附近看到的手机」里能看到手机，方向反过来也行。

### 传文件（落地前当场转格式）

电脑 → 手机：电脑面板「传文件」页选文件（或直接拖进来），点发送。发之前先在电脑上转换，所以手机收到的就是常见格式。
手机 → 电脑：手机「传文件」页选文件发送，电脑收到后**先转再落地**，原文件也留着，另存一份转换后的，并在记录里写明「已转为 xxx」。

| 原格式 | 转成 | 用什么 |
| --- | --- | --- |
| webp / heic / bmp / tif / gif / avif | jpg | Pillow（没装 `pillow_heif` 时 HEIC 转不了，就按原格式落地并提示） |
| m4a / aac / amr / ogg / opus / flac / wav / wma | mp3 | ffmpeg |
| mov / mkv / avi / wmv / flv / 3gp / ts / m4v | mp4（H.264 + AAC + faststart） | ffmpeg |
| txt / md / csv / json / doc / pdf / zip / apk … | 原样不动 | — |

收到的文件放在电脑端 `~/SmartToolbox/收到的文件/`（面板上有「打开文件夹」），手机端在应用私有目录 `received/`，通过 `content://com.smarttoolbox.app.share/received/<文件名>` 交给别的应用打开。

### 投屏（双向）

| 方向 | 做法 |
| --- | --- |
| 电脑 → 手机 | 手机端点「看电脑屏幕」：给电脑发 `screen_on`，电脑开始按 8fps 抓屏（宽 ≤900、JPEG 质量 58）往手机推 `frame`，手机在 ImageView 里显示；点「停止」发 `screen_off` |
| 手机 → 电脑 | 手机「投屏」页点「开始投屏」→ 系统录屏授权 → `ScreenCast` 前台服务抓屏（0.6 倍宽、JPEG 55）发 `frame`；电脑面板「投屏」页实时显示，点「停止」让手机收工 |

### 遥控（双向）

| 方向 | 做法 | 需要的授权 |
| --- | --- | --- |
| 手机 → 电脑 | 手机「遥控」页的触控板：单指拖动移动光标，点一下是左键，长按右键，两指上下滑是滚轮，底下还有「返回桌面 / 关窗口 / 输入文字」 | 无（电脑端自己是本机程序） |
| 电脑 → 手机 | 电脑面板「遥控」页先打开「允许遥控」开关，然后在手机画面那块区域点 / 拖，电脑把 `input` 消息发给手机执行 | 手机端**无障碍服务**：面板和手机「遥控」页都有「去开启无障碍」直接跳到系统设置那一页 |

无障碍只做三件事：点、滑（`dispatchGesture`）、返回 / 桌面 / 最近任务（全局动作）。电脑端遥控关掉时一律回 `err`，不会偷偷执行。

### 端口与协议

| 项 | 值 |
| --- | --- |
| 传输端口 | TCP `45789` |
| 发现端口 | UDP `45790` 广播，前缀 `SMARTTOOLBOX` |
| 帧格式 | 4 字节大端头长度 + UTF-8 JSON 头（含 `len`）+ 可选数据段；头最大 64KB，文件按 128KB 分块 |
| 消息类型 | `hello` `hi` `pair` `paired` `err` `file_begin` `file_chunk` `file_ok` `file_send` `list` `files` `screen_on` `screen_off` `frame` `input` `ping` `pong` |
| 握手 | 手机发 `hello{name,token,proto}` → 电脑回 `hi{name,paired,need_code,remote}`；没绑定就发 `pair{code}` → 电脑回 `paired{token,name}` 或 `err`；未配对时除 `hello`/`pair` 外一律回「还没绑定」 |

两端协议代码一一对应：`pc/net/proto.py` ↔ `mobile/net/Proto.kt`，`pc/net/server.py` ↔ `mobile/net/Link.kt`。要加新功能，两端各加一个消息类型就行，别改帧格式。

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
pip install pillow      # 主界面和互联面板用 PIL 画图（启动页和权限页本身不需要）
python3 pc/main.py
```

互联那一半还用到 `ffmpeg`（转音频视频；没有就只留原格式并提示）。要 exe 就 `pyinstaller --onefile --icon pc/assets/icon/SmartToolbox.ico pc/main.py`（记得带上 `ui`、`net` 这两个包）。

## 约定

- 打包产物只放打包分支，不进 `main`，避免仓库体积变大、克隆变慢。
- 每次发版在对应打包分支打 tag：`pc-v1.0.0`、`mobile-v1.0.2`。
- 新功能两端一起加：协议、文案、配色都对得上，不做一端有另一端没有的东西。
