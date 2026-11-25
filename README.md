# 身随意动

## [⬇ 下载 Android 安装包（APK）](https://github.com/xiaxia11184-netizen/Creation/releases/latest/download/Creation-dev-arm64.apk)

适用于 Android 8.1 及以上的 ARM64 手机。下载需要登录有此私有仓库访问权限的 GitHub 账号。[查看版本与下载列表](https://github.com/xiaxia11184-netizen/Creation/releases/latest)

下载包可以安装，未配置百度地图密钥。需要使用百度底图或地点搜索时，请参考[源码构建说明](#从源码构建)配置自己的密钥。

<img src="app/src/main/res/drawable-nodpi/app_icon_photo.jpg" alt="身随意动应用图标" width="84">

身随意动是一个 Android 地图与路线回放工具，可在开发设备上设置模拟位置、绘制路线，并观察播放进度。项目基于 [GoGoGo](https://github.com/ZCShou/GoGoGo)，使用 Java 和百度地图 Android SDK。

[快速开始](#快速开始) · [从源码构建](#从源码构建) · [版本说明](CHANGELOG.md) · [界面与验收](UI_DESIGN.md)

## 功能

| 功能 | 能做什么 |
| --- | --- |
| 地图与定位 | 搜索地点、在地图选点、输入经纬度、查看位置历史。蓝色圆点表示真实位置，紫色菱形表示模拟位置。 |
| 路线编辑 | 取点、手绘、撤销、预览及保存。闭环路线可设 1–100 圈。操场识别初版支持清晰、完整的红色跑道。 |
| 路线回放 | 播放自定义路线、示例或最近 10 条历史路径，支持暂停、继续、停止和途中调整速度。橙色表示已走路段，黑色表示未走路段。 |
| 速度设置 | 底部「校园跑」使用固定 6 米／秒。侧栏「自动移动」提供分钟／公里、米／秒和公里／小时设置。 |
| 个性化 | 可选悬浮快捷按钮、自定义桌面快捷图标与名称、切换主题色。 |

## 快速开始

1. 在 Android 8.1 或以上的 ARM64 设备上安装开发版。包名是 `com.zcshou.gogogo.dev`，可与上游版并存。
2. 打开应用并授予定位权限。在「设置 → 定位 → 一键授权」查看进度，按提示打开系统定位并在开发者选项中选择「身随意动开发版」。每次返回应用会重新检查进度。
3. 定点模拟时，在地图选点后点「开始定位」。点底部「校园跑」，选择历史路线或手绘新路线，确认后以 6 米／秒开始回放。
4. 使用「停止定位」结束模拟，或点地图左下角的回转箭头停止模拟并请求新的真实定位。

冷启动时可点开屏画面跳过动画。地图右下角的「真实／虚拟」按钮用于移动视角，上方的小按钮可在普通地图和卫星图之间切换。模拟期间如果系统无法获取真实位置，蓝色圆点显示上次获取的位置，点击标记可查看时间。

悬浮按钮在设置里按需启用。路线进度在定位服务运行期间保留，后台表现取决于系统和设备。平滑变速用于模拟路线播放中的速度变化。

如果点「开始定位」时还缺少权限，应用会打开授权引导。定位弹窗和系统设置中的选项由本人确认，配置完成后返回地图再开始。

授权页可以勾选定位权限和悬浮快捷按钮，再点「一键处理所选项目」。如果悬浮权限已经允许，应用会直接打开自己的快捷按钮开关。如果还没允许，系统确认后返回即启用。开发者选项提供按设备品牌匹配的文字步骤和官方说明。

## 从源码构建

构建环境使用 JDK 17、Android SDK Platform 32、Build Tools 36.0.0 和 Gradle Wrapper 8.13。在项目根目录打开 PowerShell：

```powershell
.\tools\build.ps1 -Tasks @('assembleDebug')
```

默认 APK 输出为 `app/build/outputs/apk/debug/Go_1.12.3_arm64-v8a_debug.apk`。本机已安装开发版时，可在手机开启 USB 调试并授权后覆盖更新：

```powershell
adb install -r .\app\build\outputs\apk\debug\Go_1.12.3_arm64-v8a_debug.apk
```

真机地图需要在本机 `local.properties` 配置有效的 `MAPS_API_KEY`，并在控制台匹配实际应用包名和签名。SDK 路径也可配置在该文件中。仓库中的默认值仅供编译占位，个人密钥和本机配置保存在本地。

## 工程导航

| 路径 | 内容 |
| --- | --- |
| [应用代码](app/src/main/java/com/zcshou) | 地图与界面、后台定位服务、路线引擎、悬浮控制 |
| [Android 资源](app/src/main/res) | 布局、图标、文案、主题 |
| [构建脚本](tools/build.ps1) | Windows 上调用 Gradle Wrapper |
| [额度草坪](quota-widget/README.md) | 同仓库中的独立 Android 小组件项目 |

## 版本与验证

完整开发记录按日期倒序整理，每项可追溯到对应提交。当前 APK 版本名为 `1.12.3-dev`，历史条目以日期和提交号区分。[查看版本说明](CHANGELOG.md)

早期开发版曾在 Android 16／ARM64 设备上验证定点定位、路线回放、暂停继续、短时后台运行、地图和地点搜索。历史验证只覆盖当时构建。最新功能的真机结果以对应版本说明为准。[查看界面与验收步骤](UI_DESIGN.md)

## 许可与来源

项目按 [GPL-3.0](LICENSE) 提供，保留 [ZCShou/GoGoGo](https://github.com/ZCShou/GoGoGo) 的来源和许可证。原始基线为 `baseline/upstream-96139ee`，第三方组件的许可见对应目录。
