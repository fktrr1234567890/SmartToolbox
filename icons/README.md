# 图标 / Icons

智能工具箱只有一个应用图标：深蓝圆角底 + 一只摆在地上的红色铁皮工具箱（黑色提手、中央银色锁扣、左右两只扣具）。纯本地手绘，没用表情包、没用外部素材、不消耗任何生成额度。

| 文件 | 说明 |
| --- | --- |
| `icon-source.svg` | 矢量源文件，1024 视口。改形状、改配色都改这里，浏览器直接打开就能预览 |
| `make_icon.py` | 生成脚本（PIL 手绘同一套造型），跑一次出全套 PNG 和 `.ico` |

## 一键生成

```bash
python3 icons/make_icon.py --deploy
```

- 不带 `--deploy`：只在 `icons/out/` 出全套尺寸
- 带 `--deploy`：额外自动铺到 `assets/icon/`、`pc/assets/icon/`、`mobile/assets/icon/`

依赖：`Pillow`（`pip install pillow`）。全程离线，不联网。

## 尺寸

| 尺寸 | 用在哪 |
| --- | --- |
| 1024 | 母版，其它尺寸都从它缩 |
| 512 | 电脑端安装器 / 商店图、安卓 playstore 图 |
| 256 | Windows exe 最大档、关于页 |
| 192 / 144 / 96 / 72 / 48 | 安卓 mipmap xxxhdpi / xxhdpi / xhdpi / hdpi / mdpi |
| 64 / 48 / 32 / 24 / 16 | Windows ico 各档、任务栏小图标 |
