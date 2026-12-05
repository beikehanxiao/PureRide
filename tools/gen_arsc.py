#!/usr/bin/env python3
# -*- coding: utf-8 -*-
"""
PureRide resources.arsc 生成器（手写版，当前有问题，见 README）

用法：
    python3 gen_arsc.py <输出路径>

产物：
    resources.arsc

已知问题：这份手写生成器产出的 arsc 在 HyperOS 上被 PMS 判为不可用，
表现是桌面图标显示默认机器人、应用名显示包名 com.pureride。
apktool 能正常反编译（Java 侧解析宽松），但原生 C++ ResTable 不认。
"""
import struct
import sys

# ---------------------------------------------------------------------------
# ResTable_config
# ---------------------------------------------------------------------------
# 必须 64 字节（size=0x40）。28 是 AOSP 早期老格式，真实 APK 全是 64。
# 写 28 会让 ResTable_type.headerSize 变成 48 而不是 84，
# 原生 C++ ResTable 按 64 读 config 会把 entriesStart 算错 → 条目定位错乱。
# 全 0 = 任意密度 / 任意语言，等于无修饰的默认值。
CONFIG = struct.pack("<I", 64) + b"\x00" * 60

# ---------------------------------------------------------------------------
# 类型编号
# ---------------------------------------------------------------------------
# AOSP 固定顺序，原生 ResTable 用它把 ResId 的 typeId 段映射到类型。
STANDARD_TYPE_NAMES = {
    1: "anim", 2: "animator", 3: "array", 4: "attr", 5: "bool",
    6: "color", 7: "dimen", 8: "drawable", 9: "font", 10: "id",
    11: "integer", 12: "interpolator", 13: "layout", 14: "menu",
    15: "mipmap", 16: "plurals", 17: "raw", 18: "string", 19: "style",
    20: "styleable", 21: "xml",
}

TYPE_DRAWABLE = 8
TYPE_MIPMAP = 15
TYPE_STRING = 18

RES_STRING = 0x03


# ---------------------------------------------------------------------------
# 字符串池
# ---------------------------------------------------------------------------
def pool_utf16(strings):
    """UTF-16 字符串池（flags=0x0）。每串 [uint16 字符数][UTF-16LE][0x0000]。"""
    data = bytearray()
    offs = []
    for s in strings:
        offs.append(len(data))
        b = s.encode("utf-16-le")
        data += struct.pack("<H", len(s)) + b + b"\x00\x00"
    while len(data) % 4:
        data += b"\x00"
    hdr = 28
    start = hdr + 4 * len(strings)
    size = start + len(data)
    o = bytearray()
    o += struct.pack("<HHI", 0x0001, hdr, size)
    o += struct.pack("<II", len(strings), 0)
    o += struct.pack("<II", 0, start)   # flags=0 (UTF-16), stringsStart
    o += struct.pack("<I", 0)           # stylesStart
    for x in offs:
        o += struct.pack("<I", x)
    o += data
    return bytes(o)


def pool_utf8(strings):
    """UTF-8 字符串池（flags=0x100）。保留备查，当前不使用。"""
    def enc(n):
        if n > 0x7F:
            return bytes([0x80 | (n >> 8), n & 0xFF])
        return bytes([n])

    data = bytearray()
    offs = []
    for s in strings:
        offs.append(len(data))
        b = s.encode("utf-8")
        data += enc(len(s)) + enc(len(b)) + b + b"\x00"
    while len(data) % 4:
        data += b"\x00"
    hdr = 28
    start = hdr + 4 * len(strings)
    size = start + len(data)
    o = bytearray()
    o += struct.pack("<HHI", 0x0001, hdr, size)
    o += struct.pack("<II", len(strings), 0)
    o += struct.pack("<II", 0x100, start)
    o += struct.pack("<I", 0)
    for x in offs:
        o += struct.pack("<I", x)
    o += data
    return bytes(o)


# ---------------------------------------------------------------------------
# 类型块
# ---------------------------------------------------------------------------
def type_spec(type_id, count):
    """ResTable_typeSpec：头 16 字节 + count 个 uint32 flags。"""
    size = 16 + 4 * count
    o = bytearray()
    o += struct.pack("<HHI", 0x0202, 16, size)
    o += struct.pack("<BBHI", type_id, 0, 0, count)
    for _ in range(count):
        o += struct.pack("<I", 0)
    return bytes(o)


def type_chunk(type_id, key_indexes, value_indexes):
    """
    ResTable_type：
        头 = 8(chunk) + 1(id) + 1(res0) + 2(res1) + 4(entryCount)
             + 4(entriesStart) + sizeof(config)  = 84
        后跟 entryCount 个 uint32 偏移，再跟条目数据。
    条目 = ResTable_entry(8) + Res_value(8)
    """
    count = len(key_indexes)
    hdr = 8 + 1 + 1 + 2 + 4 + 4 + len(CONFIG)   # 84
    entries_start = hdr + 4 * count

    vals = bytearray()
    offs = []
    for i in range(count):
        offs.append(len(vals))
        vals += struct.pack("<HHI", 8, 0, key_indexes[i])       # ResTable_entry
        vals += struct.pack("<HBBI", 8, 0, RES_STRING, value_indexes[i])  # Res_value
    while len(vals) % 4:
        vals += b"\x00"

    size = entries_start + len(vals)
    o = bytearray()
    o += struct.pack("<HHI", 0x0201, hdr, size)
    o += struct.pack("<B", type_id)
    o += struct.pack("<B", 0)
    o += struct.pack("<H", 0)
    o += struct.pack("<I", count)
    o += struct.pack("<I", entries_start)
    o += CONFIG
    assert len(o) == hdr, (len(o), hdr)
    for x in offs:
        o += struct.pack("<I", x)
    o += vals
    return bytes(o)


# ---------------------------------------------------------------------------
# 组装
# ---------------------------------------------------------------------------
def build(pkg, strings, drawables=None, mipmaps=None):
    """
    strings:   [(name, value)]
    drawables: [(name, resPath)]
    mipmaps:   [(name, resPath)]
    返回 (arsc_bytes, {name: resId})
    """
    drawables = drawables or []
    mipmaps = mipmaps or []

    groups_by_tid = {}
    if strings:
        groups_by_tid[TYPE_STRING] = strings
    if drawables:
        groups_by_tid[TYPE_DRAWABLE] = drawables
    if mipmaps:
        groups_by_tid[TYPE_MIPMAP] = mipmaps

    groups = sorted(groups_by_tid.items())

    # typeStrings 只写实际存在的类型名。
    type_names = [STANDARD_TYPE_NAMES[tid] for tid, _ in groups]

    # 全局值池：[0]=包名，之后是所有值
    gpool_items = [pkg]
    val_idx = {}
    for tid, items in groups:
        for name, value in items:
            gpool_items.append(value)
            val_idx[(tid, name)] = len(gpool_items) - 1
    gpool = pool_utf16(gpool_items)

    type_pool = pool_utf16(type_names)

    # key 池：所有资源名
    key_names = []
    key_pos = {}
    for tid, items in groups:
        for name, _ in items:
            if name not in key_pos:
                key_pos[name] = len(key_names)
                key_names.append(name)
    key_pool = pool_utf16(key_names)

    chunks = bytearray()
    ids = {}
    # 物理 typeId 从 1 连续分配
    for phys_id, (tid, items) in enumerate(groups, start=1):
        spec = type_spec(phys_id, len(items))
        ki = [key_pos[name] for name, _ in items]
        vi = [val_idx[(tid, name)] for name, _ in items]
        typ = type_chunk(phys_id, ki, vi)
        chunks += spec + typ
        for i, (name, _) in enumerate(items):
            ids[name] = (0x7F << 24) | (phys_id << 16) | i

    # ResTable_package
    # headerSize = 288，与真实 APK 一致
    phdr = 288
    name_utf16 = pkg.encode("utf-16-le")
    type_pool_off = phdr
    key_pool_off = type_pool_off + len(type_pool)
    chunks_off = key_pool_off + len(key_pool)
    pkg_size = chunks_off + len(chunks)

    body = bytearray()
    body += struct.pack("<I", 0x7F)          # package id
    body += name_utf16 + b"\x00" * (256 - len(name_utf16))
    body += struct.pack("<IIII", type_pool_off, 0, key_pool_off, 0)
    body += struct.pack("<I", 0)             # typeIdOffset
    assert len(body) == phdr - 8, (len(body), phdr - 8)

    pkgchunk = bytearray()
    pkgchunk += struct.pack("<HHI", 0x0200, phdr, pkg_size)
    pkgchunk += body
    pkgchunk += type_pool + key_pool + bytes(chunks)
    assert len(pkgchunk) == pkg_size, (len(pkgchunk), pkg_size)

    table = bytearray()
    table += struct.pack("<HHI", 0x0002, 12, 0)   # ResTable_header
    table += struct.pack("<I", 1)                 # packageCount
    table += gpool
    table += pkgchunk
    struct.pack_into("<I", table, 4, len(table))
    return bytes(table), ids


if __name__ == "__main__":
    data, ids = build(
        "com.pureride",
        [("app_name", "PureRide")],
        mipmaps=[("ic_launcher", "res/mipmap-xxxhdpi/ic_launcher.png")],
    )
    out = sys.argv[1] if len(sys.argv) > 1 else "resources.arsc"
    open(out, "wb").write(data)
    print("arsc=%d ids=%s" % (len(data), {k: hex(v) for k, v in ids.items()}))
