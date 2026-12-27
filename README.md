# bdFun TE

<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/brand/bdFun-wordmark-white.png">
    <source media="(prefers-color-scheme: light)" srcset="docs/brand/bdFun-wordmark-pink.png">
    <img src="docs/brand/bdFun-wordmark-white.png" width="300" alt="bdFun TE">
  </picture>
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

<p align="center">bdFun TE - 基于原版bdFun多项优化，让使用体验视觉风格更进一步</p>

## 相较于原版有哪些新功能

### 播放与弹幕

- **高能进度条**：进度条上方显示弹幕密度曲线（粉色描边 + 渐隐面积），设置与播放器「更多」面板均可开关
- **空降助手完整设置（独立设置页）**：模式（关闭 / 提示 / 自动跳过）、最短片段时长、跳过提示、跳过统计；12 个 SponsorBlock 类别可单独设置处理方式（跟随全局 / 总是跳过 / 跳过一次 / 手动跳过 / 仅显示 / 禁用）并支持换色；服务器状态、用户信息、用户 ID、服务器地址
- **弹幕智能云屏蔽**：按 B 站弹幕 AI 权重（1～11 级）过滤低权重弹幕，设置页下拉与播放器「弹幕设置」滑杆双向同步
- **超分辨率（GPU 实时 FSR 1.0 EASU + RCAS）**：关闭 / 效率（最高 1080p）/ 画质（最高 1440p）；设置页「播放与解码 → 超分辨率」与播放器「更多」菜单均可切换（创建播放器时已开启的档位支持播放中实时切换）
- **响度均衡升级（EBU R128）**：由开关改为三档下拉（关闭 / 标准 -16 LUFS / 强 -14 LUFS），带峰值限制器；旧版开启过的自动迁移为「标准」
- **人声增强**：中置提取 + 人声频段 EQ + 轻度压缩，对白 / 人声更清晰（默认关）
- **发送同款弹幕**：热门弹幕右侧「发一条同款弹幕」按钮，点击弹出确认弹窗后一键发送同款；`设置 → 视频详情与弹幕 → 弹幕 → 发送同款弹幕`（默认开）可关闭该按钮

### 视频详情页

- **AI 总结**：视频详情页 BV 号行右侧「AI 总结」胶囊，展示总览与分章节要点，点时间戳直接跳转进度
- **评论区分层级**：楼中楼按回复关系缩进显示（每行只画自己这一层的彩色竖线，支持折叠 / 展开、未加载完提示一键加载）
- **评论区模式**：`设置 → 评论区 → 评论区模式`（默认 / 分层级）
- **番剧与影视**：番剧页重排为头图 → 最近追番 → 追番时间表 → 推荐 → 排行榜（影视页同构）；番剧详情支持追番 / 追剧、原版 B 站样式选集（版本标签、每 50 话区间、两列剧集网格、会员角标、当前集高亮、面板头部吸顶）、OP / ED / SP 模块与番剧推荐，番剧详情不显示 AI 总结
- **动态番剧入口**：动态里的番剧点击头像进入番剧页

### 历史记录

- **补齐番剧 / 影视 / 直播 / 专栏历史**：分类胶囊可正常筛选并显示封面、角标、观看进度与作者；按类型跳转对应页面（番剧 / 影视进 PGC 详情、直播进直播间、专栏进文章页）
- **分类切换体验**：切换历史分类时不再出现旧行残影与内容上移，居中完整加载后一次性展示整页记录

### 专栏

- **专栏搜索**：搜索页新增「专栏」Tab，展示封面、作者、阅读数、评论数与日期
- **专栏正文页**：App 内原生阅读专栏，支持标题、作者、发布时间、统计数据、封面、段落、图片、小标题、引用、列表、代码块与链接卡片；兼容 opus 图文及 opus 回退到 cv 文章
- **专栏互动**：专栏页支持评论列表、楼中楼、评论回复，以及点赞、收藏、转发
- **空间图文**：修复专栏封面不显示的问题，空间图文点击直接进入专栏页

### 外链跳转

- **支持 B 站链接打开本 App**：系统「打开方式」可选择 bdFun TE 打开 bilibili.com / m.bilibili.com / live.bilibili.com / space.bilibili.com / t.bilibili.com / b23.tv / bili2233.cn 链接与 `bilibili://` 链接
- **链接路由**：支持视频（BV / av / 纯数字 aid）、番剧与影视（ep / ss）、直播间、专栏（read/cv）、opus / 动态、个人空间；短链自动跟随重定向后按类型打开
- **浏览器「打开 App」兼容**：修复 B 站网页带 `h5awaken` 参数的 `bilibili://video/...` 链接被误解析、打开后回到首页的问题

### 账号与数据

- **多账号管理**：设置主菜单新增「账号」独立页，可添加账号（扫码 / 网页登录）、切换账号、删除账号；登录态自动记入账号列表
- **隐私模式**：开启后浏览 / 搜索 / 取流 / 评论 / 心跳等请求改用独立的匿名身份（匿名 buvid，可查看与重置），点赞 / 收藏 / 评论 / 消息仍用登录账号；我的页显示「隐私模式」胶囊，点按可退出隐私模式
- **数据与备份（独立入口）**：导入 / 导出登录信息、设置、所有数据（压缩包），支持剪贴板与系统文件选择器
- **网页登录消息设置**：网页登录（无 App 凭证）时消息设置、黑名单、消息屏蔽词改用网页接口，不再提示「需要 App 登录凭证」

### 设置与界面

- **设置主菜单重组**：5 组 14 个入口——个性化（外观与显示、我的页、账号）、播放（播放与解码、播放界面与手势、后台播放）、视频与弹幕（视频详情页、弹幕、评论区）、内容（首页与推荐、动态、搜索）、数据与应用（数据与备份、关于、检查更新）
- **关闭玻璃效果**：`外观与显示 → 界面效果 → 关闭玻璃效果`，关闭后改用半透明纯色表面，不再模糊与折射；与「减弱动态效果」完全独立（关玻璃不影响页面切换动画）
- **UI 动效统一**：全应用动画统一走共享 `Motion` 时长 / 曲线 / 弹簧规格，关闭「减弱动态效果」时全部退化为 0ms 快照；新增自定义胶囊 Toast（替换系统 Toast）；统一按压缩放反馈、数值滚动、关注胶囊形变、面板 Crossfade、列表项 `animateItem` 等
- **组件与图标统一**：新增 `TeakQuickAction`（我的页常用功能与全屏「更多」共用）、`TeakRadius / TeakSpacing / TeakTextSize` 设计 token、`TeakLoading` 真实渲染；投屏 / 小窗 / 测速 / CDN 等图标统一为 lucide / Miuix 符号

### 修复

- **视频详情页部分操作显示异常**：上滑收起 / 下拉展开时画面颤动，以及发送同款弹幕弹窗的位置、显示与视频画面跳动问题
- **视频详情页**：修复简介展开 / 收起时的模糊效果
- **加载动画**：全应用大号加载圈统一为 Miuix 小圆圈加载样式；修复历史、直播、热门、媒体库搜索等页面首屏加载动画被裁切或不在屏幕正中的问题
- **备份恢复页**：统一操作行点击反馈与弹出面板收起动画
- **未登录评论区只显示 3 条**：未登录 / 隐私模式下评论区可完整加载
- **Toast 重复弹出**：新页面不再重播上一次的提示
- **隐私模式相关问题**：开关立即生效，冷启动 / 匿名路由等问题修复
- **切换账号 / 退出登录残留**：切号、退出后不再残留上一个账号的数据

## 相较于原版有哪些优化

基于 QxTeak/bdFun 上游 `e0d8e34` 深度定制，统一 MIUIX / HyperOS 4 视觉与交互

### 一、底部 Dock 与全局几何

- **Dock 动效**：悬浮底栏回弹手感，不越界、松手完全回原位
- **固定留白**：底栏留白固定，不再随系统手势条显隐跳动；输入框、渐隐等位置与 Dock 对齐

### 二、顶栏材质与页面过渡

- **渐进式玻璃顶栏**：首页与动态页按滚动 / 横滑渐进起玻璃，切回已上滑页面时进度即时到位
- **横滑联动**：首页频道与动态分类共用同一条过渡曲线
- **我的页顶栏**：去掉上滑模糊，保持顶栏清爽
- **返回按钮**：搜索页返回键玻璃圆圈常驻、箭头居中，全局返回动画统一

### 三、首页与动态页

- **首页频道 / 动态类型管理**：支持显示 / 排序 / 隐藏
- **动态固定 UP 头像栏**：三个分类共用一份固定头像栏，切分类按 pager 连续衔接
- **动态顶栏反馈**：统一点击弹簧与震动
- **UP 主页**：可隐藏小店；修复进入闪退

### 四、我的页

- **排版收紧**：按 MIUIX 设计规范收紧整体视觉
- **板块显示与排序**：我的页板块支持显示 / 排序 / 隐藏
- **收藏夹直达**：点具体收藏夹直接进入对应收藏夹

### 五、收藏夹与切换体验

- **无旧视频残影**：点击当帧同步清空旧列表
- **无左右抽搐**：去掉多余的横向入场位移
- **胶囊栏位置保留**：切换收藏夹不再把顶部选择栏重置回开头

### 六、通用交互与反馈

- **统一点击动效**：主 tab、搜索结果、UP 页、视频页、收藏夹切换条共用同一条弹簧与震动
- **搜索顶栏**：快速连点一次到位，横滑仍与顶栏同步
- **搜索页**：玻璃背景、返回圆圈、记录胶囊与勾选框细节修正

### 七、系统小窗视频

- **澎湃自由小窗适配**：避让顶部操作杆与底部三按钮，自由窗下状态栏 / 导航栏使用不透明底色，底部三按钮正常可见

### 八、主要问题修复

- Dock 回弹越界 / 回位不准
- 排序管理拖动错位 / 抽搐 / 无震动
- 动态 UP 栏返回回开头 / 切分类割裂 / 闪切
- 收藏夹跳默认 / 残影 / 抽搐 / 胶囊栏重置
- 搜索结果顶栏快速连点需两次
- 澎湃小窗操作杆遮挡、底部三按钮不可见
- 迷你画中画暂停图标不刷新

### 九、构建与验证

- Gradle 9.9.3 + JDK 21 / SDK 37，正式包 `:app:assembleRelease`（R8 混淆 + 资源压缩），正式签名 `bdfunte`（APK Signature Scheme v2）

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
