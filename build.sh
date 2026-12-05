#!/bin/sh
# PureRide 一键构建：编译 → dex → 图标/资源 → 打包 → v1+v2 签名
set -e
ROOT=/data/local/tmp/eta/pureride
TOOLS=/workspace/ninebot/tools
BUILD=$ROOT/build
PKG=com.pureride

echo "[1/7] 编译 Xposed API 占位"
rm -rf "$BUILD/stubcls" "$BUILD/stubjar"
mkdir -p "$BUILD/stubcls" "$BUILD/stubjar"
javac -source 8 -target 8 -nowarn -encoding UTF-8 \
    -classpath "$TOOLS/android.jar" -d "$BUILD/stubcls" \
    $(find "$ROOT/stub" -name '*.java') 2>&1 | grep -v 'bootstrap\|^Note' || true
(cd "$BUILD/stubcls" && zip -q -r ../stubjar/xposed-stub.jar .)

echo "[2/7] 编译模块"
rm -rf "$BUILD/appcls"
mkdir -p "$BUILD/appcls"
javac -source 8 -target 8 -nowarn -encoding UTF-8 \
    -classpath "$TOOLS/android.jar:$BUILD/stubjar/xposed-stub.jar" -d "$BUILD/appcls" \
    $(find "$ROOT/app/src/main/java" -name '*.java') 2>&1 | grep -v 'bootstrap class path\|^Note' || true

# 硬校验：入口类必须编译出来，否则打出的包无法被 LSPosed 加载
if [ ! -f "$BUILD/appcls/com/pureride/ModuleMain.class" ]; then
    echo "ERROR: ModuleMain.class 未生成，编译有错误" >&2
    exit 1
fi

echo "[3/7] 生成 dex"
rm -rf "$BUILD/dex"
mkdir -p "$BUILD/dex"
java -cp "$TOOLS/r8.jar" com.android.tools.r8.D8 --min-api 26 \
    --lib "$TOOLS/android.jar" --lib "$BUILD/stubjar/xposed-stub.jar" \
    --output "$BUILD/dex" $(find "$BUILD/appcls" -name '*.class')

if ! grep -aq 'Lcom/pureride/ModuleMain;' "$BUILD/dex/classes.dex"; then
    echo "ERROR: ModuleMain 未打进 dex" >&2
    exit 1
fi

echo "[4/7] 检查图标"
# 图标已由设计稿导入（ic_launcher_*.png），不再脚本生成
if [ ! -f "$ROOT/app/src/main/res/drawable/ic_launcher_192.png" ]; then
    echo "ERROR: 缺少 ic_launcher_192.png" >&2
    exit 1
fi

echo "[5/7] 生成资源表 / Manifest"
# 先建资源表拿到 drawable 的 resId，再生成 Manifest
python3 -c "
import sys; sys.path.insert(0,'$ROOT/tools')
import arsc3, axml3, json
data, ids = arsc3.build('$PKG',
    [('app_name','PureRide')],
    mipmaps=[('ic_launcher','res/mipmap-xxxhdpi/ic_launcher.png')])
open('$BUILD/resources.arsc','wb').write(data)
# 把资源 id 提供给 AXML 生成器
# Manifest 里写的是 @drawable/xxx / @string/xxx，这里建立对应键
for name, rid in ids.items():
    axml3.RES_IDS['@drawable/' + name] = rid
    axml3.RES_IDS['@mipmap/' + name] = rid
    axml3.RES_IDS['@string/' + name] = rid
# 框架主题（Theme.Material.Light.NoActionBar 的真实资源 id）
axml3.RES_IDS['@android:style/Theme.Material.Light.NoActionBar'] = 0x01030237
open('$BUILD/AndroidManifest.xml','wb').write(axml3.manifest())
print('arsc ok', {k:hex(v) for k,v in ids.items()})
"

echo "[6/7] 打包"
rm -rf "$BUILD/apk" "$BUILD/raw.apk" "$BUILD/u.apk" "$BUILD/PureRide.apk"
mkdir -p "$BUILD/apk/assets" "$BUILD/apk/res/mipmap-xxxhdpi"

cp "$BUILD/dex/classes.dex" "$BUILD/AndroidManifest.xml" "$BUILD/resources.arsc" "$BUILD/apk/"
cp "$ROOT/app/src/main/assets/xposed_init" "$BUILD/apk/assets/"
# 图标规格：界面 Logo 与桌面图标共用
# 收款码
cp "$ROOT/app/src/main/assets/donate_wechat.jpg" "$BUILD/apk/assets/" 2>/dev/null || true
cp "$ROOT/app/src/main/assets/donate_alipay.jpg" "$BUILD/apk/assets/" 2>/dev/null || true

# 不要加 META-INF/xposed/ 目录：
# 一旦存在，LSPosed 会走新式加载路径，该路径要求把模块里的 de.robv.* 引用
# 替换成它内部的混淆类名（crl.X.GMlpv...），自编 dex 无法匹配，
# 结果是 ClassNotFoundException: com.pureride.ModuleMain，模块整体失效。
# 推荐作用域改由 manifest 的多条 xposedscope 提供。

# 图标：用 192px 作为唯一的 ic_launcher.png（系统会缩放）
cp "$ROOT/app/src/main/res/mipmap-xxxhdpi/ic_launcher.png" \
   "$BUILD/apk/res/mipmap-xxxhdpi/ic_launcher.png"

(cd "$BUILD/apk" && rm -f "$BUILD/raw.apk" \
    && zip -q -r -9 -0 "$BUILD/raw.apk" resources.arsc \
    && zip -q -r -9 "$BUILD/raw.apk" .)

# targetSdk>=30 要求 resources.arsc 不压缩且 4 字节对齐
python3 "$ROOT/tools/align.py" "$BUILD/raw.apk" "$BUILD/u.apk"

echo "[7/7] 签名"
jarsigner -keystore "$BUILD/ks.jks" -storepass ninebot123 -keypass ninebot123 \
    -sigalg SHA256withRSA -digestalg SHA-256 "$BUILD/u.apk" ninebotslim >/dev/null 2>&1

mkdir -p "$BUILD/signcls"
javac -nowarn -cp "$TOOLS/apksig.jar" -d "$BUILD/signcls" "$ROOT/tools/Sign.java" 2>&1 | head -3 || true
java --add-exports java.base/sun.security.x509=ALL-UNNAMED \
     --add-exports java.base/sun.security.pkcs=ALL-UNNAMED \
     -cp "$TOOLS/apksig.jar:$BUILD/signcls" Sign \
     "$BUILD/u.apk" "$BUILD/PureRide.apk" "$BUILD/ks.jks" ninebot123 ninebot123 ninebotslim

unzip -l "$BUILD/PureRide.apk"
