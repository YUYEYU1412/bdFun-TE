# bdFun TE

<p align="center">
  <img src="docs/brand/bdFun-16x9.png?v=2" width="300" alt="bdFun TE">
</p>

<p align="center">
  <a href="https://github.com/YUYEYU1412/bdFun-TE/releases"><img src="https://img.shields.io/github/v/release/YUYEYU1412/bdFun-TE?include_prereleases&label=release&color=FB7299&style=flat-square" alt="release"></a>
  <a href="https://github.com/YUYEYU1412/bdFun-TE/releases"><img src="https://img.shields.io/github/downloads/YUYEYU1412/bdFun-TE/total?label=downloads&color=4CAF50&style=flat-square" alt="downloads"></a>
  <img src="https://img.shields.io/github/license/YUYEYU1412/bdFun-TE?label=license&color=FFA500&style=flat-square" alt="license">
  <img src="https://img.shields.io/badge/platform-Android-3DDC84?logo=android&logoColor=white&style=flat-square" alt="platform">
  <img src="https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white&style=flat-square" alt="kotlin">
  <img src="https://img.shields.io/badge/Compose-Jetpack-4285F4?logo=jetpackcompose&logoColor=white&style=flat-square" alt="compose">
  <img src="https://img.shields.io/badge/build-Gradle-02303A?logo=gradle&logoColor=white&style=flat-square" alt="build">
</p>

<p align="center">bdFun TE - 基于原版bdFun多项优化，让使用体验视觉风格更加进一步</p>

## 相较于原版有哪些优化

基于 QxTeak/bdFun 上游 `e0d8e34` 深度定制，统一 MIUIX / HyperOS 4 视觉与交互，新增正式版签名与独立更新源

## 一、底部 Dock 与全局几何

- **Dock 动效**：参考悬浮底栏的回弹手感，但不越界、松手完全回原位；新增 `DockMotion.kt`，以临界阻尼弹簧（Stiffness 438.65 / Damping 1.0）驱动搜索键的缩放、透明与渐进模糊收起，不逐帧改布局宽度，快速落位无过冲
- **底栏净高度**：取消「抬高底栏」开关后，`BottomDockMetrics.FixedBottomInset = 25.3.dp`、`RaisedExtra = 17.8.dp`，在原有留白基础上净 +6px；`ui/Insets.kt` 固定 `maxOf(navigationBarsIgnoringVisibility.bottom, FixedBottomInset)`，底栏留白不再随系统手势条显隐跳动
- **协同定位**：输入框、渐隐等位置统一去掉 `bottomBarRaise`，与固定 Dock 对齐

## 二、顶栏材质、模糊与页面过渡

- **渐进式顶栏材质**：首页与动态页按滚动 / 横滑渐进起玻璃，调整为非对称阈值；切回已上滑页面时进度即时到位
- **横滑与切换联动**：`MainShellState.kt` / `MainShellStateFactory.kt` 为每个首页频道与动态分类绑定 `TrackTeakPageScroll`，`MainHomeChrome` / `MainFeedChrome` / `MainShellNavigation` 按连续页位置插值；修正动态页 `switchingMainPage` 漏减自身页索引的问题，动态分类横划与首页频道共用同一条过渡曲线
- **我的页顶栏**：去掉上滑顶栏模糊（`ProgressiveTopBarMaterial(scrollProgress = 0f)`），保持顶栏清爽
- **返回按钮**：搜索页返回键玻璃圆圈常驻，箭头居中，阴影与点击态对齐 MIUIX；全局返回动画统一

## 三、首页与动态页

- **首页频道 / 动态类型管理**：新增「首页频道」「动态类型」二级入口，支持显示 / 排序 / 隐藏
- **动态页固定共用 UP 头像栏**：三个分类（全部 / 视频 / 番剧）共用一份固定头像栏，切分类不再是三套、横滑按 pager 位置丝滑衔接；进 UP 页时与顶部分段按同一条 `upProgress` 时间线淡出
- **动态顶栏震动与回弹**：切换条统一点击弹簧 + `KEYBOARD_TAP` 震动，遵循 `LocalHapticsEnabled`；禁止按住已选项滑动，只能点击切换
- **UP 主页**：删除多余的「加载更多」；新增「显示 UP 主页小店」开关（默认开），关闭后收缩为 3 页，停在小店页时自动退回主页；补齐 `SpaceActivity` 的 `LocalSettingsBindings` 与 `LocalRichTextDependencies` 注入，修复进入 UP 主页闪退

## 四、我的页

- **MIUIX 排版收紧**：使用 MIUIX 设计规范，整体视觉更平衡
- **板块显示与排序**：「我的页板块」二级入口，支持板块显示 / 排序 / 隐藏，与首页频道、动态类型共用 `DisplayOrderManager.kt` 单一坐标系状态机
- **收藏夹直达**：「我的收藏」点具体收藏夹直接进入对应收藏夹

## 五、收藏夹与切换体验

- **无旧视频残影**：点击当帧同步清空旧列表，`key(folderSwitching)` 重建列表子树以销毁 `Modifier.animateItem()` 的退场动画
- **无左右抽搐**：收藏夹入场动画 key 去掉 `folderReadyRevision`，不再叠加 `rememberContentSwitch` 的 320ms 横向滑入；历史分类与模式切换原有滑入保留
- **胶囊栏滚动位置保留**：顶部选择栏滚动状态外提，并给 `TeakSlidingChipRow` 增加外部 `scrollState` 参数；每选一次收藏夹不再把胶囊栏重置回开头

## 六、通用交互与反馈

- **统一点击动效**：`PageClickSpec = spring<Float>(DampingRatioLowBouncy, StiffnessMediumLow, visibilityThreshold = 0.001f)`，全应用主 tab、搜索结果、UP 页、视频页、收藏夹切换条共用同一条弹簧与震动
- **搜索结果顶栏**：`tab` 单向驱动 `PagerState`，仅用户手势回写 tab，补偏移检查；快速连点一次到位，手横滑仍与顶栏同步
- **搜索页**：玻璃背景、返回圆圈、记录胶囊与勾选框位置修正，记录粒子动效调整

## 七、系统小窗视频

- **澎湃自由小窗适配**：按小米《全局自由窗口适配说明》通过 `newConfig` 判定自由窗；根节点以 `WindowInsets.systemBars` 避让顶部操作杆与底部三按钮，页面层在自由窗下不再重复叠加状态栏兜底高度；自由窗下给状态栏 / 导航栏不透明底色，使底部三枚系统按钮正常显示（原来能点但看不见）

## 八、主要问题修复汇总

1. Dock 回弹越界 / 不完全回原位 / 选择窗超出 → 弹性约束 + 固定 inset
2. 底栏保持高度不变
3. 排序管理拖动不跟手、错位、抽搐、无震动、拖向隐藏区后位置乱套 → 单一坐标系 + 单一状态机重写
4. 搜索结果顶栏快速连点需两次 → 单向驱动 + 偏移检查
5. 动态 UP 栏进子页返回回开头、切分类割裂、切回模糊延迟 → 固定共用栏 + 外层状态保留 + 按 pager 插值 + 即时进度
6. 动态 UP 栏快速下滑突然闪现 → 去掉 `snapshotFlow` 异步中转，改为同步直读列表当帧滚动偏移
7. 进 UP 主页闪退 → 补齐依赖注入
8. 收藏夹一律跳默认、切换硬加载、留旧视频残影、加载后左右抽搐 → 直达 + 圆圈 + 同步清空 + 去掉横向入场位移
9. 动态分类横划模糊与首页不一致 → 修正 `abs(pageFloat() - 1f)`
10. 收藏夹顶部选择栏每选一次回到开头 → 滚动状态外提 + 外部 `scrollState`
11. 澎湃小窗顶部操作杆遮挡内容 → 根节点消费 `systemBars` insets，页面层去重
12. 小窗底部三按钮看不见但可点击 → 自由窗下设置不透明状态栏 / 导航栏底色
13. 迷你画中画暂停时中间图标仍显示暂停 → 随播放状态实时刷新 `RemoteAction` 图标；退出自动进小窗按验收结论恢复原版

## 九、构建与验证

- 构建：Gradle 9.9.3 + JDK 21 / SDK 37，正式包 `:app:assembleRelease`（开启 R8 混淆与资源压缩），正式签名 `bdfunte`（APK Signature Scheme v2）

bdFun 是一个第三方哔哩哔哩 Android 客户端，使用 Kotlin + Jetpack Compose 编写，致力于轻快、流畅、简洁、美观的使用体验。

> 本项目为第三方非官方客户端，与哔哩哔哩（上海宽娱数码科技有限公司）及其关联方无任何隶属、授权或合作关系。项目仅用于学习、研究与技术交流，不提供、不包含、不传播任何破解内容、付费内容绕过机制或会员权益破解功能。

## 界面预览

<p align="center">
  <img src="docs/preview/shot-1.png" height="340" alt="界面预览 1">
  <img src="docs/preview/shot-2.png" height="340" alt="界面预览 2">
  <img src="docs/preview/shot-3.png" height="340" alt="界面预览 3">
  <img src="docs/preview/shot-4.png" height="340" alt="界面预览 4">
</p>
<p align="center">
  <img src="docs/preview/shot-5.png" height="340" alt="界面预览 5">
  <img src="docs/preview/shot-6.png" height="340" alt="界面预览 6">
  <img src="docs/preview/shot-7.png" height="340" alt="界面预览 7">
  <img src="docs/preview/shot-8.png" height="340" alt="界面预览 8">
</p>

整体采用 HyperOS 4 的设计风格。

## 安装

系统要求：Android 13+

## 反馈

建议通过提交 Issue 反馈问题、提出建议。bdFun TE 会对每一项建议进行严格审核评估，不会提供高自定义性的选择。

## 构建

环境：

- JDK 21
- Android SDK Platform 37.2 / Build Tools 37.0.0
- Gradle Wrapper（仓库自带）

```bash
python3 tools/setup-adaptive-teakui.py
python3 tools/setup-miuix.py

# Linux / macOS
bash ./gradlew :app:assembleDebug

# Windows
gradlew.bat :app:assembleDebug
```

AdaptiveTeakUI 的提交固定在 `gradle/adaptive-teakui/revision`。准备脚本检出固定源码到 `.local/`，可传 `--source /path/to/AdaptiveTeakUI` 从本地 Git 仓库离线准备。组件、双主题、适配器和编译器插件由组件库构建；宿主 `:TeakUI` 只包含 bdFun 专用设计适配。Miuix 固定快照及定制补丁由组件库的准备脚本统一维护，宿主脚本将它准备到固定组件库检出的 `.local/`，两个构建共用同一路径。

bdFun 专属的播放器图标和材质接线见 [AdaptiveTeakUI 接入约定](docs/ADAPTIVE_TEAK_UI_INTEGRATION.md)。

必须先运行准备脚本；若设置 `MIUIX_SOURCE`，两个构建都会使用由同一版本脚本准备的指定快照。工具链为 AGP 9.5.3、Kotlin 2.4.21、Compose 1.13.0-rc01。
Release：

```bash
bash ./gradlew :app:assembleRelease
```

如果本机没有配置 Android SDK，请在项目根目录创建 `local.properties`：

```properties
sdk.dir=/path/to/Android/Sdk
```

## 项目结构

```text
app/              主应用（包名 com.te.bdfun）
TeakUI/           bdFun 专用设计适配
danmaku-engine/   基于 BiliPai / bytedance DanmakuRenderEngine 的弹幕渲染模块
```

公共页面骨架、玻璃材质、导航与主题来自 [AdaptiveTeakUI](https://github.com/AritxOnly/AdaptiveTeakUI)；宿主 `TeakUI/` 仅包含 bdFun 专用适配。

`danmaku-engine` 是 4.0 引入的独立弹幕渲染模块，负责弹幕解析、轨道计算和绘制，保留上游 Apache-2.0 版权与许可说明。

更多页面规范见 [页面规范](https://github.com/AritxOnly/AdaptiveTeakUI/blob/main/components/docs/PAGE_CHROME_SPEC.md)，第三方来源清单见 [来源清单](https://github.com/AritxOnly/AdaptiveTeakUI/blob/main/components/docs/PROVENANCE.md)。

## 致谢

bdFun TE 基于 QxTeak/bdFun 定制，并使用了 / 参考了以下项目，感谢作者和社区的工作：

- [Hyper-PiliPlus](https://github.com/AritxOnly/Hyper-PiliPlus)（[@AritxOnly](https://github.com/AritxOnly)，fork [@Mutx163](https://github.com/Mutx163)）：玻璃材质、折射、阴影、底栏弹簧、ProgressiveTopBar 等
- [HyperIsland](https://github.com/1812z/HyperIsland)（[@1812z](https://github.com/1812z)）：渐进模糊参数观感参考，关于页背景移植
- [PiliPlus](https://github.com/bggRGjQaUbCoE/PiliPlus)（[@bggRGjQaUbCoE](https://github.com/bggRGjQaUbCoE)）：功能与交互参考，投币界面实现，接口获取
- [Miuix](https://github.com/compose-miuix-ui/miuix)（[@compose-miuix-ui](https://github.com/compose-miuix-ui)）：Compose UI / 玻璃 blur 依赖
- [AndroidLiquidGlass](https://github.com/Kyant0/AndroidLiquidGlass)（[@Kyant0](https://github.com/Kyant0)，Apache-2.0）：柔光玻璃组件使用了其中部分渲染管线能力，包括折射着色器的圆形透镜轮廓与圆角矩形 SDF 思路
- [Shapes](https://github.com/Kyant0/Shapes)（[@Kyant0](https://github.com/Kyant0)，Apache-2.0）：使用 `Capsule()` 胶囊形状，用于玻璃表面、导航栏、Tab 指示器等
- [bilibili-API-collect](https://github.com/SocialSisterYi/bilibili-API-collect)（[@SocialSisterYi](https://github.com/SocialSisterYi)）：哔哩哔哩接口资料
- [BilibiliSponsorBlock](https://github.com/BilibiliSponsorBlock/plugin)：空降助手，赞助/恰饭片段的众包数据来源（`bsb.prts.cc` 公共 API）
- [BiliPai](https://github.com/jay3-yy/BiliPai) / [bytedance DanmakuRenderEngine](https://github.com/bytedance/DanmakuRenderEngine)：弹幕实现移植，视频收起功能移植，功能与交互参考，接口获取
- [Guiyuan](https://github.com/CHS-Haple/Guiyuan)（[@CHS-Haple](https://github.com/CHS-Haple)）：开始页移植
- [bilibili-dafeiyu-blocker](https://github.com/ybyz2/bilibili-dafeiyu-blocker)（[@ybyz2](https://github.com/ybyz2)，MIT）：评论区 AI 人格账号「大肥鱼」的识别与屏蔽实现
- [Telegram Android](https://github.com/TelegramMessenger/Telegram-Android)（[@TelegramMessenger](https://github.com/TelegramMessenger)）：图片查看器移植
- AndroidX / Jetpack Compose、Media3 / ExoPlayer、OkHttp、Coil、Kotlin / kotlinx.coroutines、ZXing

感谢所有上游项目作者与贡献者。

## 许可证

本项目以 **GNU General Public License v3.0** 发布，完整文本见 [LICENSE](LICENSE)。

Copyright (C) 2026 bdFun TE contributors

你可以自由使用、修改、再分发，但需要：

1. 保留 `LICENSE`、`THIRD_PARTY_NOTICES.md`、[来源清单](https://github.com/AritxOnly/AdaptiveTeakUI/blob/main/components/docs/PROVENANCE.md)；
2. 对外分发修改版时，按 GPL-3.0 提供对应完整源码；
3. 不额外添加与 GPL-3.0 冲突的限制。

第三方依赖与许可说明见 [THIRD_PARTY_NOTICES.md](THIRD_PARTY_NOTICES.md)。

## 免责声明

- 本项目按“现状”提供，不对稳定性、可用性、安全性作任何保证。
- 所有视频、音频、图片、弹幕等内容版权归哔哩哔哩及相应权利人所有，本项目不主张任何内容权利。
- 因官方接口变更、策略调整或不可抗力导致的功能失效或损失，开发者不承担责任。
- 使用本项目即表示你已阅读并同意完整的使用须知；如不同意，请停止使用并删除本项目。
