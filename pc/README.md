# 电脑端 / PC

智能工具箱电脑端源码目录（Python + tkinter，零第三方依赖）。

- 启动页：`splash.py`，约 2 秒，图标 + 「让功能变为免费」
- 权限页：`permissions.py`，首进扫描五项权限，缺哪项跳哪个系统设置页
- 入口示例：`main.py`
- 打包产物：请到 `build-pc` 分支的 `packages/pc/` 目录取

## 启动页怎么用

```python
from splash import show_then
from main import start

show_then(start, duration_ms=2000)   # 2 秒 → 权限扫描 → 主界面
```

- `duration_ms`：停留时长，默认 2000
- `SLOGAN`：那行字，改 `splash.py` 顶部常量
- 主界面就是 `build_main_window(root)`，root 直接拿来用，不要再 `tk.Tk()`
- `start(root)` 里接的是权限页：都齐了直接进主界面，缺什么才出权限页
- 图标、卡片、字体全部画布现画，不读图片，也不需要 Pillow

## 权限页怎么用

```python
from permissions import gate

def start(root):
    gate(root, build_main_window)   # 都齐了直接进主界面，缺什么出权限页
```

- `scan()` 返回五项权限的当前状态（`ok` / `deny` / `unknown` / `na`）
- 状态来源：注册表 `HKCU\...\CapabilityAccessManager\ConsentStore` 的 location / microphone，以及 `PushNotifications` 的 ToastEnabled
- 点「去设置」是 `os.startfile("ms-settings:...")`，打开 Windows 自己的开关页，不是自制弹窗
- 从设置回来窗口重新拿到焦点会自动重扫
- 非 Windows 只展示，不假装能改系统权限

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
