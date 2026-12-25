# 电脑端 / PC

智能工具箱电脑端源码目录。

- 技术栈：待定
- 打包产物：请到 `build-pc` 分支的 `packages/pc/` 目录取

## 应用图标

| 文件 | 用途 |
| --- | --- |
| `assets/icon/SmartToolbox.ico` | Windows exe 图标 / 快捷方式 / 任务栏（内含 16、32、48、64、128、256 六档） |
| `assets/icon/SmartToolbox-256.png` | 窗口标题栏、关于页 |
| `assets/icon/SmartToolbox-512.png` | 安装程序、宣传图 |

图标源在仓库根目录 `icons/icon-source.svg`，改完配色 / 形状从它重新导出这三个文件即可。

打包时把图标指向 `.ico`，例如 PyInstaller：`--icon assets/icon/SmartToolbox.ico`。
