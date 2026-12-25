# 手机端打包产物 / Mobile Builds

这个目录只放手机端打好的安装包，不放源码（源码在 `main` 分支的 `mobile/`）。

## 放什么

- 安卓安装包：`SmartToolbox-Mobile-v版本号.apk`
- 签名信息、版本说明：同目录放 `release-notes-v版本号.md`

## 命名与发版

- 文件名带版本号，例：`SmartToolbox-Mobile-v1.0.0.apk`
- 每次发版在本分支打 tag：`mobile-v1.0.0`
- 待后续接上自动构建后，这里由流水线自动上传 apk，不用手动拖文件。
