# 手机端 / Mobile

智能工具箱手机端源码目录。

- 技术栈：待定
- 打包产物：请到 `build-mobile` 分支的 `packages/mobile/` 目录取

## 应用图标

| 文件 | 用途 |
| --- | --- |
| `assets/icon/mipmap-mdpi/ic_launcher.png` | 48px，低密度屏 |
| `assets/icon/mipmap-hdpi/ic_launcher.png` | 72px |
| `assets/icon/mipmap-xhdpi/ic_launcher.png` | 96px |
| `assets/icon/mipmap-xxhdpi/ic_launcher.png` | 144px |
| `assets/icon/mipmap-xxxhdpi/ic_launcher.png` | 192px，主流手机实际用的就是这档 |
| `assets/icon/ic_launcher-playstore.png` | 512px，应用商店 / 分享图 |

安卓工程把这几个 `mipmap-*` 目录拷进 `app/src/main/res/`，`@mipmap/ic_launcher` 就能直接引用。

图标丢了或要改配色：回仓库根目录跑 `python3 icons/make_icon.py --deploy` 重新铺一遍。
