# 图标 / Icons

智能工具箱只有一个应用图标：深蓝圆角底 + 一只摆在地上的红色铁皮工具箱（黑提手、中央银色锁扣、两侧扣具）。全部用文本代码拼，仓库里没有一个位图文件。

| 文件 | 说明 |
| --- | --- |
| `icon-source.svg` | 矢量源文件，1024×1024 视口，浏览器直接打开就能看 |
| `make_icon.py` | 生成脚本（PIL），跑一次出全套 PNG 和 Windows `.ico` |
| `../mobile/app/src/main/res/drawable/ic_launcher_foreground.xml` | 安卓矢量前景，同一套坐标的 VectorDrawable |
| `../mobile/app/src/main/res/drawable/ic_launcher_background.xml` | 安卓图标底（深蓝竖向渐变） |
| `../mobile/app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml` | 自适应图标，把上面两层叠起来 |

## 生成电脑端图标

```bash
pip install pillow
python3 icons/make_icon.py --deploy
```

- 不带 `--deploy`：只在 `icons/out/` 出全套尺寸
- 带 `--deploy`：额外铺到 `pc/assets/icon/`（`SmartToolbox.ico` 含 16/32/48/64/128/256）和 `assets/icon/`

全程离线，不联网、不调任何生成服务。

## 尺寸表

| 尺寸 | 用在哪 |
| --- | --- |
| 1024 | 母版，其它尺寸都从它缩 |
| 512 | 电脑端安装器 / 宣传图、安卓 playstore 图 |
| 256 | Windows exe 最大档、关于页 |
| 192 / 144 / 96 / 72 / 48 | 安卓 mipmap xxxhdpi / xxhdpi / xhdpi / hdpi / mdpi（Android 8 以下兼容用） |
| 64 / 48 / 32 / 24 / 16 | Windows ico 各档、任务栏小图标 |

安卓 8.0 及以上根本不走位图，直接吃 `mipmap-anydpi-v26/ic_launcher.xml`，所以高密度屏也不会模糊。
