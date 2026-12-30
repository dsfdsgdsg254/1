# 时光当铺 · ChronoPawn v2.1 (深度优化版 · Android)

> 基于 MIT 开源项目 **[Reef](https://github.com/aload0/Reef)** 理念重构的**全功能、物理级离线无毒、闭环创新**安卓自律工具。

## v2.1 深度代码审计与核心优化

相比 v2.0，本版本修复了多项核心状态与拦截逻辑问题，并新增离线声景：

1. **状态提升 + 单调时钟 (`SystemClock.elapsedRealtime()`)**：专注计时状态提升至全局根组件，切换 Tab、切后台或锁屏后再回来，计时毫秒级精准、绝不归零。
2. **「多巴胺当铺 ↔ 无障碍拦截」真正闭环**：
   - 无障碍拦截现在完整联动 **专注中拦截 + 日程锁 (Routine) + 单应用每日配额 (`UsageStatsManager`)**。
   - 在当铺使用时光币或典当时间后，系统会自动签发一张 **限时娱乐通行证 (Temporary Pass)**，有效期内自动放行，到期立刻恢复拦截。
3. **本机已安装应用选择器**：通过合规的 `<queries>` 列出本机桌面应用，一键勾选拦截，无需手动敲包名（同时保留常用娱乐 App 模板）。
4. **纯算法离线白噪音 (`AmbientNoiseEngine`)**：零音频资源文件、零联网，使用 Android `AudioTrack` 实时合成粉红噪声（雨声质感）与棕噪声（深海风声），专注时一键开关。
5. **连胜天数 (`Streak`) 严格跨日校验**：对比昨日日期，断签自动归 1，杜绝虚高连胜。
6. **Material 3 导航栏重构**：底部收敛为 5 个核心 Tab（专注 / 清单 / 当铺 / 拦截 / 统计），设置、回声墙与备份收归顶部栏按钮，彻底消除窄屏挤压。

## 一键云端编译 `.apk`（GitHub Actions）

1. 在 GitHub 新建仓库，上传解压后的全部文件。
2. 打开 **Actions → Build Android APK → Run workflow**（推送到 `main` 分支也会自动触发）。
3. 等待 2～4 分钟，在 Artifacts 中下载 **`ChronoPawn-v2.1-debug-apk`**，解压出 `ChronoPawn-v2.1-debug.apk` 安装到手机即可。

## 安全与无毒审计保证

- **零联网权限**：`AndroidManifest.xml` 不含 `INTERNET` 权限，物理级离线。
- **零屏幕读取**：`accessibility_service_config.xml` 强制 `canRetrieveWindowContent="false"`，只比对前台应用包名。
- **零第三方商业 SDK**：仅依赖 Google 官方 AndroidX / Jetpack Compose / Material 3。

## 开源致谢 (MIT)

本项目受 MIT 开源项目 **[Reef](https://github.com/aload0/Reef)** 启发并遵循其 MIT 协议：
- 原仓库：<https://github.com/aload0/Reef>
- 已使用独立名称（**时光当铺 / ChronoPawn**）、独立包名（`io.chronopawn.focus`）和自定义矢量图标。
