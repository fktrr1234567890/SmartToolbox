# 电脑端 / PC

智能工具箱电脑端源码目录（Python + tkinter）。启动页和权限页零第三方依赖；主界面用 Pillow 画图，需要 `pip install pillow`。

- 启动页：`splash.py`，约 2 秒，图标 + 「让功能变为免费」
- 权限页：`permissions.py`，首进扫描五项权限，缺哪项跳哪个系统设置页
- 主界面：`ui/` 目录（主题 / 画图 / 外壳），入口 `main.py`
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
- 启动页的图标、卡片、字体全部画布现画，不读图片，也不需要 Pillow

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

## 主界面（四个板块 + 底部毛玻璃栏 + 侧边抽屉）

组件分开写，一个文件管一件事；界面是 `render.py` 画成整图，`shell.py` 负责贴图与点击。

| 文件 | 作用 |
| --- | --- |
| `ui/theme.py` | 颜色 / 尺寸 / 字体候选，跟手机端 `UiTheme.kt` 一一对应 |
| `ui/render.py` | 按 dp 几何画整页：标题、按钮网格、毛玻璃底栏、抽屉（带位移参数） |
| `ui/shell.py` | Tk 外壳：贴图、点击命中、切板块、抽屉动画（Esc 关）、窗口尺寸防抖 |

约定：

- 底部栏是浮起来的圆角毛玻璃：对身后内容做真的 GaussianBlur，再叠白色蒙版 + 上沿高光
- 四个板块：首页 / 工具 / 记录 / 我的；选中项有主题红药丸
- **只有首页**左上角有三道杠能拉出抽屉，其余三个板块没入口（逻辑里也卡了 `page != 0`）
- 所有按钮文字固定「未完成」，改文字就改 `render.py` 里那个常量
- 点占位按钮只闪一下红边，不假装能进功能
- 窗口默认 860×700（density 1.4，宽屏 3 列按钮）；拖大小会重新排版，抽屉行数会按高度自动减少

直接跑：`pip install pillow && python3 main.py`

## 应用图标（打 exe 用）

```bash
pip install pillow
python3 icons/make_icon.py --deploy
```

生成 `pc/assets/icon/SmartToolbox.ico`（16/32/48/64/128/256 六档）和 PNG，然后：

```bash
pyinstaller --onefile --icon pc/assets/icon/SmartToolbox.ico main.py
```

打包时记得把 `ui/` 包一起带上（`--add-data` 或者用 spec 文件）。
