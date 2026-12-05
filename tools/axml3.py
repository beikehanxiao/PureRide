#!/usr/bin/env python3
"""AXML(二进制 AndroidManifest.xml) 生成器 —— 严格按 AOSP ResXMLTree 布局。"""
import struct

UTF8_FLAG = 0x100
TYPE_REFERENCE = 0x01
TYPE_STRING = 0x03
TYPE_INT_DEC = 0x10
TYPE_INT_BOOLEAN = 0x12
ANDROID_NS = 'http://schemas.android.com/apk/res/android'
NO = 0xFFFFFFFF


def enc_len(n):
    if n > 0x7F:
        return bytes([0x80 | (n >> 8), n & 0xFF])
    return bytes([n])


def string_pool(strings):
    """UTF-16 字符串池（与 aapt 产出一致）。"""
    data = bytearray()
    offs = []
    for s in strings:
        offs.append(len(data))
        b = s.encode('utf-16-le')
        data += struct.pack('<H', len(s)) + b + b'\x00\x00'
    while len(data) % 4:
        data += b'\x00'
    hdr = 28
    start = hdr + 4 * len(strings)
    size = start + len(data)
    out = bytearray()
    out += struct.pack('<HHI', 0x0001, hdr, size)
    out += struct.pack('<II', len(strings), 0)
    out += struct.pack('<II', 0, start)
    out += struct.pack('<I', 0)
    for o in offs:
        out += struct.pack('<I', o)
    out += data
    return bytes(out), size


RES_IDS = {}

# 需要声明的 LSPosed 作用域（每项单独成一条 meta-data）
SCOPE_PACKAGES = ['cn.ninebot.ninebot', 'com.niu.cloud']

# android 框架属性名 -> 资源 id（写进 resourceMap，供系统识别 android:name 等）
ATTR_IDS = {
    'name': 0x01010003,
    'label': 0x01010001,
    'icon': 0x01010002,
    'roundIcon': 0x0101052c,
    'theme': 0x01010000,
    'exported': 0x01010010,
    'allowBackup': 0x01010280,
    'supportsRtl': 0x010103af,
    'value': 0x01010024,
    'minSdkVersion': 0x0101020c,
    'targetSdkVersion': 0x01010270,
    'versionCode': 0x0101021b,
    'versionName': 0x0101021c,
    'requestLegacyExternalStorage': 0x01010691,
}


class AX:
    def __init__(self):
        self.strings = []
        self.idx = {}
        self.chunks = []

    def sid(self, s):
        if s in self.idx:
            return self.idx[s]
        i = len(self.strings)
        self.idx[s] = i
        self.strings.append(s)
        return i

    def ns(self, kind, prefix, uri):
        self.sid(prefix)
        self.sid(uri)
        self.chunks.append(('NS', (kind, prefix, uri)))

    def start(self, tag, attrs):
        self.sid(tag)
        for (ns, name, vt, val) in attrs:
            if ns:
                self.sid(ns)
            self.sid(name)
            if vt == TYPE_STRING and not str(val).startswith('@'):
                self.sid(str(val))
        self.chunks.append(('START', (tag, attrs)))

    def end(self, tag):
        self.sid(tag)
        self.chunks.append(('END', (tag, [])))

    # -------- 序列化
    def emit_ns(self, kind, prefix, uri):
        self.out += struct.pack('<HHI', kind, 16, 24)
        self.out += struct.pack('<II', NO, NO)       # lineNumber / comment
        self.out += struct.pack('<II', self.sid(prefix), self.sid(uri))

    def emit_node(self, kind, tag, attrs):
        # ResXMLTree_node(16) + ResXMLTree_attrExt(20) + attrs
        # node: type(2) headerSize(2) size(4) lineNumber(4) comment(4)
        # attrExt: ns(4) name(4) attributeStart(2) attributeSize(2)
        #         attributeCount(2) idIndex(2) classIndex(2) styleIndex(2)
        size = 16 + 20 + 20 * len(attrs)
        self.out += struct.pack('<HHI', kind, 16, size)
        self.out += struct.pack('<II', 1, NO)              # lineNumber / comment
        self.out += struct.pack('<II', NO, self.sid(tag))  # ns(None) / name
        self.out += struct.pack('<HHHHHH', 20, 20, len(attrs), 0, 0, 0)
        for (ns, name, vt, val) in attrs:
            ns_i = NO if not ns else self.sid(ns)
            nm_i = self.sid(name)
            raw = NO
            data = 0
            out_vt = vt
            if vt == TYPE_STRING:
                sv = str(val)
                if sv.startswith('@'):
                    if sv not in RES_IDS:
                        raise KeyError('unresolved resource ref: ' + sv)
                    # 资源引用必须写成 TYPE_REFERENCE(0x01)，
                    # 用 TYPE_STRING 写的话系统会当成普通字符串，读不到图标/主题。
                    data = RES_IDS[sv]
                    raw = NO
                    out_vt = TYPE_REFERENCE
                else:
                    data = self.sid(sv)
                    raw = data
            elif vt == TYPE_INT_DEC:
                data = int(val) & 0xFFFFFFFF
            elif vt == TYPE_INT_BOOLEAN:
                data = 0xFFFFFFFF if (val is True or val == 'true') else 0
            self.out += struct.pack('<III', ns_i, nm_i, raw)
            self.out += struct.pack('<HBBI', 8, 0, out_vt, data)

    def build(self):
        self.out = bytearray()
        for kind, payload in self.chunks:
            if kind == 'NS':
                self.emit_ns(*payload)
            elif kind == 'START':
                self.emit_node(0x0102, *payload)
            else:
                self.emit_node(0x0103, *payload)
        pool, _ = string_pool(self.strings)
        # ResXMLTree_resourceMap：必须与字符串池一一对应（非属性填 0）
        size = 8 + 4 * len(self.strings)
        resmap = struct.pack('<HHI', 0x0180, 8, size)
        for name in self.strings:
            resmap += struct.pack('<I', ATTR_IDS.get(name, 0))
        body = pool + resmap + bytes(self.out)
        return struct.pack('<HHI', 0x0003, 8, 8 + len(body)) + body


def manifest():
    a = AX()
    A = ANDROID_NS
    a.ns(0x0100, 'android', A)
    a.start('manifest', [
        (None, 'package', TYPE_STRING, 'com.pureride'),
        (A, 'versionCode', TYPE_INT_DEC, 2),
        (A, 'versionName', TYPE_STRING, '1.1'),
    ])
    a.start('uses-sdk', [
        (A, 'minSdkVersion', TYPE_INT_DEC, 26),
        (A, 'targetSdkVersion', TYPE_INT_DEC, 34),
    ])
    a.end('uses-sdk')
    for perm in [
        'android.permission.READ_EXTERNAL_STORAGE',
        'android.permission.WRITE_EXTERNAL_STORAGE',
        'android.permission.MANAGE_EXTERNAL_STORAGE',
        'com.niu.cloud.permission.PROCESS_PUSH_MSG',
    ]:
        if perm.startswith('com.'):
            continue
        a.start('uses-permission', [(A, 'name', TYPE_STRING, perm)])
        a.end('uses-permission')
    a.start('application', [
        (A, 'allowBackup', TYPE_INT_BOOLEAN, False),
        # targetSdk>=30 时也能用旧式存储权限写 /sdcard（Android 11 仍认可该开关）
        (A, 'requestLegacyExternalStorage', TYPE_INT_BOOLEAN, True),
        (A, 'icon', TYPE_STRING, '@mipmap/ic_launcher'),
        (A, 'roundIcon', TYPE_STRING, '@mipmap/ic_launcher'),
        (A, 'label', TYPE_STRING, '@string/app_name'),
    ])
    a.start('activity', [
        (A, 'name', TYPE_STRING, 'com.pureride.ui.MainActivity'),
        (A, 'exported', TYPE_INT_BOOLEAN, True),
        (A, 'label', TYPE_STRING, '@string/app_name'),
    ])
    a.start('intent-filter', [])
    a.start('action', [(A, 'name', TYPE_STRING, 'android.intent.action.MAIN')])
    a.end('action')
    a.start('category', [(A, 'name', TYPE_STRING, 'android.intent.category.LAUNCHER')])
    a.end('category')
    a.end('intent-filter')
    a.end('activity')

    desc = '路远心净，风起即骋。'
    for name, val, t in [
        ('xposedmodule', 'true', TYPE_INT_BOOLEAN),
        ('xposeddescription', desc, TYPE_STRING),
        ('xposedminversion', 93, TYPE_INT_DEC),
        ('xposedsharedprefs', 'true', TYPE_INT_BOOLEAN),
    ]:
        a.start('meta-data', [(A, 'name', TYPE_STRING, name), (A, 'value', t, val)])
        a.end('meta-data')
    # 作用域：LSPosed 只解析「一条」xposedscope（重复 meta-data 会被系统去重，
    # 只剩第一条），因此多个包必须用分号写在同一行里。
    a.start('meta-data', [
        (A, 'name', TYPE_STRING, 'xposedscope'),
        (A, 'value', TYPE_STRING, ';'.join(SCOPE_PACKAGES)),
    ])
    a.end('meta-data')
    a.end('application')
    a.end('manifest')
    a.ns(0x0101, 'android', A)
    return a.build()


if __name__ == '__main__':
    import sys
    data = manifest()
    open(sys.argv[1], 'wb').write(data)
    print('manifest=%d' % len(data))
