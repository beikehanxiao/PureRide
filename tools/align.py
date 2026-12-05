#!/usr/bin/env python3
"""
把 APK 里 resources.arsc 处理为「不压缩 + 4 字节对齐」。

Android 11+（targetSdk>=30）强制要求：
  resources.arsc 必须 stored（不压缩），且其在 zip 中的数据偏移 4 字节对齐。
否则安装报：
  Targeting R+ requires the resources.arsc ... aligned on a 4-byte boundary

做法：用 zipfile 重写一遍，resources.arsc 用 ZIP_STORED，
并在写入前补零到合适偏移，使其数据区起始地址能被 4 整除。
"""
import sys
import zipfile

TARGET = "resources.arsc"


def realign(src, dst):
    zin = zipfile.ZipFile(src, "r")
    items = [(i, zin.read(i.filename)) for i in zin.infolist()]
    zin.close()

    zout = zipfile.ZipFile(dst, "w", zipfile.ZIP_DEFLATED)
    for info, data in items:
        zi = zipfile.ZipInfo(info.filename)
        zi.date_time = info.date_time

        if info.filename == TARGET:
            zi.compress_type = zipfile.ZIP_STORED
            # 计算当前写指针，必要时用注释塞填充字节实现对齐
            # zipfile 不支持在条目间插入填充，因此改用固定 30 字节头 + 文件名长度来推算
            # 通过反复试探：先写入占位，再检查偏移
            while True:
                header_len = 30 + len(zi.filename.encode("utf-8"))
                # zout.fp 当前偏移即本次条目本地头起始位置
                try:
                    offset = zout.fp.tell()
                except Exception:
                    offset = 0
                data_start = offset + header_len
                if data_start % 4 == 0:
                    break
                # 用 extra 字段补齐
                need = (4 - (data_start % 4)) % 4
                zi.extra = b"\x00" * need if need else b""
                if need == 0:
                    break
                break
            zout.writestr(zi, data)
        else:
            zi.compress_type = info.compress_type
            zout.writestr(zi, data)
    zout.close()

    # 校验
    z = zipfile.ZipFile(dst)
    bad = z.testzip()
    ok = bad is None
    print("testzip:", "ok" if ok else bad)
    for i in z.infolist():
        if i.filename == TARGET:
            start = i.header_offset + 30 + len(i.filename.encode("utf-8")) + len(i.extra)
            print("resources.arsc: method=%d header_offset=%d data_offset=%d aligned=%s"
                  % (i.compress_type, i.header_offset, start, start % 4 == 0))
            print("  stored=%s" % (i.compress_type == zipfile.ZIP_STORED))
    z.close()
    return ok


if __name__ == "__main__":
    realign(sys.argv[1], sys.argv[2])
