# 额度草坪

独立的 Kotlin Android 应用，提供 2×1 和 3×1 两种桌面小组件。应用包名为 `com.pixelquota.widget`，此版 APK 内置 ARM64 运行组件，面向 Android 8.0 及以上的 ARM64 设备。

## 安装与模拟模式

1. 安装 [Debug APK](app/build/outputs/apk/debug/app-debug.apk)，打开「额度草坪」。
2. 从桌面长按打开小组件列表，添加「额度草坪 2×1」或「额度草坪 3×1」。两个版本可以同时添加并共用额度。Android 12 起会向启动器声明各自的默认格数。旧版本按启动器网格换算。
3. 默认显示真实额度，连接账号并完成首次同步后会显示百分比。上行为 5 小时额度，下行为周额度，点击卡片可打开详情。
4. 如需试用草坪效果，请手动开启模拟数据模式。移动滑块会同时更新预览和桌面，卡片右上角的小蓝标表示模拟。

## 在手机上直接连接 ChatGPT

1. 打开「额度草坪」。如果正在使用模拟数据，先关闭模拟数据模式。如果已经配置 Windows 桥接，点击「改用手机账号」。
2. 点击「连接 ChatGPT 账号」，生成代码后点击「复制代码并打开 OpenAI 验证页」。在官方页面登录与手机 ChatGPT 一致的账号和工作区，然后粘贴代码完成授权。
3. 返回「额度草坪」确认首次同步。添加桌面组件后，应用会在后台定期查询两项智能体额度。手机需要联网。浏览器登录只用于首次授权或重新连接。

内置程序使用 OpenAI Codex App Server 的设备代码登录和额度接口。它在安卓应用私有目录维护自己的登录状态。来源为账号的 5 小时和每周智能体窗口。电脑和 ChatGPT App 的界面都可以关闭。如果后台访问失败，小组件保留上次数据。要移除手机端登录，点「断开手机账号」。

[官方 App Server 登录和额度协议](https://learn.chatgpt.com/docs/app-server#auth-endpoints) · [内置程序和源代码](https://github.com/openai/codex/releases/tag/rust-v0.170.0)

## Windows 桥接方式

电脑需安装 Node.js 22 或以上、OpenSSL 3 和 Codex CLI。通过 Codex CLI 的官方 ChatGPT 登录流程登录。在 PowerShell 进入此目录，然后运行：

```powershell
codex login status
node .\bridge\quota-bridge.mjs --once
Get-NetIPAddress -AddressFamily IPv4 | Select-Object InterfaceAlias,IPAddress
node .\bridge\quota-bridge.mjs --bind 192.168.1.23
```

把示例 IP 换成电脑的 Wi-Fi 或以太网局域网地址。最后一行会生成包含 HTTPS 地址、证书指纹和随机配对密钥的配对码。通过可信渠道将这一行传到手机，在详情关闭模拟模式、粘贴配对码并保存。配对码可授权读取额度，请勿公开。Android 会固定验证该证书，并校验 HTTPS 主机名。

- 手机须能通过同一局域网访问电脑，电脑需要保持开机和桥接程序运行。如 Windows 防火墙询问，只允许专用网络访问所选 TCP 端口（默认 8843），无需路由器公网端口转发。来宾 Wi-Fi 可能阻止设备互访。
- `--port` 可换端口，`--openssl` 可指定 OpenSSL 的可执行文件路径，`--codex` 可指定 Codex 的原生可执行文件路径。Windows 上支持自动发现 npm 安装或可直接执行的 `codex.exe`。
- 若装有 Git for Windows，且 PowerShell 找不到 `openssl`，可在启动桥接的命令后追加 `--openssl "$env:ProgramFiles\Git\usr\bin\openssl.exe"`。
- 同一 IP 重启程序会沿用用户目录下的证书与配对密钥。IP 变更后需要重新配对。若配对码泄露、证书到期或需要轮换，停止程序并重命名 `%LOCALAPPDATA%\PixelQuotaBridge\<电脑IP>`，再运行和配对。桥接程序通过 stdio 使用 CLI 的登录状态，传给手机的只有额度快照与时间戳。
- 每次取样由 `account/rateLimits/read` 返回。只取 `codex` 计量桶，按 300 与 10080 分钟识别窗口，显示 `100 − usedPercent`。缺失窗口显示 `--`。此接口用于 Codex 额度。ChatGPT 聊天消息限额和 API Token 使用量没有并入。CLI 的 `/status` 可用于交叉查看，脚本通过 App Server 的结构化字段读取。

[Codex App Server 额度协议](https://learn.chatgpt.com/docs/app-server#6-rate-limits-chatgpt) · [CLI 命令](https://learn.chatgpt.com/docs/developer-commands?surface=cli)

## 自动同步与离线

配对或添加真实模式组件后发起一次同步，后台随后由 WorkManager 按 15 分钟周期请求调度，省电模式或后台限制可能延迟。删除最后一个组件或开启模拟模式会停止周期同步。网络或上游失败时保留最后一份有效快照，详情显示失败。取样超过 45 分钟或已越过已知的重置时刻时，桌面显示琥珀色小标。重置时刻已到时倒计时切换为 `--`，等待下一份可靠快照。组件只有在可见状态变化或启动器要求重绘时才重发画面。模拟值、配对与真实快照保存在应用私有存储中。

## 构建与验收

使用 JDK 17、Android SDK 36 和 Gradle Wrapper：

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\tools\fetch-phone-runtime.ps1
.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug
node --test .\bridge\quota-bridge.test.mjs
```

APK 位于 `app/build/outputs/apk/debug/app-debug.apk`。如通过 USB 安装，使用 `adb install -r app/build/outputs/apk/debug/app-debug.apk`。

| 真机操作 | 预期结果 |
| --- | --- |
| 在 2×1 中分别调到 0、1、24、25、49、50、74、75、99、100% | 0% 只显示灰轨，1% 仍有短草坪，100% 填满可用轨道。跨区间颜色渐变，花只在空间允许时出现。最大数字和倒计时互不遮挡。 |
| 将周额度升到 100%、5 小时额度降到 1%，再把两条都降到 0% | 两行独立变化，最后两条均无草坪。 |
| 配对后和电脑端 `--once` 或 CLI 状态对照 | 两条百分比与各自重置时间一致。没有重置时间的窗口显示 `--`。 |
| 成功同步后断开手机网络，或关闭 Windows 桥接程序，等待后台同步 | 旧额度保留，详情显示同步失败。超过阈值出现琥珀色提示。重新联网后恢复同步。 |
| 删除后重新添加，随后重启手机 | 已保存模式和额度恢复。系统允许后台任务运行后继续更新。 |
| 同时添加 2×1 和 3×1，再删除其中一个 | 两种组件上行均为 5 小时额度，下行均为周额度。3×1 有更长的草坪轨道，删除一种尺寸后，另一种仍会更新。 |

## 视觉素材

[原始参考图](design/reference.png)、[像素近景参考图](design/pixel-reference.png)和[原聊天的四季素材图](design/season-reference.png)保存在设计目录。图标和四季草坪来自透明像素图集，边框、百分比、倒计时和轨道由 Kotlin 绘制。两条草坪分别按额度控制长度、四季插值和花朵数量。两行都进入冬天时，太阳换为雪花。启动器预览与桌面小组件使用同一个绘制器。

重新提取图集时，安装 Pillow 后执行 `python design/extract-atlas.py`。更新预览资源时，先运行 `:app:testDebugUnitTest`，再执行 `python design/render-preview.py`。
