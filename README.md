# Android 虚拟定位开发工程

基于 [ZCShou/GoGoGo](https://github.com/ZCShou/GoGoGo) 的个人开发工程，使用 VS Code 编辑、Git 管理版本。保留上游源码、资源和构建依赖，按需求逐步开发。

## 当前代码

- 地图选点、地点搜索和经纬度输入。
- 模拟定位服务、悬浮摇杆和移动速度设置。
- 位置历史、设置、首次使用引导及所需界面资源。
- 预设路线自动移动：依次经过轨迹点、匀速前进，支持暂停、继续、停止和进度显示。
- 已完成 Debug APK 编译、本地单元测试，以及一台 Android 16 / ARM64 真机上的路线定位、地图显示和地点搜索验证。

## 自动移动

先在地图上选择位置并启动模拟定位，再打开右上角菜单中的“自动移动”。当前提供临时示例：从当前模拟位置出发，向东、北、西各走约 40 米，再返回起点，默认速度 1.2 米/秒，总长约 160 米。

- 暂停、停止和到达终点后保持当前位置，报告速度为 0；停止后可重新开始示例路线。
- 自动移动期间隐藏并暂停摇杆，避免同时改变坐标；结束后恢复摇杆。关闭控制面板或把应用放到后台不会主动停止路线。
- 手动传送或停止模拟定位会结束路线。路线只保存在内存中，服务或进程退出后不自动续跑；锁屏及后台运行的实际效果需要真机验证。
- 轨迹预定方式留到下一步，本版不包含路线编辑、导入、道路规划或自动循环。

后续接入点为 `ServiceGo.ServiceGoBinder.startRoute(List<RoutePoint>, double)`：所有调用在主线程执行，坐标使用 WGS84，速度单位为米/秒；`RoutePoint` 的参数顺序为纬度、经度、海拔。地图 BD09 坐标需要先转换。路线从首点开始，未来输入模块需要明确衔接当前位置的方式。`RoutePlayer` 独立于 Android，按实际经过时间沿相邻点间的球面短路径推进，不依赖地图服务计算路线。

## 目录

| 路径 | 用途 |
| --- | --- |
| `app/src/main/java/com/zcshou/service/` | 模拟定位服务 |
| `app/src/main/java/com/zcshou/route/` | 轨迹点、路线播放引擎和临时示例 |
| `app/src/main/java/com/zcshou/joystick/` | 悬浮摇杆和方向控制 |
| `app/src/main/java/com/zcshou/gogogo/` | 地图、主界面和设置 |
| `app/src/main/java/com/zcshou/database/` | 历史记录 |
| `app/src/main/java/com/zcshou/utils/` | 坐标转换等工具 |
| `app/src/main/res/` | 界面布局、图标和文案 |
| `app/libs/` | 百度地图 JAR 和 ARM64 原生库，运行必需 |
| `gradle/`、`gradlew.bat` | 固定版本的 Gradle 构建工具 |

## 构建条件

已在本机安装并使用 JDK 17、Gradle 8.13、Android SDK Platform 32、Build Tools 36.0.0 和 ADB。JDK、SDK 路径记录在用户环境变量 `JAVA_HOME`、`ANDROID_HOME` 和未跟踪的 `local.properties` 中。NDK 配置为 26.2.11394342，但本次 Debug 构建未安装 NDK，直接打包现有原生库。应用设置为 `minSdkVersion 27`、`targetSdkVersion 32`，只包含 ARM64 原生库。实际设备兼容性需要实测。

根目录的 `local.properties` 保存本机 SDK 路径以及 `MAPS_API_KEY`、`MAPS_SAFE_CODE`，不提交到 Git。地图配置需要与实际包名、签名匹配。`maps.defaults.properties` 中的 `UNCONFIGURED` 仅供无密钥时编译，不能用于真实地图鉴权；真机地图测试前必须填入有效配置。

本机已配置个人学习测试用 Android 应用 AK，绑定 `com.zcshou.gogogo.dev` 和当前签名，未购买付费套餐。当前历史地址解析通过 Android SDK 完成，沿用同一个 AK；`MAPS_SAFE_CODE` 仅保留为旧配置，不再用于网页地址解析。更换包名或签名时需要调整控制台授权；在其他电脑构建时需自行配置本机密钥。

VS Code 按 Ctrl+Shift+B 可执行测试和 Debug 构建，也可在 PowerShell 终端运行：

```powershell
.\tools\build.ps1
```

脚本读取用户环境变量和当前 Windows 系统代理，调用 Gradle Wrapper。APK 输出为 `app/build/outputs/apk/debug/Go_1.12.3_arm64-v8a_debug.apk`。连接调试手机后可通过 Gradle 的 `installDebug` 安装。

Debug 安装包使用独立包名 `com.zcshou.gogogo.dev`、名称“影梭开发版”和 `-dev` 版本后缀，可与原版并存。首次启动不自动检查上游更新。调试版地图密钥需要匹配这个包名及调试签名。

`testDebugUnitTest` 和 `assembleDebug` 均通过：12 项路线测试覆盖匀速推进、转弯、多段跨越、暂停继续、停止、到站、重复点、时间精度、跨日期变更线、参数校验及路线重启，另有 1 项上游示例测试。测试报告位于 `app/build/reports/tests/testDebugUnitTest/index.html`。

2026-11-15 真机验证（Android 16 / API 36，ARM64）：独立安装开发版并授予模拟定位、定位和悬浮窗权限，通过界面启动约 160 米示例路线；以 Android `dumpsys location` 的当前 GPS / network 模拟结果及界面交叉验证。确认匀速移动、东/北/西/南转向、暂停后保持坐标与零速度、继续、短时切到桌面仍继续运行、完成后回到起点并零速度、中途停止后保持坐标，以及停止整个模拟服务后 GPS / network 提供器移除模拟状态。原版应用保留，测试结束后已停止开发版模拟定位。长期锁屏运行及特定第三方应用兼容性尚未验证。

同日补充密钥后的真机验证：底图正常加载；搜索 `Beijing` 返回地点，选择北京市后地图移动到对应位置；长按地图可解析地址，保存后在历史记录中出现正确地址。原来的网页地址解析接口返回 240（服务被禁用），因此改用已开通的 Android SDK 接口。历史坐标先保存，成功查询到地址后仅更新该记录名称；失败时保留原名称，页面销毁时清理未完成的查询。13 项本地单元测试及 Debug APK 构建通过。

设备端包名检查测试也已通过（1 项）：测试 APK 编译后，通过 `adb shell am instrument -w com.zcshou.gogogo.dev.test/androidx.test.runner.AndroidJUnitRunner` 直接执行。Gradle 的 `connectedDebugAndroidTest` 入口在本机无法启动 UTP gRPC 监听服务，未通过该入口运行；这项包名测试不替代上面的路线功能实测。测试用 APK 已从手机移除，开发版本身保留。

`.github/workflows/build-check.yml` 保留为构建检查入口，个人 GitHub 仓库中的运行尚未验证。

## Git 与来源

- 上游基线提交：`96139eee5e2e174901464d42eeaf67b00f9229f4`。
- `upstream` 指向原作者仓库；`baseline/upstream-96139ee` 保存清理前的基线。
- 当前为浅仓库，只下载了最新提交；源码完整，旧提交历史尚未下载。
- 本地改动按独立功能提交。个人 GitHub 远程仓库尚未关联，推送前须核实目标。
- 保留原项目的 [GPL-3.0 许可证](LICENSE) 和来源信息。
- `keystore/GoGoGo.jks` 是上游已公开且被现有构建引用的签名文件，保留用于复现开发基线；独立发布前需另配个人签名及相应地图配置。

## 协作

用户描述需求，开发助手负责检查现状、实现、验证并报告结果。具体规则见 [AGENTS.md](AGENTS.md)。
