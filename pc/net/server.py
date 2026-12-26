# -*- coding: utf-8 -*-
"""电脑端连接服务：等手机连进来、绑定、收文件、发文件、投屏、被遥控。"""

import hashlib
import os
import queue
import random
import select
import socket
import threading
import time

from . import convert, proto, remote, screen

TOKEN_LEN = 16


def _local_ips():
    ips = []
    try:
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.connect(("8.8.8.8", 80))
        ips.append(s.getsockname()[0])
        s.close()
    except Exception:
        pass
    try:
        for info in socket.getaddrinfo(socket.gethostname(), None, socket.AF_INET):
            ip = info[4][0]
            if not ip.startswith("127.") and ip not in ips:
                ips.append(ip)
    except Exception:
        pass
    return ips or ["127.0.0.1"]


class Session(object):
    """一条手机连接"""

    def __init__(self, sock, addr, server):
        self.sock = sock
        self.addr = addr
        self.server = server
        self.name = "手机"
        self.paired = False
        self.token = ""
        self.want_screen = False
        self.alive = True
        self.remote_ok = False
        self.lock = threading.Lock()
        self.xfer = threading.Lock()   # 传文件期间独占，投屏帧让路
        self.frames = 0
        self.frames_skipped = 0

    def send(self, header, payload=b""):
        with self.lock:
            if not self.alive:
                return False
            try:
                proto.send_frame(self.sock, header, payload)
                return True
            except Exception:
                self.alive = False
                return False

    def close(self):
        self.alive = False
        try:
            self.sock.close()
        except Exception:
            pass


class LinkServer(object):

    def __init__(self, store_dir, name="我的电脑"):
        self.store_dir = store_dir
        self.name = name
        os.makedirs(store_dir, exist_ok=True)
        self.pair_code = self._new_code()
        self.devices = {}
        self.nearby = {}
        self.sessions = []
        self.events = queue.Queue()
        self.allow_remote = True
        self.phone_frame = None
        self.phone_frame_at = 0.0
        self.running = False
        self._socks = []
        self._threads = []

    def emit(self, ev, **kw):
        kw["kind"] = ev
        kw["at"] = time.time()
        self.events.put(kw)

    def ips(self):
        return _local_ips()

    def _new_code(self):
        return "%06d" % random.randint(0, 999999)

    def refresh_code(self):
        self.pair_code = self._new_code()
        self.emit("code", code=self.pair_code)
        return self.pair_code

    def start(self):
        if self.running:
            return
        self.running = True
        self._clean_temps()
        self._listen_tcp()
        self._listen_udp()
        self._threads.append(threading.Thread(target=self._broadcast_loop, daemon=True))
        self._threads[-1].start()

    def _clean_temps(self):
        """清掉上次没传完的半截文件，不然越堆越多"""
        try:
            for f in os.listdir(self.store_dir):
                if f.startswith(".incoming-") or f.endswith(".part"):
                    try:
                        os.remove(os.path.join(self.store_dir, f))
                    except OSError:
                        pass
        except OSError:
            pass

    def stop(self):
        self.running = False
        for s in list(self.sessions):
            s.close()
        for s in self._socks:
            try:
                s.close()
            except Exception:
                pass
        self._socks = []

    def _listen_tcp(self):
        s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
        s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        s.bind(("", proto.PORT))
        s.listen(8)
        self._socks.append(s)
        t = threading.Thread(target=self._accept_loop, args=(s,), daemon=True)
        t.start()
        self._threads.append(t)

    def _accept_loop(self, srv):
        while self.running:
            try:
                conn, addr = srv.accept()
            except Exception:
                break
            conn.settimeout(None)
            sess = Session(conn, addr, self)
            self.sessions.append(sess)
            self.emit("connect", addr=addr[0])
            threading.Thread(target=self._session_loop, args=(sess,), daemon=True).start()

    def _listen_udp(self):
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.setsockopt(socket.SOL_SOCKET, socket.SO_REUSEADDR, 1)
        try:
            s.bind(("", proto.DISCOVERY_PORT))
        except OSError:
            return
        self._socks.append(s)
        t = threading.Thread(target=self._udp_loop, args=(s,), daemon=True)
        t.start()
        self._threads.append(t)

    def _udp_loop(self, s):
        while self.running:
            try:
                data, addr = s.recvfrom(2048)
            except Exception:
                break
            txt = data.decode("utf-8", "ignore")
            if not txt.startswith(proto.DISCOVERY_TAG):
                continue
            if "WHO" in txt:
                reply = "%s|%s|%s|%d" % (proto.DISCOVERY_TAG, self.name, self.pair_code, proto.PORT)
                try:
                    s.sendto(reply.encode("utf-8"), addr)
                except Exception:
                    pass
            elif "HERE" in txt:
                parts = txt.split("|")
                if len(parts) >= 3 and parts[2] != self.name:
                    self.nearby[addr[0]] = {"name": parts[2],
                                            "port": int(parts[3] or 0) if len(parts) > 3 else proto.PORT,
                                            "at": time.time()}
                    self.emit("nearby", ip=addr[0], name=parts[2])

    def _broadcast_loop(self):
        s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
        s.setsockopt(socket.SOL_SOCKET, socket.SO_BROADCAST, 1)
        while self.running:
            msg = "%s|HERE|%s|%d|%s" % (proto.DISCOVERY_TAG, self.name, proto.PORT, self.pair_code)
            for target in ("255.255.255.255", "<broadcast>"):
                try:
                    s.sendto(msg.encode("utf-8"), (target, proto.DISCOVERY_PORT))
                    break
                except Exception:
                    continue
            time.sleep(3)
        s.close()

    def _session_loop(self, sess):
        try:
            while sess.alive and self.running:
                header, payload = proto.recv_frame(sess.sock)
                self._handle(sess, header, payload)
        except Exception as e:
            if sess.alive:
                self.emit("log", text="连接断开：%s" % e)
        finally:
            sess.close()
            if sess in self.sessions:
                self.sessions.remove(sess)
            self.emit("disconnect", name=sess.name)

    def _handle(self, sess, h, payload):
        t = h.get("t")

        if t == "hello":
            sess.name = h.get("name") or "手机"
            sess.token = h.get("token") or ""
            ok = bool(sess.token and sess.token in self.devices)
            sess.paired = ok
            sess.send({"t": "hi", "name": self.name, "paired": ok,
                       "need_code": not ok, "remote": remote.available()})
            self.emit("hello", name=sess.name, paired=ok)
            return

        if t == "pair":
            code = str(h.get("code") or "")
            if code == self.pair_code or (sess.token and sess.token in self.devices):
                sess.paired = True
                if not sess.token:
                    sess.token = os.urandom(TOKEN_LEN).hex()
                self.devices[sess.token] = sess.name
                sess.send({"t": "paired", "token": sess.token, "name": self.name})
                self.emit("paired", name=sess.name, token=sess.token)
            else:
                sess.send({"t": "err", "msg": "配对码不对，再看一眼电脑上那六位数"})
                self.emit("log", text="配对码不对：%s" % sess.name)
            return

        if not sess.paired:
            sess.send({"t": "err", "msg": "还没绑定，先输入配对码"})
            return

        if t == "file_begin":
            self._recv_file(sess, h)
            return

        if t == "file_send":
            self._send_file(sess, h.get("name") or "")
            return

        if t == "list":
            names = []
            for root, _dirs, files in os.walk(self.store_dir):
                for f in files:
                    p = os.path.join(root, f)
                    names.append({"name": f, "size": os.path.getsize(p)})
            sess.send({"t": "files", "items": names[:200]})
            return

        if t == "screen_on":
            sess.want_screen = True
            threading.Thread(target=self._screen_loop, args=(sess,), daemon=True).start()
            self.emit("screen", on=True, name=sess.name)
            return

        if t == "screen_off":
            sess.want_screen = False
            self.emit("screen", on=False, name=sess.name)
            return

        if t == "frame":
            self.phone_frame = payload
            self.phone_frame_at = time.time()
            return

        if t == "input":
            if not self.allow_remote:
                sess.send({"t": "err", "msg": "电脑这边把遥控关掉了"})
                return
            if not remote.available():
                sess.send({"t": "err", "msg": "这台电脑还没有可用的遥控接口"})
                return
            kind = h.get("kind")
            if kind == "move":
                remote.move(float(h.get("x", 0)), float(h.get("y", 0)))
            elif kind == "tap":
                remote.tap(float(h.get("x", 0)), float(h.get("y", 0)), int(h.get("button") or 1))
            elif kind == "double":
                remote.double_tap(float(h.get("x", 0)), float(h.get("y", 0)))
            elif kind == "scroll":
                remote.scroll(int(h.get("dy") or 120))
            elif kind == "key":
                remote.key(str(h.get("key") or ""))
            elif kind == "text":
                remote.type_text(str(h.get("text") or ""))
            self.emit("input", kind=kind)
            return

        if t == "ping":
            sess.send({"t": "pong", "at": time.time()})
            return

    def _recv_file(self, sess, h):
        name = os.path.basename(str(h.get("name") or "file"))
        size = int(h.get("size") or 0)
        md5_want = str(h.get("md5") or "").lower()
        safe = "".join(c for c in name if c not in '\\/:*?"<>|') or "file"
        tmp = os.path.join(self.store_dir, ".incoming-" + safe + ".part")
        got = 0
        digest = hashlib.md5()
        self.emit("file_start", name=safe, size=size, dir="in")
        old_to = None
        try:
            old_to = sess.sock.gettimeout()
            sess.sock.settimeout(20)
        except Exception:
            pass
        try:
            with open(tmp, "wb") as f:
                while got < size:
                    hdr, chunk = proto.recv_frame(sess.sock)
                    if hdr.get("t") != "file_chunk":
                        # 中间插进来的投屏帧直接丢，不能把文件判死
                        continue
                    f.write(chunk)
                    digest.update(chunk)
                    got += len(chunk)
                    self.emit("file_progress", name=safe, got=got, size=size, dir="in")
        except Exception as e:
            self.emit("log", text="接收中断：%s" % e)
            try:
                os.remove(tmp)
            except OSError:
                pass
            return

        try:
            if old_to is not None:
                sess.sock.settimeout(old_to)
        except Exception:
            pass
        if size and got != size:
            try:
                os.remove(tmp)
            except OSError:
                pass
            sess.send({"t": "err", "msg": "文件没收全：%d / %d 字节，重发一次" % (got, size)})
            self.emit("log", text="没收全：%s %d/%d" % (safe, got, size))
            return
        if md5_want and digest.hexdigest() != md5_want:
            try:
                os.remove(tmp)
            except OSError:
                pass
            sess.send({"t": "err", "msg": "文件校验没过（内容坏了），重发一次"})
            self.emit("log", text="md5 不符：%s" % safe)
            return

        final_src = os.path.join(self.store_dir, safe)
        if os.path.exists(final_src):
            base, ext = os.path.splitext(final_src)
            i = 2
            while os.path.exists("%s-%d%s" % (base, i, ext)):
                i += 1
            final_src = "%s-%d%s" % (base, i, ext)
        os.replace(tmp, final_src)

        out, note = convert.convert(final_src)
        size2 = os.path.getsize(out)
        self.emit("file_done", name=os.path.basename(out), size=size2, note=note,
                  dir="in", from_name=safe, dir_path=out)
        sess.send({"t": "file_ok", "name": os.path.basename(out), "note": note})

    def _send_file(self, sess, name):
        path = None
        for root, _dirs, files in os.walk(self.store_dir):
            if name in files:
                path = os.path.join(root, name)
                break
        if not path or not os.path.exists(path):
            sess.send({"t": "err", "msg": "电脑这边没找到这个文件"})
            return
        size = os.path.getsize(path)
        digest = hashlib.md5()
        try:
            with open(path, "rb") as f0:
                for blk in iter(lambda: f0.read(1024 * 1024), b""):
                    digest.update(blk)
        except Exception as e:
            sess.send({"t": "err", "msg": "读文件失败：%s" % e})
            return
        with sess.xfer:      # 传文件时投屏让路
            sess.send({"t": "file_begin", "name": os.path.basename(path),
                       "size": size, "md5": digest.hexdigest()})
            sent = 0
            with open(path, "rb") as f:
                while True:
                    chunk = f.read(128 * 1024)
                    if not chunk:
                        break
                    sess.send({"t": "file_chunk"}, chunk)
                    sent += len(chunk)
                    self.emit("file_progress", name=name, got=sent, size=size, dir="out")
        self.emit("file_done", name=name, size=size, note="已发到手机", dir="out", dir_path=path)

    def push_file(self, sess, path):
        out, note = convert.convert(path)
        self._send_file(sess, os.path.basename(out))

    def _screen_loop(self, sess):
        """发 JPEG 帧。发不出去就丢这一帧，绝不排队——排队会越来越延迟，看着就是不同步。"""
        fps = 8
        gap = 1.0 / fps
        while sess.want_screen and sess.alive and self.running:
            if sess.xfer.locked():
                time.sleep(gap)
                continue
            try:
                writable = select.select([], [sess.sock], [], 0)[1]
            except Exception:
                writable = []
            if not writable:
                sess.frames_skipped += 1
                time.sleep(gap / 2)
                continue
            t0 = time.time()
            data, why = screen.frame_jpeg()
            if data is None:
                sess.send({"t": "err", "msg": why})
                sess.want_screen = False
                self.emit("log", text=why)
                break
            if not sess.send({"t": "frame", "w": 0, "h": 0}, data):
                break
            sess.frames += 1
            cost = time.time() - t0
            time.sleep(max(0.0, gap - cost))

    def first_session(self):
        for s in self.sessions:
            if s.paired and s.alive:
                return s
        return None
