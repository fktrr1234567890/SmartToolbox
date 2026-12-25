# 电脑端 / PC

智能工具箱电脑端源码目录。

- 技术栈：待定
- 打包产物：请到 `build-pc` 分支的 `packages/pc/` 目录取

## 应用图标

图标不在仓库里存位图，打包前生成：

```bash
pip install pillow
python3 icons/make_icon.py --deploy
```

跑完会得到：

| 文件 | 用途 |
| --- | --- |
| `pc/assets/icon/SmartToolbox.ico` | Windows exe 图标 / 快捷方式 / 任务栏（内含 16、32、48、64、128、256 六档） |
| `pc/assets/icon/SmartToolbox-256.png` | 窗口标题栏、关于页 |
| `pc/assets/icon/SmartToolbox-512.png` | 安装程序、宣传图 |

打包时把图标指向 `.ico`，例如 PyInstaller：

```bash
pyinstaller --onefile --icon pc/assets/icon/SmartToolbox.ico main.py
```

也可以直接把 `icons/icon-source.svg` 里的图形抄进你的窗口库（Tkinter / Qt 都支持从矢量或 png 加载）。
