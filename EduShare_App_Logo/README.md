# EduShare Logo v2

本版本针对 Android Adaptive Icon 调整了前景图比例：图形缩小至原来的 78%，居中显示，以增加系统蒙版裁切时的安全留白。

- 品牌色：#FF244F
- 前景线条：#FFFFFF
- `master/edushare-logo.svg`：完整品牌图标 SVG 母版
- `android/app/src/main/res/drawable/ic_launcher_foreground.xml`：Android 原生前景矢量图
- `android/app/src/main/res/drawable/ic_launcher_background.xml`：品牌红背景
- `android/app/src/main/res/mipmap-anydpi-v26/`：Adaptive Icon 配置
- `web/`：PNG 导出文件

## 接入
将 `android/app/src/main/res/` 合并到 Android 项目的 `app/src/main/res/`。
Manifest:
`android:icon="@mipmap/ic_launcher"`
`android:roundIcon="@mipmap/ic_launcher_round"`

合并后卸载旧 App 再重新安装，或清除桌面启动器缓存/重新添加图标，避免桌面仍显示旧图标缓存。
