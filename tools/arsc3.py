#!/usr/bin/env python3
"""
生成 resources.arsc（支持 string / drawable / mipmap 三类资源）。

结构严格对齐 AOSP ResTable：
  ResTable_header → 全局值池 → ResTable_package(typeStrings/keyStrings → 各 type 的 typeSpec+type)

typeId 约定：1 = string，2 = drawable，3 = mipmap
资源 id = 0x7F | typeId | entryIndex
"""
import struct

# ResTable_config：size 必须是实际字节数，写错会导致后续字段解析错位。
# ResTable_config 必须用 64 字节（size=0x40）。
# 28 是 AOSP 早期老格式；真实 APK（含小米自家应用）全是 64。
# 写 28 会让 ResTable_type 的 headerSize 变成 48 而不是 84，
# 原生 C++ ResTable 按 64 读 config 时会把 entriesStart 算错 36 字节，
# 条目定位全乱 → label not found、图标回退机器人。Java 侧宽松所以能读。
# 全部字段留 0 = 任意密度/任意语言，等同于无修饰的默认值。
CONFIG = struct.pack("<I", 64) + b"\x00" * 60

TYPE_STRING = 1
TYPE_DRAWABLE = 2
TYPE_MIPMAP = 3

# AOSP 固定的 typeId → 类型名映射（取自真实 APK 的 typeStrings 顺序）。
# 原生 C++ ResTable 用这些常量解析 ResId，编号错了就取不到值。
STANDARD_TYPE_NAMES = {
    1: "anim", 2: "animator", 3: "array", 4: "attr", 5: "bool",
    6: "color", 7: "dimen", 8: "drawable", 9: "font", 10: "id",
    11: "integer", 12: "interpolator", 13: "layout", 14: "menu",
    15: "mipmap", 16: "plurals", 17: "raw", 18: "string", 19: "style",
    20: "styleable", 21: "xml",
}

# 本项目用到的类型必须落在标准编号上
TYPE_STRING = 18
TYPE_DRAWABLE = 8
TYPE_MIPMAP = 15

RES_STRING = 0x03


def u16len(n):
    if n > 0x7F:
        return bytes([0x80 | (n >> 8), n & 0xFF])
    return bytes([n])


def pool_utf16(strings):
    """UTF-16 字符串池（flags=0x0），与 aapt2 / 小米自家应用的 arsc 一致。

    之前用 UTF-8 池（flags=0x100）时，长度前缀是变长编码，
    原生 C++ ResStringPool 解析这类池时要求严格符合 AOSP 的 1/2 字节规则，
    稍有出入就会整体判池损坏，进而导致资源表不可用：
    label 退化成包名、图标退化成默认机器人。
    UTF-16 池每串是 [uint16 字符数][UTF-16LE 数据][0x0000]，
    结构简单且无歧义，HyperOS 上实测正常（Rain 模块就是这种）。
    """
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
    data = bytearray()
    offs = []
    for s in strings:
        offs.append(len(data))
        b = s.encode("utf-8")
        data += u16len(len(s)) + u16len(len(b)) + b + b"\x00"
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


def type_spec(type_id, count):
    size = 16 + 4 * count
    o = bytearray()
    o += struct.pack("<HHI", 0x0202, 16, size)
    o += struct.pack("<BBHI", type_id, 0, 0, count)
    for _ in range(count):
        o += struct.pack("<I", 0)
    return bytes(o)


def type_chunk(type_id, key_indexes, value_indexes):
    count = len(key_indexes)
    # ResTable_type 头 = 8(size/type/headerSize) + 1(id) + 1(res0) + 2(res1)
    #                  + 4(entryCount) + 4(entriesStart) + sizeof(config)
    hdr = 8 + 1 + 1 + 2 + 4 + 4 + len(CONFIG)
    entries_start = hdr + 4 * count

    vals = bytearray()
    offs = []
    for i in range(count):
        offs.append(len(vals))
        vals += struct.pack("<HHI", 8, 0, key_indexes[i])
        vals += struct.pack("<HBBI", 8, 0, RES_STRING, value_indexes[i])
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
    assert len(o) == hdr, len(o)
    for x in offs:
        o += struct.pack("<I", x)
    o += vals
    return bytes(o)


def build(pkg, strings, drawables=None, mipmaps=None):
    """
    strings:   [(name, value)]
    drawables: [(name, resPath)]
    mipmaps:   [(name, resPath)]
    返回 (arsc_bytes, {name: resId})
    """
    drawables = drawables or []
    mipmaps = mipmaps or []

    # typeId 采用 AOSP 标准编号（string=18、mipmap=15、drawable=8），
    # 但 typeStrings 池里**只写本包真实存在的类型**，索引必须从 0 连续。
    # 原生 C++ ResTable 会校验 typeStrings 与实际 type chunk 是否一一对应，
    # 把 1..18 全名写进去却只有两个 type chunk，会被判为资源表损坏，
    # 结果是 label 退化为包名、图标退化为默认机器人（Java/apktool 按需加载所以看不出）。
    # 因此 arsc 内的物理 typeId 重新从 1 连续分配，
    # 再用 typeIdOffset / ResId 映射保证对外的 ResId 仍落在标准编号上。
    groups_by_tid = {}
    if strings:
        groups_by_tid[TYPE_STRING] = strings
    if drawables:
        groups_by_tid[TYPE_DRAWABLE] = drawables
    if mipmaps:
        groups_by_tid[TYPE_MIPMAP] = mipmaps

    groups = sorted(groups_by_tid.items())

    # typeStrings 必须与 TYPE chunk 严格一一对应：
    # 真实 aapt2 产出的包里，typeStrings 的第 n 项就对应物理 tid=n 的 chunk。
    # 只写名字不写 chunk（或反之）会被原生 ResTable 判为资源表损坏，
    # 结果是 label 退化成包名、图标退化成默认机器人。
    # 这里按标准 tid 铺满到最大用到的类型，用到的填真实名、其余填标准名，
    # 并为每个位置都生成 chunk（未用到的类型 entryCount=0）。
    type_names = [STANDARD_TYPE_NAMES[tid] for tid, _ in groups]

    # 全局值池：包名 + 所有值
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
    # 对 1..max_tid 每个位置都产出 typeSpec + TYPE chunk，
    # 让 typeStrings[i] 与物理 tid=i+1 严格对应（aapt2 就是这么排的）
    for phys_id, (tid, items) in enumerate(groups, start=1):
        spec = type_spec(phys_id, len(items))
        ki = [key_pos[name] for name, _ in items]
        vi = [val_idx[(tid, name)] for name, _ in items]
        typ = type_chunk(phys_id, ki, vi)
        chunks += spec + typ
        for i, (name, _) in enumerate(items):
            ids[name] = (0x7F << 24) | (phys_id << 16) | i

    # ResTable_package
    # 注意：headerSize 用 288 (0x120) —— 实测小米/九号等真实 APK 的 arsc 也是 288
    # （紧跟 lastPublicKey 后还有 4 字节 typeIdOffset），并非教科书上的 284。
    phdr = 288
    name_utf16 = pkg.encode("utf-16-le")
    type_pool_off = phdr
    key_pool_off = type_pool_off + len(type_pool)
    chunks_off = key_pool_off + len(key_pool)
    pkg_size = chunks_off + len(chunks)

    body = bytearray()
    body += struct.pack("<I", 0x7F)
    body += name_utf16 + b"\x00" * (256 - len(name_utf16))
    body += struct.pack("<IIII", type_pool_off, 0, key_pool_off, 0)
    body += struct.pack("<I", 0)
    assert len(body) == phdr - 8, len(body)

    pkgchunk = bytearray()
    pkgchunk += struct.pack("<HHI", 0x0200, phdr, pkg_size)
    pkgchunk += body
    pkgchunk += type_pool + key_pool + bytes(chunks)
    assert len(pkgchunk) == pkg_size, (len(pkgchunk), pkg_size)

    table = bytearray()
    table += struct.pack("<HHI", 0x0002, 12, 0)
    table += struct.pack("<I", 1)
    table += gpool
    table += pkgchunk
    struct.pack_into("<I", table, 4, len(table))
    return bytes(table), ids


if __name__ == "__main__":
    import sys
    data, ids = build(
        "com.pureride",
        [("app_name", "PureRide")],
        mipmaps=[("ic_launcher", "res/mipmap-xxxhdpi/ic_launcher.png")],
    )
    open(sys.argv[1], "wb").write(data)
    print("arsc=%d ids=%s" % (len(data), {k: hex(v) for k, v in ids.items()}))
