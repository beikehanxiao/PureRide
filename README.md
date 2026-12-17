# PureRide

> 路远心净，风起即骋。

PureRide 是一个基于 LSPosed / Xposed 的骑行应用净化模块：**MIUIX 风格界面 + 模块本体在同一个 APK 里**，同时管理 **小牛电动、九号出行、台铃智能** 三个应用的广告拦截与界面精简。

- 包名：`com.pureride`　应用名：PureRide
- 版本：`v2.1.r3`（versionCode `13`）
- 系统：Android 8.0+（minSdk 26），targetSdk 34
- 框架：LSPosed（Xposed API 93+），入口 `com.pureride.ModuleMain`
- **不用 root**：生效判定与日志全部由模块自己完成，不调用 `su`，不读 LSPosed 配置库
- **干净**：不声明网络或存储权限，不联网、不统计、不接第三方 SDK

---

## 一、支持的应用

| 应用 | 包名 | 图标 | 适配内容 |
| --- | --- | --- | --- |
| 小牛电动 | `com.niu.cloud` | 绿底「牛」 | 底部栏目精简、移除开屏 / 社区 Banner 等广告、拦截首页推广弹窗与运营浮层 |
| 九号出行 | `cn.ninebot.ninebot` | 蓝紫底「九」 | 底部栏目精简、隐藏新手引导与「发现」角标、拦截运营页面、跳过开屏广告 |
| 台铃智能 | `com.tailg.run.intelligence` | 橙底「台」 | 底栏 6 个栏目分别开关、跳过开屏广告、精简车辆详情页标签 |

每个应用都有独立总开关，互不影响；关闭某个应用的精简后，该应用保持原样，不注入任何改动。

---

## 二、现有功能

### 1. 小牛电动（`com.niu.cloud`）

| 功能 | 默认 | 说明 |
| --- | --- | --- |
| 启用精简 | 开 | 总开关，关闭后此应用完全不处理 |
| 保留的底部栏目 | 车况、我的 | 四个栏目分别开关：`车况`（`main_buttom_state`）、`社区`（`main_buttom_bbs`）、`牛市`（`main_buttom_mall`）、`我的`（`main_buttom_my_info`） |
| 移除广告 | 开 | 隐藏开屏页广告控件（`adsImgView`、`skipAdsBtn`）、社区 Banner（`bbsGroupHomeAdsBanner*`）以及异步插入的广告视图；在 `LayoutInflater.inflate` 后和每次布局变化时反复清理 |
| 拦截推广弹窗 | 开 | 拦截类名带 `StoryDialog`、`TreasureDialog`、`MainImageDialog`、`AdDialog` 等特征的弹窗（`Dialog.show` 后立即关闭，避免 Dialog 状态错乱），以及 `PopupWindow` 形式的运营浮层 |

小牛底栏会自己把条目重新设为可见，因此模块在 `setVisibility` 层直接拦截；被隐藏的栏目若被点到，点击事件也会被吞掉。开屏页广告异步加载，进入后最多盯 5 秒（每 250ms 扫一次），之后放手不拖慢启动。

### 2. 九号出行（`cn.ninebot.ninebot`）

| 功能 | 默认 | 说明 |
| --- | --- | --- |
| 启用精简 | 开 | 总开关，关闭后此应用完全不处理 |
| 保留的底部栏目 | 设备、我的 | 五个栏目分别开关：`设备`（`device`）、`发现`（`moment`）、`商城`（`shop`）、`服务`（`service`）、`我的`（`mine`） |
| 隐藏新手引导 | 开 | 隐藏引导遮罩（`startGuideTipsView`、`ivTipsbg`、`btnNext`、`tvSkip`）和「发现」页引导角标（`container_discover_hint`、`tv_discover_hint`），不涉及车辆信息 |
| 拦截运营页面 | 开 | 问卷 / 话题推广页（`cn.ninebot.moment.question.*`）、权益中心、`TabAdjustActivity` 等进入即关闭 |
| 跳过开屏广告 | 开 | 进入启动广告页（`*.mainshell.AdDisplayActivity`）立即关闭 |

九号出行有网易易盾加固，业务 dex 运行时才解密，所以模块延迟安装 hook，并通过视图树全局监听捕捉底栏，不依赖 `setContentView`。首次启动 hook 生效可能略晚于启动。

### 3. 台铃智能（`com.tailg.run.intelligence`）

| 功能 | 默认 | 说明 |
| --- | --- | --- |
| 启用精简 | 开 | 总开关，关闭后此应用完全不处理 |
| 保留的底部栏目 | 爱车、爱车(未连车)、我的 | 六个栏目分别开关：`爱车`（`rb_control`）、`爱车(未连车)`（`rb_control_un`）、`服务`（`rb_service`）、`我的`（`rb_mine`）、`商城`（`rb_shop`）、`圈子`（`rb_circle`） |
| 跳过开屏广告 | 开 | 开屏页隐藏 `iv_logo`、`bottom`、`tv_jump`，并点击 `tv_jump` 跳过 3 秒倒计时 |
| 精简车辆详情页标签 | 关 | 车辆详情页只保留「基本信息」标签，其余隐藏 |

台铃使用自己的底栏守卫：只拦 `RadioButton`，并始终兜底保留 `rb_control`，不会把底栏全部藏空。

### 4. 三个应用共用的机制

- **改完即生效**：模块设置写入 `pureride_prefs`，保存时落盘并立即向三个目标应用显式广播 `com.pureride.PUSH`；目标进程里的 `ConfigBridge` 同时维护本地缓存，冷启动时会通过有序广播 `com.pureride.GET` 向模块的 `PrefsGate` 拉取最新配置。读不到配置时不会按默认值乱改应用界面。
- **栏目开关可逆**：隐藏前记录条目的原始宽、高、权重、启用状态，重新打开时按原值还原；界面强制至少保留一个栏目。
- **可见性守卫**：应用自己想把已关掉的栏目重新显示出来时，模块在 `View.setVisibility` 层拦截。
- **只改界面**：只调整 `View` 的可见性、布局权重与开关参数，不碰业务方法、不改返回值、不伪造数据、不改网络请求。

---

## 三、界面（MIUIX 风格）

底部是悬浮胶囊栏，四个 tab：

- **主页**：大标题与「刷新」、状态 Hero 卡（图标、PureRide、状态文案、已接入 / 已生效 / 待激活胶囊）、「速览」三格（已启用应用 / 保留栏目 / 开启精简项）、使用说明。
- **应用**：小牛电动、九号出行、台铃智能各一张卡片，右侧是总开关，摘要行显示当前生效状态以及「保留栏目 x/y · 精简项 x/y」；点卡片进入详情。
- **应用详情**：返回栏、应用头图、真实生效状态胶囊、启用精简总开关、保留的底部栏目勾选框、精简项开关。所有改动在原视图上更新并即时保存，不整页重建、不丢滚动位置。
- **日志**：按应用筛选（全部 / 小牛电动 / 九号出行 / 台铃智能），显示模块回报的激活与精简命中记录，新的在前。
- **设置**：深色模式开关（可跟随系统，也可手动固定亮 / 暗）、GitHub / 酷安 / 开源仓库链接、打赏支持、版本信息。

视觉：MIUIX 蓝 `#3482FF`（暗色 `#4C92FF`），20–26dp 大圆角卡片、32dp 悬浮胶囊底栏、50×30dp 自绘开关、圆角勾选框、限定圆角水波纹；图标全部用 Canvas 手绘。亮 / 暗两套配色，纯系统控件，**零 AndroidX / Material / Compose 依赖**。

---

## 四、安装与使用方法

1. 安装 `PureRide-v2.1.r3.apk`（需已安装 LSPosed）。
2. 打开 LSPosed，在「模块」里启用 **PureRide**。
3. 进入 PureRide 的「作用域」，勾选以下四个应用并保存：

   ```text
   com.pureride                 PureRide 自身（重要：用于直接判定 LSPosed 是否接入）
   com.niu.cloud                小牛电动
   cn.ninebot.ninebot           九号出行
   com.tailg.run.intelligence   台铃智能
   ```

   manifest 的 `xposedscope` 已把四个包写为推荐作用域；如果某个应用没被自动勾上，请手动补勾。
4. 打开 PureRide：主页 Hero 变蓝并显示 **「LSPosed 已接入」**，说明 LSPosed 已把模块注入 PureRide 自身进程，不用先打开任何一个被精简的应用。
5. 切到「应用」页，点进需要精简的应用：
   - 「启用精简」总开关控制这个应用是否处理；
   - 「保留的底部栏目」里勾选想保留的栏目，至少留一个；
   - 「精简项」里按需开关各项功能。
   每次改动立即保存并推送，不必重启手机或重装模块。
6. 启动 / 重新打开一次被精简的应用。模块注入成功后会回报激活标记；回到 PureRide，应用卡片和详情页会显示 **「已生效 · 时间」**，日志里也会出现一条「激活」记录。
7. 之后正常使用目标应用即可；再回到「日志」页可以看模块拦了什么。

> 如果目标应用正在运行，改完设置切回去通常就会生效；若个别页面仍按旧配置显示，重新打开一次该应用即可拿到最新配置。

---

## 五、两层生效状态（模块侧判定，不用 root）

PureRide 的「生效」分两层，避免把「LSPosed 管理器在线」误当成「模块真的进到应用里了」：

| 层 | 显示位置 | 含义 | 判定方式 |
| --- | --- | --- | --- |
| 框架接入 | 主页 Hero / 胶囊 | LSPosed 正在把模块注入 PureRide 自身进程 | `util/SelfProbe`：本 APK 不打包任何 Xposed 类，只有被 LSPosed 注入的进程才找得到 `de.robv.android.xposed.XposedBridge`；打开 PureRide 直接读取即知接入。兜底：`ModuleMain.installSelfProbe()` 在自身进程 hook `Application.attach` 后发 `com.pureride.SELF` 广播，同进程接收器置位。只对当前进程有效，不落盘，取消自身作用域后即失效 |
| 目标应用生效 | 应用卡片摘要、详情页胶囊 | 该应用里的 hook 真的装好了 | 目标应用启动后 `ActivationMark.touch()` 发 `com.pureride.ACTIVATED` 显式广播（带包名、版本名、versionCode、时间），模块的 `HookReportReceiver` 收下存入私有存储 `HookStatus` |

状态说明：

- **已接入**：主页可见，LSPosed → PureRide 本身已通。
- **已生效**：该应用在当前模块版本下回报过激活，详情页会显示时间。
- **待激活 / 尚未生效**：该应用还没回报过激活；先打开它一次。
- **模块已更新 · 重新打开应用后生效**：旧版本的激活记录不算数；升级模块后重新打开目标应用，或在 LSPosed 里对作用域应用重新优化一次。
- 主页状态文案：两层都通时为「LSPosed 已接入 · 某应用 已生效」；仅框架接入时为「LSPosed 已接入 · 目标应用尚未回报」；仅目标应用回报时为「模块已生效 · 最近 某应用」；都未通时为「未接入 LSPosed · 作用域勾选自身」。

---

## 六、日志

- 每次激活成功记一条「激活 · 模块已加载 · v2.1.r3 (13)」。
- 每次精简命中记一条，按类型显示为：`栏目`、`详情`、`广告`、`弹窗`、`浮层`、`引导`、`页面`。
- 每条记录包含应用名、类型胶囊、时间、描述；日志页可按「全部 / 小牛电动 / 九号出行 / 台铃智能」筛选。
- 日志存进模块自己的私有存储，最多保留最近 **300 条**，不写 `/sdcard`，不依赖 root 或 logcat；卸载模块或在系统里清除 PureRide 数据会清空。
- 同一进程内相同类型的重复命中会去重，避免刷屏。

---

## 七、权限与隐私

- `AndroidManifest` **没有声明任何权限**：没有网络、没有存储读写、没有查询已安装应用列表。
- 模块与目标应用之间的通信只有显式广播：

  | 广播 | 方向 | 用途 |
  | --- | --- | --- |
  | `com.pureride.GET` | 目标应用 → 模块（有序广播） | 冷启动时拉取配置，`PrefsGate` 应答 |
  | `com.pureride.PUSH` | 模块 → 目标应用 | 保存设置后即时推送 |
  | `com.pureride.ACTIVATED` | 目标应用 → 模块 | 激活标记（带版本与时间） |
  | `com.pureride.REPORT` | 目标应用 → 模块 | 每条精简命中记录 |
  | `com.pureride.SELF` | 模块自身进程 | 自身作用域兜底判定 |

- 全部数据都在手机本地：配置在 `pureride_prefs`，激活记录与日志在 `pureride_hook_status`。
- 不使用 `su`、不调用 `lspctl`、不读 `/data/adb`、不读写 `/sdcard`。

---

## 八、已知限制与排查

- 广告和弹窗按控件 id / 类名特征拦截，三个应用大版本更新后可能需要补新 id 或调整特征。
- 九号出行加固导致首次进入时 hook 生效可能略晚；若首次没效果，重新打开一次。
- **主页「未接入 LSPosed」**：确认 LSPosed 已启用 PureRide、作用域勾了 **PureRide 自身**；保存后重新打开 PureRide，必要时在 LSPosed 里重新优化。
- **某应用一直「待激活」**：确认作用域勾了该应用；打开它一次；仍不行就在 LSPosed 里对该应用重新优化后再打开，并回「日志」页看是否有「激活」记录。
- **升级后显示「模块已更新」**：旧版本的激活记录被判为过期，重新打开目标应用即可重新回报。
- **改了开关但应用没变化**：确认该应用处于「已启用」且已生效；切回该应用或重新打开；日志页能看到对应「栏目 / 广告 / 弹窗」命中记录。
- 模块只改界面显示，不拦截网络请求、不模拟定位、不修改车辆数据。

---

## 九、构建

需要 JDK 17+、Android SDK Platform 34、Gradle 8.x（AGP 8.5.2）：

```bash
gradle assembleRelease
```

或在 Android Studio 中打开工程根目录，等待 Sync 完成后 Build → Generate Signed APK。

- 产物：`app/build/outputs/apk/release/app-release.apk`
- 签名从本地 `local.properties` 读取：`PURERIDE_STORE_FILE`、`PURERIDE_STORE_PASSWORD`、`PURERIDE_KEY_ALIAS`、`PURERIDE_KEY_PASSWORD`；未配置时产出未签名 release 包。`keystore/` 与 `local.properties` 不进仓库。
- Xposed API 以 `compileOnly` 方式由 `app/libs/xposed-api.jar` 提供，不打进 APK；`packagingOptions` 排除 `META-INF/xposed/**` 与 `de/**`，走 `assets/xposed_init` 旧式入口。
- 本机离线编译时用 `gradle --offline assembleRelease -x lintVitalAnalyzeRelease -x lintVitalRelease`。

工程结构：

```text
app/src/main/java/com/pureride/
├── ModuleMain.java          模块入口：生命周期监听、配置分发、自身作用域探针
├── PrefsGate.java           配置拉取广播应答
├── HookReportReceiver.java  接收 SELF / ACTIVATED / REPORT 广播
├── core/                    AppDefs（三个应用定义）、Prefs（配置读写与推送）
├── hook/                    ConfigBridge、HookUtil、TabSlim、NinebotHook、NiuHook、TailgHook
├── util/                    ActivationMark、SelfProbe、HookStatus、LsposedStatus
└── shell/ui/                MIUIX 界面（MainActivity、HomePage、AppsPage、AppDetailPage、LogsPage、SettingsPage 等）
```

---

## 十、更新日志与许可

- 更新日志：[CHANGELOG.md](CHANGELOG.md)
- 作者：GitHub [@beikehanxiao](https://github.com/beikehanxiao)　酷安 [@40130568](https://www.coolapk.com/u/40130568)
- 仓库：[beikehanxiao/PureRide](https://github.com/beikehanxiao/PureRide)

仅供学习交流，使用风险自负。修改和分发请保留出处。
