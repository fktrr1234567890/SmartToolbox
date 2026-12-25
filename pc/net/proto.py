# -*- coding: utf-8 -*-
"""电脑端与手机端共用的通信格式。

一帧 = 4 字节大头长度 + UTF-8 JSON 头 + 可选二进制内容（头里 "len" 说明多长）。
手机端 net/Proto.kt 里的读写完全按这套来，改这里就得同步改那边。
"""

import json
import struct

MAX_HEADER = 64 * 1024
PROTO = 1

PORT = 45789          # 主连接端口
DISCOVERY_PORT = 45790  # 局域网发现用的 UDP 端口
DISCOVERY_TAG = "SMARTTOOLBOX"  # 广播包里的识别串


def send_frame(sock, header, payload=b""):
    """发一帧：header 是 dict，payload 是 bytes（可空）"""
    hdr = dict(header)
    if payload:
        hdr["len"] = len(payload)
    raw = json.dumps(hdr, ensure_ascii=False).encode("utf-8")
    sock.sendall(struct.pack(">I", len(raw)))
    sock.sendall(raw)
    if payload:
        sock.sendall(payload)


def _recv_exact(sock, n):
    buf = bytearray()
    while len(buf) < n:
        chunk = sock.recv(min(65536, n - len(buf)))
        if not chunk:
            raise ConnectionError("连接已断开")
        buf += chunk
    return bytes(buf)


def recv_frame(sock):
    """收一帧，返回 (header: dict, payload: bytes)"""
    hlen = struct.unpack(">I", _recv_exact(sock, 4))[0]
    if hlen <= 0 or hlen > MAX_HEADER:
        raise ValueError("帧头长度不对：%d" % hlen)
    header = json.loads(_recv_exact(sock, hlen).decode("utf-8"))
    n = int(header.get("len") or 0)
    payload = _recv_exact(sock, n) if n else b""
    return header, payload


def hello(name, role="pc"):
    return {"t": "hello", "proto": PROTO, "name": name, "role": role}
