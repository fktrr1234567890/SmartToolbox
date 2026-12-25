# 图标 / Icons

智能工具箱只有一个应用图标：深蓝圆角底 + 一只摆在地上的红色铁皮工具箱（黑色提手、中央银色锁扣、左右两只扣具）。纯手绘矢量，没用表情包、没用外部素材。

`icon-source.svg` 是唯一的源文件，1024×1024 视口，浏览器直接打开就能看。改形状、改配色只改它，然后从它导出下面这些 PNG / ICO。

## 导出的尺寸

| 尺寸 | 用在哪 |
| --- | --- |
| 1024 | 母版，其它尺寸都从它缩 |
| 512 | 电脑端安装器 / 宣传图、安卓 playstore 图 |
| 256 | Windows exe 最大档、关于页 |
| 192 / 144 / 96 / 72 / 48 | 安卓 mipmap xxxhdpi / xxhdpi / xhdpi / hdpi / mdpi |
| 64 / 48 / 32 / 24 / 16 | Windows ico 各档、任务栏小图标 |

## 落位

- 电脑端：`pc/assets/icon/SmartToolbox.ico`、`SmartToolbox-256.png`、`SmartToolbox-512.png`
- 手机端：`mobile/assets/icon/mipmap-*/ic_launcher.png`、`ic_launcher-playstore.png`
