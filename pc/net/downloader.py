# -*- coding: utf-8 -*-
"""超级下载：先探一遍链接，拿到真实信息和清晰度选项，再全速拉。

两条路：
- 视频页（B 站 / YouTube 之类）：交给 yt-dlp 解析，列出各清晰度 + 预估大小；
- 直链文件（.zip / .mp4 这种）：读 HTTP 头拿大小，按 Range 开多线程抢带宽。

探测失败一律归成 {"ok": False, "error": "..."}，界面会把原始报错整段显出来，
方便一眼看出是哪一步炸的（域名解析、超时、403、没有可用格式……）。
"""

import os
import re
import shutil
import threading
import time
import urllib.error
import urllib.parse
import urllib.request

UA = ("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
      "(KHTML, like Gecko) Chrome/126.0 Safari/537.36")

VIDEO_HINT = ("youtube.com", "youtu.be", "bilibili.com", "b23.tv", "douyin.com",
              "vimeo.com", "twitter.com", "x.com", "tiktok.com", "instagram.com",
              "youku.com", "iqiyi.com", "qq.com/x", "weibo.com", "ixigua.com")


def human(n):
    n = float(n or 0)
    for unit in ("B", "KB", "MB", "GB"):
        if n < 1024 or unit == "GB":
            return ("%d %s" % (n, unit)) if unit == "B" else ("%.1f %s" % (n, unit))
        n /= 1024.0
    return "%.1f GB" % n


def _name_from_url(url, fallback="下载文件"):
    path = url.split("?")[0].split("#")[0].rstrip("/")
    name = path.rsplit("/", 1)[-1]
    name = urllib.parse.unquote(name) if name else ""
    if not name or "." not in name:
        name = fallback
    return re.sub(r'[\\/:*?"<>|]+', "_", name)[:120]


def _looks_video(url):
    low = url.lower()
    return any(h in low for h in VIDEO_HINT)


def _http_open(url, method="GET", headers=None, timeout=15):
    req = urllib.request.Request(url, method=method)
    req.add_header("User-Agent", UA)
    for k, v in (headers or {}).items():
        req.add_header(k, v)
    return urllib.request.urlopen(req, timeout=timeout)


def _range_probe(url, timeout=15):
    """只要第一个字节，从 Content-Range 里读真实总长，顺便确认支不支持分段"""
    resp = _http_open(url, "GET", {"Range": "bytes=0-0"}, timeout=timeout)
    out = {}
    cr = resp.headers.get("Content-Range") or ""
    m = re.search(r"/(\d+)$", cr)
    if m:
        out["size"] = int(m.group(1))
        out["ranges"] = True
    if not out.get("size"):
        n = int(resp.headers.get("Content-Length") or 0)
        if n > 1:
            out["size"] = n
    ct = (resp.headers.get("Content-Type") or "").split(";")[0]
    if ct:
        out["ctype"] = ct
    resp.close()
    return out


def probe_direct(url, timeout=15):
    """读 HTTP 头：大小 / 类型 / 支不支持 Range / 文件名"""
    info = {"size": 0, "ctype": "", "ranges": False, "name": _name_from_url(url)}
    try:
        resp = _http_open(url, "HEAD", timeout=timeout)
        h = resp.headers
        info["size"] = int(h.get("Content-Length") or 0)
        info["ctype"] = (h.get("Content-Type") or "").split(";")[0].strip()
        info["ranges"] = (h.get("Accept-Ranges") or "").lower().find("bytes") >= 0
        cd = h.get("Content-Disposition") or ""
        m = re.search(r'filename\*?=(?:UTF-8\'\')?"?([^\";]+)', cd)
        if m:
            info["name"] = urllib.parse.unquote(m.group(1)).strip()[:120]
        resp.close()
        # HEAD 常常不给大小（跳转、动态生成），补一发 Range 探一下真实总长
        if not info["size"] or not info["ranges"]:
            extra = _range_probe(url, timeout)
            for k, v in extra.items():
                if v:
                    info[k] = v
        return info
    except urllib.error.HTTPError as e:
        if e.code in (403, 405, 501):
            try:
                info.update(_range_probe(url, timeout))
                return info
            except Exception as e2:
                raise RuntimeError("HEAD 被拒(%s)，退回 Range 也失败：%s" % (e.code, e2))
        raise RuntimeError("HTTP %s %s" % (e.code, e.reason))
    except urllib.error.URLError as e:
        raise RuntimeError("连不上：%s" % (e.reason,))
    except Exception as e:
        raise RuntimeError("%s: %s" % (type(e).__name__, e))


def _ytdlp():
    try:
        import yt_dlp
        return yt_dlp
    except ImportError:
        raise RuntimeError("没装 yt-dlp：pip install yt-dlp（装完重开面板再试）")


def probe_video(url, timeout=25):
    """视频页：交给 yt-dlp，按高度归并出几档清晰度"""
    yt = _ytdlp()
    opts = {"quiet": True, "no_warnings": True, "skip_download": True,
            "noplaylist": True, "socket_timeout": timeout}
    with yt.YoutubeDL(opts) as ydl:
        info = ydl.extract_info(url, download=False)
    if info.get("_type") == "playlist":
        entries = [e for e in (info.get("entries") or []) if e]
        if not entries:
            raise RuntimeError("这是个列表页，但里面没有能下的条目")
        info = entries[0]

    formats = [f for f in (info.get("formats") or []) if f.get("url")]
    if not formats:
        raise RuntimeError("解析出来了，但没有任何可下载的流（可能要登录或该站加密）")

    best_muxed = {}
    best_video = {}
    for f in formats:
        h = f.get("height") or 0
        if not h:
            continue
        size = f.get("filesize") or f.get("filesize_approx") or 0
        has_v = (f.get("vcodec") or "none") != "none"
        has_a = (f.get("acodec") or "none") != "none"
        if not has_v:
            continue
        cur = best_muxed.get(h)
        if has_a and (cur is None or (size or 0) > (cur[1] or 0)):
            best_muxed[h] = (f.get("format_id"), size, f.get("ext") or "mp4")
        cur2 = best_video.get(h)
        if cur2 is None or (size or 0) > (cur2[1] or 0):
            best_video[h] = (f.get("format_id"), size, f.get("ext") or "mp4")

    opts_list = []
    for h in sorted(set(list(best_muxed.keys()) + list(best_video.keys())), reverse=True):
        if h in best_muxed:
            fid, size, ext = best_muxed[h]
            opts_list.append({"id": fid, "height": h, "size": size, "ext": ext,
                              "label": "%dp · %s · 约 %s" % (h, ext, human(size) if size else "大小未知"),
                              "need_merge": False})
        if h in best_video:
            fid, size, ext = best_video[h]
            opts_list.append({"id": "%s+bestaudio/best" % fid, "height": h, "size": size,
                              "ext": "mp4", "need_merge": True,
                              "label": "%dp · 合并音轨 · 约 %s" % (h, human(size) if size else "大小未知")})
    seen = set()
    final = []
    for o in opts_list:
        key = (o["height"], o["need_merge"])
        if key in seen:
            continue
        seen.add(key)
        final.append(o)
    opts_list = final[:8]
    opts_list.append({"id": "best", "height": 0, "size": 0, "ext": "mp4",
                      "need_merge": False, "label": "最高画质（自动挑）· 大小未知"})
    return {"title": info.get("title") or "（没有标题）",
            "duration": info.get("duration") or 0,
            "uploader": info.get("uploader") or "",
            "extractor": info.get("extractor_key") or "",
            "options": opts_list}


def probe(url, timeout=20):
    """返回 {"ok":True,"kind":...} 或 {"ok":False,"error":"原始报错"}"""
    url = (url or "").strip()
    if not url:
        return {"ok": False, "error": "链接是空的"}
    if not re.match(r"^https?://", url, re.I):
        return {"ok": False, "error": "只认 http:// 或 https:// 开头的链接：%s" % url}
    errors = []
    if _looks_video(url):
        try:
            v = probe_video(url, timeout)
            return {"ok": True, "kind": "video", "url": url, "title": v["title"],
                    "duration": v["duration"], "extractor": v["extractor"],
                    "uploader": v["uploader"], "options": v["options"], "error": None}
        except Exception as e:
            errors.append("视频解析：%s" % e)
    try:
        d = probe_direct(url, timeout)
        if d["ctype"].startswith("text/html"):
            return {"ok": False,
                    "error": "这个地址返回的是网页，不是文件\n%s\n%s"
                             % (("视频解析也失败了：" + errors[0]) if errors else "试试直接给视频页或文件直链",
                                "Content-Type: " + d["ctype"])}
        opt = {"id": "direct", "height": 0, "size": d["size"], "ext": "",
               "need_merge": False,
               "label": "原文件 · %s%s" % (human(d["size"]) if d["size"] else "大小未知",
                                          " · 支持多线程" if d["ranges"] else " · 单线程")}
        return {"ok": True, "kind": "file", "url": url, "title": d["name"],
                "ctype": d["ctype"], "ranges": d["ranges"], "size": d["size"],
                "options": [opt], "error": None}
    except Exception as e:
        errors.append("直连：%s" % e)
    return {"ok": False, "error": "打不开这个链接\n" + "\n".join(errors)}


class Job(object):
    """一个下载任务：线程里跑，界面每 0.25 秒读一次进度。"""

    def __init__(self, url, target_dir, fmt_id="best", name_hint="", threads=8, merge=False):
        self.url = url
        self.dir = target_dir
        self.fmt = fmt_id
        self.name_hint = name_hint
        self.threads = max(1, min(16, int(threads or 8)))
        self.merge = merge
        self.total = 0
        self.done = 0
        self.speed = 0.0
        self.eta = 0.0
        self.status = "准备中"
        self.error = ""
        self.path = ""
        self._stop = False
        self._last = (0, time.time())
        self._lock = threading.Lock()
        self._thread = None

    def start(self):
        self._thread = threading.Thread(target=self._run, daemon=True)
        self._thread.start()
        return self

    def cancel(self):
        self._stop = True
        self.status = "已取消"

    @property
    def running(self):
        return self.status in ("准备中", "下载中", "合并中")

    def _tick(self, n):
        with self._lock:
            self.done += n
        now = time.time()
        d0, t0 = self._last
        if now - t0 >= 0.5:
            inst = (self.done - d0) / max(0.001, now - t0)
            self.speed = inst * 0.6 + self.speed * 0.4 if self.speed else inst
            if self.total and self.speed > 1:
                self.eta = max(0, (self.total - self.done) / self.speed)
            self._last = (self.done, now)

    def _out_path(self, name):
        base, ext = os.path.splitext(name)
        p = os.path.join(self.dir, name)
        i = 1
        while os.path.exists(p):
            p = os.path.join(self.dir, "%s(%d)%s" % (base, i, ext))
            i += 1
        return p

    def _space_ok(self, need):
        try:
            free = shutil.disk_usage(self.dir).free
        except Exception:
            return True
        if need and free < need * 1.05:
            self.status = "失败"
            self.error = "磁盘不够：需要 %s，只剩 %s" % (human(need), human(free))
            return False
        return True

    def _run(self):
        try:
            if self.fmt == "direct":
                self._run_direct()
            else:
                self._run_ytdlp()
        except Exception as e:
            self.status = "失败"
            self.error = "%s: %s" % (type(e).__name__, e)

    def _run_direct(self):
        d = probe_direct(self.url, timeout=20)
        self.total = d["size"]
        name = self.name_hint or d["name"]
        if not self._space_ok(self.total):
            return
        out = self._out_path(name)
        self.path = out
        if not (d["ranges"] and self.total and self.threads > 1):
            self.status = "下载中"
            with _http_open(self.url, timeout=30) as r, open(out, "wb") as f:
                if not self.total:
                    self.total = int(r.headers.get("Content-Length") or 0)
                while True:
                    if self._stop:
                        return
                    buf = r.read(256 * 1024)
                    if not buf:
                        break
                    f.write(buf)
                    self._tick(len(buf))
        else:
            self.status = "下载中"
            with open(out, "wb") as f:
                f.truncate(self.total)
            part = self.total // self.threads
            errs = []

            def worker(i):
                s = i * part
                e = self.total - 1 if i == self.threads - 1 else (s + part - 1)
                tries = 0
                while tries < 3:
                    if self._stop:
                        return
                    tries += 1
                    try:
                        resp = _http_open(self.url, headers={"Range": "bytes=%d-%d" % (s, e)}, timeout=30)
                        with open(out, "r+b") as f:
                            f.seek(s)
                            while True:
                                if self._stop:
                                    return
                                buf = resp.read(256 * 1024)
                                if not buf:
                                    break
                                f.write(buf)
                                self._tick(len(buf))
                        resp.close()
                        return
                    except Exception as ex:
                        errs.append(str(ex))
                        time.sleep(0.4)

            ts = [threading.Thread(target=worker, args=(i,), daemon=True)
                  for i in range(self.threads)]
            for t in ts:
                t.start()
            for t in ts:
                t.join()
            if errs and not self._stop:
                raise RuntimeError("有分片没下完：" + errs[-1])
        if self._stop:
            return
        self.done = self.total or self.done
        self.status = "完成"

    def _run_ytdlp(self):
        yt = _ytdlp()
        self.status = "准备中"
        tmpl = os.path.join(self.dir, "%(title).80s.%(ext)s")

        def hook(d):
            if self._stop:
                raise RuntimeError("已取消")
            if d.get("status") == "downloading":
                self.status = "下载中"
                self.total = d.get("total_bytes") or d.get("total_bytes_estimate") or self.total
                got = d.get("downloaded_bytes") or 0
                with self._lock:
                    self.done = got
                sp = d.get("speed")
                if sp:
                    self.speed = float(sp)
                if self.total and self.speed:
                    self.eta = max(0, (self.total - got) / self.speed)
            elif d.get("status") == "finished":
                self.status = "合并中"

        opts = {"quiet": True, "no_warnings": True, "noprogress": True,
                "outtmpl": tmpl, "progress_hooks": [hook], "noplaylist": True,
                "concurrent_fragment_downloads": self.threads,
                "retries": 5, "fragment_retries": 5, "socket_timeout": 30,
                "overwrites": False}
        opts["format"] = self.fmt
        if "+" in str(self.fmt):
            opts["merge_output_format"] = "mp4"
        with yt.YoutubeDL(opts) as ydl:
            info = ydl.extract_info(self.url, download=True)
            if info.get("_type") == "playlist":
                info = (info.get("entries") or [{}])[0] or {}
            fp = info.get("requested_downloads") or []
            self.path = (fp[0].get("filepath") if fp else "") or ""
            if not self.path:
                self.path = ydl.prepare_filename(info)
        if self._stop:
            return
        if self.total:
            self.done = self.total
        self.status = "完成"


def disk_free(path):
    try:
        return shutil.disk_usage(path).free
    except Exception:
        return 0
