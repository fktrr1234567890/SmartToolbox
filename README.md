# 智能工具箱 · SmartToolbox

手机 + 电脑两端一套的实用工具箱。电脑端 Python + tkinter（界面用 PIL 画），手机端 Android 原生 Kotlin。

> 标语：**让功能变为免费**

## 两端版本（照两个源仓库对齐）

| 端 | 版本 | 对照仓库 |
| --- | --- | --- |
| 手机端（`mobile/`） | `0.1.0`（versionCode 1） | `Sound-for-you-Mobile` |
| 电脑端（`pc/`） | `0.1.0` | `Sound-for-you-PC` |

两边用同一套主题：深蓝底 `#0E1422` + 主题红 `#C8332B`，颜色只在 `pc/ui/theme.py` 和 `mobile/.../ui/UiTheme.kt` 里定，改一处两端一起变。

## 目录

```
pc/                 电脑端
  main.py           入口（启动页 → 首次权限 → 主界面）
  ui/render.py      主界面（首页单卡 + 底部毛玻璃栏 + 侧边抽屉）
  ui/shell.py       外壳：切板块、开抽屉、打开面板 / 音为有你
  ui/link_panel.py  「功能面板」六个页签
  net/              互联协议、服务器、格式转换、超级下载引擎
mobile/             手机端（Android，Kotlin）
  app/src/main/java/com/smarttoolbox/app/
    MainActivity.kt 外壳：四板块 + 毛玻璃栏 + 侧边抽屉
    page/           HomePage / LinkPage / DownloadPage / 其余板块
    net/            Link.kt（绑定、传文件、投屏、遥控）
```

## 功能

### 1. 功能面板（互联）

首页只有一张「功能面板」卡，点开是一个六页签窗口（手机端是对应的整页）：

- **绑定**：六位配对码 / 同一 Wi-Fi UDP 自动发现（`SMARTTOOLBOX` :45790）
- **传文件**：双向传，落盘前当场转成 jpg / mp3 / mp4
- **投屏**：手机投到电脑、电脑投到手机
- **遥控**：手机点哪电脑就点哪，电脑点哪手机就点哪（手机端需无障碍）
- **超级下载**：见下
- **记录**：谁连过、传了什么、失败原因

协议：TCP `45789`；帧 = 4 字节长度 + JSON 头 + payload；文件 128KB 分块；投屏 8fps。

### 2. 超级下载

给个链接，三步走：

1. **检测**：视频页用 yt-dlp 列出清晰度（`720p · mp4 · 约 42MB` 这种），直链先发 HEAD、拿不到大小再补 `Range: bytes=0-0` 读真实大小与文件名；手机端对网页会扫页里能直接下的 mp4 / m3u8。
2. **选一档，先看占用**：同时显示「预计占用」和「磁盘/手机剩余」，空间不够直接标红。
3. **开始下载**：服务器支持分段就 8 线程（电脑）/ 4 线程（手机）抢带宽，失败重试 3 次；否则单线程流式。进度、速度、剩余时间实时刷。

**打不开一定看得见**：探测失败会把原始报错原样弹出来（电脑端自绘遮罩层，手机端原生弹窗），比如 `[Errno -2] Name or service not known`，照着那一行就能定位。

下载目录：电脑 `~/SmartToolbox/下载`；手机 App 私有目录 `下载/`（不用申请存储权限）。

### 3. 音为有你

电脑端在侧边抽屉第一条「音为有你」；手机端首页第三张卡。点一下：装了 `Sound for you` 就拉起它（安卓包名 `com.fky.soundforyou`），没装就打开仓库页。

## 跑起来

电脑端（Python 3.9+）：

```bash
pip install pillow yt-dlp      # yt-dlp 只有视频页探测/下载才用到
python3 pc/main.py
```

安卓端（JDK 17 + Android SDK 34）：

```bash
echo "sdk.dir=/你的/android/sdk" > mobile/local.properties
cd mobile && ./gradlew assembleDebug
# 产物：mobile/app/build/outputs/apk/debug/app-debug.apk
```

> Windows 用户：把 `windows.zip` / `packages/pc/` 里的源拿下来，`python main.py` 即可；第一次进会先过一遍权限页。

## 分支

- `main`：源码
- `build-pc`：电脑端打包产物目录（`packages/pc/`）
- `build-mobile`：手机端打包产物目录（`packages/mobile/`）

## 首次进入

启动页 2 秒（图标 + 让功能变为免费）→ 权限页：扫描存储 / 位置信息 / 麦克风 / 悬浮窗 / 消息，缺哪个就用系统设置弹真的授权框（不是自画弹窗）→ 主界面。

## 已测 / 未测

- 已测：两端编译出包；互联全链路本机自测（错码拒绝、未绑定拒绝、元数据交换、投屏帧、遥控事件）；超级下载直链分片下载 md5 一致、坏链报错弹层。
- 未测：真机联调（本环境无模拟器/真机）；B 站 / YouTube 从本云主机被拦（412/503），只验了错误路径。
