# Android 虚拟定位开发工程

基于 [ZCShou/GoGoGo](https://github.com/ZCShou/GoGoGo) 的个人开发工程，使用 VS Code 编辑、Git 管理版本。保留上游源码、资源和构建依赖，按需求逐步开发。

## 当前代码

- 地图选点、地点搜索和经纬度输入。
- 模拟定位服务、悬浮摇杆和移动速度设置。
- 位置历史、设置、首次使用引导及所需界面资源。
- 尚未在本机完成编译和手机验证；预设路线自动移动是后续需求，不视为现有已验收功能。

## 目录

| 路径 | 用途 |
| --- | --- |
| `app/src/main/java/com/zcshou/service/` | 模拟定位服务 |
| `app/src/main/java/com/zcshou/joystick/` | 悬浮摇杆和方向控制 |
| `app/src/main/java/com/zcshou/gogogo/` | 地图、主界面和设置 |
| `app/src/main/java/com/zcshou/database/` | 历史记录 |
| `app/src/main/java/com/zcshou/utils/` | 坐标转换等工具 |
| `app/src/main/res/` | 界面布局、图标和文案 |
| `app/libs/` | 百度地图 JAR 和 ARM64 原生库，运行必需 |
| `gradle/`、`gradlew.bat` | 固定版本的 Gradle 构建工具 |

## 构建条件

以仓库配置为准：JDK 17、Gradle Wrapper 8.13、Android SDK Platform 32、Build Tools 36.0.0；NDK 配置为 26.2.11394342。当前应用设置为 `minSdkVersion 27`、`targetSdkVersion 32`，只包含 ARM64 原生库。实际设备兼容性需要实测。

根目录的 `local.properties` 保存本机 SDK 路径以及 `MAPS_API_KEY`、`MAPS_SAFE_CODE`，不提交到 Git。地图配置需要与实际包名、签名匹配。

环境准备好后，在 VS Code 的 PowerShell 终端运行：

```powershell
.\gradlew.bat assembleDebug
```

连接调试手机后可使用 `installDebug` 安装。现有两个测试是上游示例，不代表定位功能已经得到测试覆盖。`.github/workflows/build-check.yml` 保留为构建检查入口，在个人 GitHub 仓库中仍需配置地图相关 Secrets 并验证运行。

## Git 与来源

- 上游基线提交：`96139eee5e2e174901464d42eeaf67b00f9229f4`。
- `upstream` 指向原作者仓库；`baseline/upstream-96139ee` 保存清理前的基线。
- 当前为浅仓库，只下载了最新提交；源码完整，旧提交历史尚未下载。
- 本地改动按独立功能提交。个人 GitHub 远程仓库尚未关联，推送前须核实目标。
- 保留原项目的 [GPL-3.0 许可证](LICENSE) 和来源信息。
- `keystore/GoGoGo.jks` 是上游已公开且被现有构建引用的签名文件，保留用于复现开发基线；独立发布前需另配个人签名及相应地图配置。

## 协作

用户描述需求，开发助手负责检查现状、实现、验证并报告结果。具体规则见 [AGENTS.md](AGENTS.md)。
