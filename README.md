# 智能工具箱 · Smart Toolbox

一个仓库放两端：电脑端（pc）与手机端（mobile）。源码在 `main`，打包好的安装包在打包分支，互不干扰。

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
├── pc/          电脑端源码
└── mobile/      手机端源码
```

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
- 打包产物后续直接转成可安装应用：手机端 apk 安装使用，电脑端 exe 安装包使用。
