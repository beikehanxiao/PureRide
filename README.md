# PureRide

路远心净，风起即骋。

一个基于 LSPosed/Xposed 的骑行应用净化模块，同时作用于**九号出行**与**小牛电动**，帮你留住想要的底部栏目、屏蔽不想看的内容。

Xposed / LSPosed 模块，用来精简两电动车 App 的底部栏目、顺手挡掉开屏广告和运营弹窗。

- 包名：`com.pureride`
- 入口：`com.pureride.ModuleMain`
- 版本：versionCode 6 / versionName 1.5
- 最低系统：Android 8.0（minSdk 26），targetSdk 34
- Xposed API：`xposedminversion 93`

---

## 一、作用域

模块只对下面两个包生效，别的不碰：

| 应用 | 包名 |
|---|---|
| 九号出行 | `cn.ninebot.ninebot` |
| 小牛电动 | `com.niu.cloud` |

作用域写在 manifest 的 `xposedscope` 里（多个包用分号写在同一行）：

```xml
<meta-data android:name="xposedscope"
           android:value="cn.ninebot.ninebot;com.niu.cloud" />
```

在 LSPosed 里启用 PureRide 后，作用域里勾上这两个应用即可。

---

## 二、作用范围

### 九号出行（`cn.ninebot.ninebot`）

| 位置 | 说明 |
|---|---|
| 底部栏 `BottomBarLayout` | 五个条目：`device` 设备 / `moment` 发现 / `shop` 商城 / `service` 服务 / `mine` 我的 |
| 新手引导遮罩 | `startGuideTipsView`、`ivTipsbg`、`btnNext`、`tvSkip` |
| 发现页引导 | `container_discover_hint`、`tv_discover_hint` |
| 运营页面 | `cn.ninebot.moment.question.*` 问卷/话题推广页 |
| 广告页 | `*.mainshell.AdDisplayActivity` 启动广告 |
| 权益页 | `*.account.accountmanager.UserRightsCenterActivity` |
| 其他运营页 | `*.moment.tab.TabAdjustActivity` |

应用是网易易盾加固，业务 dex 运行时才解密，所以 hook 采用延迟安装；主界面不走 `setContentView(View)`，底栏靠视图树监听捕捉。

### 小牛电动（`com.niu.cloud`）

| 位置 | 说明 |
|---|---|
| 底部栏 `BottomBarLayout` | 四个条目：`main_buttom_state` 车况 / `main_buttom_bbs` 社区 / `main_buttom_mall` 牛市 / `main_buttom_my_info` 我的 |
| 开屏页 | `com.niu.cloud.launch.WelComeActivity`，广告控件 `adsImgView`、`skipAdsBtn` |
| 首页弹窗 | `main_story_dialog`、`main_treasure_luck_dialog`、`main_treasure_surprise_dialog`、`main_image_dialog` |
| 社区 Banner | `bbsGroupHomeAdsBanner*` 系列 |
| 运营浮层 | `PopupWindow` 形式的推广层 |
| 异步插入的广告 | 布局 `inflate` 出来后按资源 id 清理 |

小牛没有接第三方广告 SDK，广告全走自家接口，只能在运行时拦截。

---

## 三、特性

**安全第一**
- 只改 `View` 的可见性和布局权重，不碰业务方法、不改返回值、不伪造数据
- 兜底保留：九号的「设备 / 我的」、小牛的「车况 / 我的」在代码里写死不参与隐藏，界面也拦着不让关到零

**改完即生效**
- 配置写在 LSPosed 共享 SharedPreferences（`xposedsharedprefs=true`），改动下一次界面刷新就吃到，不用重启手机
- 目标应用每次 `onResume` / 布局变化都会重新应用一遍，退出重进不会失效

**多手段兜底**
- 小牛底栏会自己把条目重新 `setVisibility(VISIBLE)`，所以在 setter 层直接改参数为 `GONE`
- 隐藏掉的 tab 若被点到，点击事件在容器层直接吞掉
- 弹窗在 `Dialog.show` 时判断类名与内部控件，命中就显示后立刻关掉（不拦 `show`，避免 Dialog 状态错乱）
- 开屏广告异步加载，进入开屏页后最多盯 5 秒（每 250ms 扫一次），之后放手不拖慢启动

**界面**
- 莫奈取色（Android 12 动态主题），跟随系统深浅色
- 概览页实时显示 LSPosed 连接状态、框架版本、API、已装/已启用模块数，3 秒轮询一次，在 LSPosed 里开关模块不用重进 App
- 底部三栏：概览 / 应用 / 设置

**干净**
- manifest 里只声明了外部存储的读 / 写 / 管理权限，没有网络权限；模块不联网、不统计、不接第三方 SDK
- 不在 APK 里放 `META-INF/xposed/`，走旧式加载入口，避免 LSPosed 新式路径要求替换混淆类名的问题

**好扩展**
- 加新应用只需两步：`AppDefs` 里加一条 `AppDef`，`HookRegistry` 里注册对应 `Hooker`，界面和配置读写会自动跟上

---

## 四、功能

### 九号出行

| 功能 | 默认 | 说明 |
|---|---|---|
| 启用该应用的精简 | 开 | 关掉后这个应用完全不处理 |
| 隐藏新手引导 | 开 | 只处理引导遮罩和「发现」跳转角标，不含车辆信息 |
| 拦截运营页面 | 开 | 问卷/话题推广、权益中心等页面进入即关闭 |
| 跳过开屏广告 | 开 | 进启动广告页立即跳过 |
| 保留的底部栏目 | 设备、我的 | 发现 / 商城 / 服务 可自行关掉 |

### 小牛电动

| 功能 | 默认 | 说明 |
|---|---|---|
| 启用该应用的精简 | 开 | 关掉后这个应用完全不处理 |
| 移除广告 | 开 | 开屏广告、社区 Banner、异步插入的广告视图 |
| 拦截推广弹窗 | 开 | 首页活动弹窗、抽奖/惊喜弹窗、运营浮层 |
| 保留的底部栏目 | 车况、我的 | 社区 / 牛市 可自行关掉 |

---

## 五、安装与使用

1. 手机已装 LSPosed（或兼容的 Xposed 框架）
2. 安装 PureRide，在 LSPosed 里启用，作用域勾选「九号出行」和「小牛电动」
3. 打开 PureRide：「应用」页里选择要保留的底部栏目、开关各项精简
4. 重新打开目标应用，改动生效

模块界面顶部会显示 LSPosed 是否已连接；没连上时所有 hook 都不会生效。

---

## 六、构建

准备 JDK 17+ 与 Android SDK（compileSdk 34），在工程根目录：

```bash
gradle assembleRelease
```

产物：`app/build/outputs/apk/release/app-release.apk`

签名信息从 `local.properties` 读取（该文件不进仓库）：

```properties
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
PURERIDE_STORE_FILE=../keystore/ks.jks
PURERIDE_STORE_PASSWORD=你的store密码
PURERIDE_KEY_ALIAS=你的别名
PURERIDE_KEY_PASSWORD=你的key密码
```

没有配置签名时仍能产出未签名的 release 包，需要自己用 apksigner 签名。

---

## 七、已知限制

- 广告和弹窗是按控件 id / 类名特征拦的，目标应用大版本更新后可能需要补新的 id
- 开屏广告只处理自家接口下发的，不涉及第三方 SDK
- 模块不改网络请求，不模拟定位，不修改车辆数据
- 九号的加固会延迟解密 dex，首次进入应用时 hook 生效可能略晚于启动

---

## 八、参考

- 作者主页：https://github.com/beikehanxiao
- 开源仓库：https://github.com/beikehanxiao/PureRide
- 酷安：https://www.coolapk.com/u/40130568

## 许可

仅供学习交流，使用风险自负。修改和分发请保留出处。

## ✨ 特性

- 双应用支持：九号出行 `cn.ninebot.ninebot` + 小牛电动 `com.niu.cloud`
- 主界面随 LSPosed 连接状态自动变色（激活绿色 / 未激活灰白）
- 应用页可自由勾选要保留的底部栏目
- 完全免费、无广告；如果替你省下了时间，欢迎随意打赏

## 📦 作用域

| 应用 | 包名 |
|---|---|
| 九号出行 | `cn.ninebot.ninebot` |
| 小牛电动 | `com.niu.cloud` |

## 🔧 构建

推荐使用 Gradle + Android SDK 打包（会产生标准合规的资源表）：

```bash
./gradlew assembleRelease

## 许可

仅供学习交流，使用风险自负。
