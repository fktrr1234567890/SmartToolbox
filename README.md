# 智能工具箱 · Smart Toolbox

一个仓库放两端：电脑端（pc）与手机端（mobile）。源码在 `main`，打包好的安装包在打包分支，互不干扰。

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
├── icons/icon-source.svg   两端共用的图标源文件（矢量，浏览器可直开）
├── pc/                     电脑端源码 + assets/icon（.ico / png）
└── mobile/                 手机端源码 + assets/icon（mipmap 五档 + 512）
```

## 目录结构（打包分支）

```
build-pc/
└── packages/pc/        电脑端打包产物

build-mobile/
└── packages/mobile/    手机端打包产物
```

## 应用图标

全项目只有一个图标：深蓝圆角底 + 一只摆在地上的红色铁皮工具箱（黑提手、中央银色锁扣、两侧扣具）。没有用表情包，也没有外部素材。

- 源文件：`icons/icon-source.svg`，改形状 / 改配色都改这里，浏览器直接打开就能预览
- 各尺寸 PNG 和 `.ico` 都从它导出，导出后放这两个位置：
  - 电脑端：`pc/assets/icon/SmartToolbox.ico`（含 16→256 六档）、`SmartToolbox-256.png`、`SmartToolbox-512.png`
  - 手机端：`mobile/assets/icon/mipmap-mdpi|hdpi|xhdpi|xxhdpi|xxxhdpi/ic_launcher.png`（48/72/96/144/192）、`ic_launcher-playstore.png`（512）

## 约定

- 打包产物只放打包分支，不进 `main`，避免仓库体积变大、克隆变慢。
- 每次发版在对应打包分支打 tag：`pc-v1.0.0`、`mobile-v1.0.0`。
- 打包产物后续直接转成可安装应用：手机端 apk 安装使用，电脑端 exe 安装包使用。
