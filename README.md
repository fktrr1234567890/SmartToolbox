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
├── icons/                    图标：一份矢量源 + 生成脚本，全是文本
│   ├── icon-source.svg       矢量源文件（浏览器可直接打开预览）
│   └── make_icon.py          生成 PC 的 .ico / 各尺寸 PNG
├── pc/                       电脑端源码（图标打包时用脚本生成）
└── mobile/                   手机端源码
    └── app/src/main/res/
        ├── drawable/ic_launcher_foreground.xml   矢量工具箱（纯 path）
        └── mipmap-anydpi-v26/ic_launcher.xml     自适应图标
```

## 应用图标（纯代码，仓库里没有位图）

全项目一个图标：深蓝圆角底 + 一只摆在地上的红色铁皮工具箱（黑提手、中央银色锁扣、两侧扣具）。全部用文本代码画，没用表情包、没用素材图。

| 端 | 怎么用 |
| --- | --- |
| 手机 | 直接编译：`drawable/ic_launcher_foreground.xml`（VectorDrawable）+ `mipmap-anydpi-v26/ic_launcher.xml`（自适应图标，Android 8.0+）。不靠 png，任意分辨率不模糊 |
| 电脑 | 打包前跑一次 `python3 icons/make_icon.py --deploy`（需 `pip install pillow`），自动生成 `pc/assets/icon/SmartToolbox.ico`（16→256 六档）和 PNG |

- 改形状 / 改颜色：改 `icons/icon-source.svg` 和 `ic_launcher_foreground.xml` 两处（同一套坐标，1024 视口）
- 生成物（`icons/out/`、`*.ico`、mipmap png）算构建中间物，已在 `.gitignore` 里，不进库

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
