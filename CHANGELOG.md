# 鏇存柊鏃ュ織

# 更新日志

## 1.7（versionCode 8）

### 修复：拨开关时的轻微抖动

1.6 只是把滚动位置事后拉回来，但界面仍然是整页重建：`contentBox` 里的 `ScrollView`
被换成一个新的，先按 y=0 画了一帧，随后 `post` 才滚回原位 —— 这一帧就是看到的轻微抖动。
拨一次开关还会顺带重建顶部标题区，测量、布局、绘制全部重来一遍。

### 改动

- `commit()` 只保存配置，**不再重建界面**：被拨动的那个开关自身已经切换好状态，
  没有别的元素依赖它的变化，所以整页重建是多余的。
- 新增 `commitAndRender()`：只有「应用总开关」这种会增减整块行（栏目列表 / 精简项）
  的操作才重建，并且仍然保留滚动位置。
- 拨动栏目开关、精简项开关时不再触发任何测量 / 布局，画面完全静止，只看到开关本体变化。

# 更新日志

## 1.6（versionCode 7）

### 修复：拨动九号相关开关时，页面会突然弹回最上方

`commit()` 每次都调用 `render()` 整页重建：`contentBox` 里的 `ScrollView` 被换成一个新的，
滚动位置自然从 0 开始。所以只要在「应用」页往下滚一点去拨九号的开关，界面立刻回到顶部。

另外首页每 3 秒刷新一次 LSPosed 状态，也在无条件重建整页，
在「概览」页往下滑时同样会被拽回顶部。

### 改动

- `render()` 拆成 `render(boolean keepScroll)`：
  - 拨开关（`commit()`）、状态刷新、首页「刷新」按钮传 `true` —— 重建前记下 `ScrollView.getScrollY()`，
    重建后 `post` 回滚到原位置；
  - 切换底部 tab（概览 / 应用 / 设置）传 `false` —— 换页回到顶部，符合预期。
- 新增 `sameStatus()`：3 秒轮询拿到相同状态时不再重建界面，只在
  「首次解析完成 / 连接状态变化 / 版本或模块数变化」时才刷新，去掉无谓的整页重绘与闪烁。

## 1.5（versionCode 6）

### 修复：底栏栏目开关不生效，底栏始终停在默认的两项

三个独立原因叠在一起，任何一个都足以让开关看起来「完全没用」。

**1. 配置只走 XSharedPreferences，读不到就静默回退默认值**

模块设置写在 `pureride_prefs` 里，目标进程用 `XSharedPreferences` 跨进程读取。
部分机型上目标进程读不到这个文件，`getAll()` 返回空，
代码于是回退到 `AppDefs.defaultConfig()` —— 而默认值恰好只保留两个栏目。
表现就是：底栏永远两项，界面上怎么调都没反应。

**2. ConfigBridge 初始化拿到 null Context**

`Application.attach` 之后立刻初始化配置桥，内部用 `ctx.getApplicationContext()` 取上下文。
这一瞬间 `LoadedApk` 还没把 Application 记录下来，该调用返回 `null`，
于是本地缓存读取、推送接收器注册、启动拉取全部抛 `NullPointerException`，
三条通道同时空转：

```
PureRide-Bridge: 读本地缓存失败: NullPointerException ...
PureRide-Bridge: 注册推送接收器失败: NullPointerException ...
PureRide-Bridge: 拉取配置失败: NullPointerException ...
```

改为直接使用传入的 `Application` 对象（它本身就是 `Context`）。

**3. 底栏逻辑写死了必须保留的栏目，且隐藏不可逆**

- 九号写死保留「设备 / 我的」，小牛写死保留「车况 / 我的」，这两个开关天然无效；
- 小牛隐藏栏目时把宽高改成 0 并禁用控件，重新打开时只恢复可见性，
  宽高仍是 0 —— 开关打开了，栏目还是看不见；
- 九号没有可见性守卫，应用在数据加载完成后会自己把栏目刷回来。

### 改动

- **新增 `ConfigBridge`**：目标进程侧三条通道 —— 本地缓存（重启不丢）、
  模块显式广播推送（改完即刻生效）、启动时有序广播拉取（冷启动也能拿到）。
  不再单点依赖 LSPosed 的跨进程 pref。
- **新增 `PrefsGate`**：模块侧应答目标应用的配置请求（manifest 注册的广播接收器）。
- **新增 `TabSlim`**：两个应用的底栏藏显统一到这里。
  - 不写死任何「必须保留」的栏目，每个开关真的控制一个栏目；
  - 隐藏前记录原始宽 / 高 / 权重 / 启用状态，重新打开按原值还原；
  - 先按 `BottomBarLayout` 容器找，找不到退化为整棵视图树按资源 id 找，
    并隐藏条目所在的那一层容器；
  - `View.setVisibility` 守卫，拦住应用自己把已关掉的栏目重新显示出来。
- **`Prefs`**：新增 `encode` / `decode`（URL 编码的 key=value，广播载荷）与 `isKnown()`。
  读不到配置时不再假装「默认值就是用户的设置」—— 配置未知时底栏精简什么都不做，
  让应用保持原样。

### 验证

真机 Android 17 / KernelSU + LSPosed：

```
PureRide-Bridge: 收到配置（推送，9 项）
PureRide-Ninebot: [tab] 商城 底栏入口
PureRide-Ninebot: [tab] 服务 底栏入口
PureRide-Bridge: 收到配置（拉取，9 项）
```

设置 `ninebot_tabs=device,moment,mine`（九号保留设备 / 发现 / 我的）、
`niu_tabs=main_buttom_state,main_buttom_bbs,main_buttom_mall`（小牛保留车况 / 社区 / 牛市），
两个应用的底栏与实际设置完全一致。

## 1.1

首个公开版本：九号出行 / 小牛电动广告与运营弹窗拦截、底栏栏目精简。
