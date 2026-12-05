# PureRide

Xposed/LSPosed 模块，作用域：九号出行（`cn.ninebot.ninebot`）+ 小牛电动（`com.niu.cloud`）。

包名 `com.pureride`，入口 `com.pureride.ModuleMain`，当前 versionCode 2 / versionName 1.1。

## 功能改动记录

按需求只改了两处，其他逻辑一律未动：

1. **应用名**：`PureRide净骋` → `PureRide`（`res/values/strings.xml` 的 `app_name`，主界面大标题也已同步）
2. **图标统一**：桌面图标与界面 Logo 都用定稿图 `ic192.png`（蓝色小狼圆形头像，192×192）

## 目录

```
app/src/main/java/com/pureride/     Java 源码
    ModuleMain.java                  Xposed 入口
    core/    Prefs, AppDefs
    hook/    NinebotHook, NiuHook, AppHooker, HookRegistry, HookUtil
    ui/      MainActivity, MonetPalette, Widgets
    util/    LsposedProbe, ActivationStatus
app/src/main/AndroidManifest.xml    标准可编译 manifest（推荐用这个）
app/src/main/res/values/strings.xml app_name = PureRide
app/src/main/res/mipmap-*/          五档密度图标（与 ic192 同一张，系统自行缩放）
app/src/main/assets/                xposed_init + 打赏码
app/libs/xposed-api.jar             Xposed API（compileOnly，不打进 APK）
stub/                               Xposed API 占位编译用
tools/                              手写 arsc / axml 生成器，签名与对齐脚本
build.sh                            原一键构建脚本（依赖手写生成器，当前有缺陷）
```

## 构建

准备 JDK 17+ 与 Android SDK（compileSdk 34），然后在工程根目录：

```bash
gradle assembleRelease
```

产物：`app/build/outputs/apk/release/app-release.apk`

### 本地配置（local.properties）

`local.properties` 不进仓库，需要自己建一个，内容形如：

```properties
sdk.dir=C\:\\Users\\you\\AppData\\Local\\Android\\Sdk
PURERIDE_STORE_FILE=../keystore/ks.jks
PURERIDE_STORE_PASSWORD=你的store密码
PURERIDE_KEY_ALIAS=你的别名
PURERIDE_KEY_PASSWORD=你的key密码
```

没配签名时 `assembleRelease` 仍能产出**未签名**的 APK，需要自己用 apksigner 签。
签名密钥库（`ks.jks`）不随仓库提供。

### 手写构建（不推荐，仅备查）

```bash
sh build.sh      # 需要 javac / java / r8.jar / android.jar / apksig.jar / python3
```

依赖 `tools/gen_arsc.py` 与 `tools/axml3.py`。**这两个脚本产出的包在 HyperOS 上资源表被判不可用**，
详见下文。

## 问题记录：手写 arsc 不可靠

### 现象

- 桌面图标：**棕色网格底 + 白色安卓机器人**（系统默认图标）
- 应用名：显示 **`com.pureride`**（包名），不是 `PureRide`
- 系统日志：`hyper_theme: activity label not found [not-found]: pkg=com.pureride`

这是 PMS 完全没读到资源表时的兜底行为：名字取包名、图标取默认机器人。
旁边的 Rain 模块（`love.nairain.hook`）显示正常，说明不是桌面主题或图标包的问题。

### 已经试过并排除的修改

| 序号 | 改动 | 结果 |
|---|---|---|
| 1 | `ResTable_package` headerSize 288 → 284 | 失败（真实 APK 本来就是 288，改回） |
| 2 | typeId 按 AOSP 标准（string=18, mipmap=15） | 失败 |
| 3 | `ResTable_config` size 28 → 64（headerSize 48 → 84） | 失败 |
| 4 | 字符串池 UTF-8(flags=0x100) → UTF-16(flags=0x0) | 失败 |
| 5 | typeStrings 只写实际类型，去掉 16 个空 chunk | 失败 |

每次都能通过 apktool 反编译验证（strings.xml 正确输出 `PureRide`，public.xml 输出正确 id），
但系统始终读不到。

### 结论

**手写 arsc 这条路不可靠，继续逐个字段试探收益很低。** 问题出在原生 C++ `ResTable` 的严格解析上，
而 apktool（Java）解析宽松，所以一直给出"看起来正常"的假信号。

**推荐路线**：用 Gradle + aapt2 重新打包，一次做对，不再手写 arsc。

如果必须在设备上打（没有 Android SDK），那需要一份 **ARM64 版 aapt2**：
从 https://dl.google.com/dl/android/maven2/com/android/tools/build/aapt2/ 下载 `aapt2-*-linux.jar`，
里面含各架构二进制；`tools/` 下现存的 `aapt2` 是 **x86-64**，设备执行报 `Exec format error`。

## 签名

签名信息通过 `local.properties` 提供（见上文），密钥库本身不随仓库发布。
用同一份密钥签出的包可以直接覆盖安装既有版本，换密钥则必须先卸载旧版。

## 注意

- **不要**在 APK 里加 `META-INF/xposed/` 目录。一旦存在，LSPosed 会走新式加载路径，
  要求把模块里的 `de.robv.*` 引用替换成它内部的混淆类名，自编 dex 对不上就会
  `ClassNotFoundException: com.pureride.ModuleMain`，模块整体失效。
  作用域改由 manifest 的 `xposedscope` 提供（多个包用分号写在同一行）。
- `xposedscope` 只解析一条 meta-data，重复写会被系统去重只剩第一条。

## 许可

仅供学习交流，使用风险自负。
