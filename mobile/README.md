# 手机端 / Mobile

智能工具箱手机端源码目录。

- 技术栈：待定
- 打包产物：请到 `build-mobile` 分支的 `packages/mobile/` 目录取

## 应用图标（矢量，不用位图）

| 文件 | 作用 |
| --- | --- |
| `app/src/main/res/drawable/ic_launcher_foreground.xml` | 工具箱前景，纯 VectorDrawable（path 拼的，无 png） |
| `app/src/main/res/drawable/ic_launcher_background.xml` | 深蓝竖向渐变底 |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | 自适应图标，前景 + 背景叠起来 |
| `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml` | 圆形桌面同款 |

`AndroidManifest.xml` 里写 `android:icon="@mipmap/ic_launcher"`，Android 8.0+ 直接生效，不依赖任何位图。

Android 7 及以下需要位图兜底：

```bash
python3 icons/make_icon.py --deploy
```

会自动生成 `mobile/assets/icon/mipmap-mdpi…xxxhdpi/ic_launcher.png`（48/72/96/144/192），拷进 `app/src/main/res/` 即可。
