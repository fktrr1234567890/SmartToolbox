# 电脑端 / PC

智能工具箱电脑端源码目录（Python + tkinter，零第三方依赖）。

- 启动页：`splash.py`，约 2 秒，图标 + 「让功能变为免费」
- 入口示例：`main.py`
- 打包产物：请到 `build-pc` 分支的 `packages/pc/` 目录取

## 启动页怎么用

```python
from splash import show_then
from main import build_main_window

show_then(build_main_window, duration_ms=2000)   # 2 秒后自动进主界面
```

- `duration_ms`：停留时长，默认 2000
- `SLOGAN`：那行字，改 `splash.py` 顶部常量
- 主界面就是 `build_main_window(root)`，root 直接拿来用，不要再 `tk.Tk()`
- 图标、卡片、字体全部画布现画，不读图片，也不需要 Pillow

直接跑：`python3 main.py`

## 应用图标（打 exe 用）

```bash
pip install pillow
python3 icons/make_icon.py --deploy
```

生成 `pc/assets/icon/SmartToolbox.ico`（16/32/48/64/128/256 六档）和 PNG，然后：

```bash
pyinstaller --onefile --icon pc/assets/icon/SmartToolbox.ico main.py
```
