#!/usr/bin/env python3
"""Maysee Server API. No arbitrary shell execution is exposed over HTTP."""
from __future__ import annotations

import hmac
import json
import os
import platform
import re
import shutil
import socket
import time
import zipfile
import tempfile
import io
from pathlib import Path
from urllib.parse import urlparse

from flask import Flask, abort, jsonify, request, send_from_directory

ROOT = Path(__file__).resolve().parent
DATA = Path(os.getenv("MAYSEE_DATA_DIR", str(ROOT / "data")))
DATA.mkdir(parents=True, exist_ok=True)
DOMAINS_FILE = DATA / "domains.json"
STARTED = time.monotonic()
HOST = os.getenv("MAYSEE_HOST", "0.0.0.0")
PORT = int(os.getenv("MAYSEE_PORT", "9090"))
TOKEN = os.getenv("API_TOKEN", "").strip()
HEADER = os.getenv("API_HEADER", "X-Token").strip() or "X-Token"
WEB_ROOT = Path(os.getenv("MAYSEE_WEB_ROOT", str(ROOT / "sites"))).resolve()
WEB_ROOT.mkdir(parents=True, exist_ok=True)

app = Flask(__name__)
app.config["MAX_CONTENT_LENGTH"] = int(os.getenv("MAYSEE_MAX_UPLOAD_MB", "32")) * 1024 * 1024


def read_domains():
    try:
        data = json.loads(DOMAINS_FILE.read_text("utf-8"))
        return data if isinstance(data, list) else []
    except (OSError, json.JSONDecodeError):
        return []


def write_domains(items):
    tmp = DOMAINS_FILE.with_suffix(".tmp")
    tmp.write_text(json.dumps(items, indent=2), encoding="utf-8")
    tmp.replace(DOMAINS_FILE)


def authorized():
    supplied = request.headers.get(HEADER, "")
    return bool(TOKEN) and hmac.compare_digest(supplied, TOKEN)


@app.before_request
def protect_api():
    # Monitoring status bersifat read-only dan boleh diakses tanpa token agar
    # APK dapat langsung memantau server lokal. Semua endpoint API lainnya
    # tetap memerlukan token, terutama operasi yang mengubah data.
    public_readonly = request.method == "GET" and request.path in ("/api/status", "/api/domains", "/api/hosting")
    if request.path.startswith("/api/") and not public_readonly and not authorized():
        return jsonify(error="unauthorized", message="Token API tidak valid"), 401


def detect_uplink():
    """Best-effort default-route detection; does not change routing."""
    try:
        rows = Path('/proc/net/route').read_text().splitlines()[1:]
        routes = []
        for row in rows:
            f = row.split()
            if len(f) < 8 or f[1] != '00000000': continue
            try: flags, metric = int(f[3], 16), int(f[6])
            except ValueError: continue
            if flags & 1: routes.append((metric, f[0]))
        if not routes: return {'interface': None, 'type': 'unknown', 'available': False}
        iface = sorted(routes)[0][1]
        n = iface.lower()
        if n.startswith(('wlan', 'wifi')): kind = 'wifi'
        elif n.startswith(('rmnet', 'ccmni', 'pdp', 'wwan')): kind = 'cellular'
        elif n.startswith(('eth', 'en')): kind = 'ethernet'
        else: kind = 'other'
        return {'interface': iface, 'type': kind, 'available': True}
    except (OSError, IndexError):
        return {'interface': None, 'type': 'unknown', 'available': False}


def service_state(name):
    # Report process-level services only; never execute user-provided commands.
    if name == "agent":
        return "UP"
    return "UNKNOWN"


@app.get("/api/status")
def status():
    disk = shutil.disk_usage(str(ROOT))
    # Read Linux/Android memory counters directly; no psutil dependency.
    ram = {"total_mb": 0, "used_mb": 0, "free_mb": 0, "avail_mb": 0}
    try:
        meminfo = {}
        for line in Path("/proc/meminfo").read_text().splitlines():
            key, value = line.split(":", 1)
            meminfo[key] = int(value.strip().split()[0]) * 1024
        total = meminfo.get("MemTotal", 0)
        available = meminfo.get("MemAvailable", meminfo.get("MemFree", 0))
        free = meminfo.get("MemFree", 0)
        ram = {
            "total_mb": round(total / 1048576),
            "used_mb": round(max(0, total - available) / 1048576),
            "free_mb": round(free / 1048576),
            "avail_mb": round(available / 1048576),
        }
    except (OSError, ValueError, KeyError):
        pass
    # Short /proc/stat sample gives a real CPU percentage without psutil.
    cpu = 0.0
    try:
        def cpu_ticks():
            fields = Path("/proc/stat").read_text().splitlines()[0].split()[1:]
            nums = [int(x) for x in fields]
            idle = nums[3] + (nums[4] if len(nums) > 4 else 0)
            return sum(nums), idle
        total_a, idle_a = cpu_ticks()
        time.sleep(0.12)
        total_b, idle_b = cpu_ticks()
        delta_total = total_b - total_a
        delta_idle = idle_b - idle_a
        if delta_total > 0:
            cpu = round(max(0.0, min(100.0, 100.0 * (delta_total - delta_idle) / delta_total)), 1)
    except (OSError, ValueError, IndexError):
        pass
    try:
        load_avg = [round(float(x), 2) for x in Path("/proc/loadavg").read_text().split()[:3]]
    except (OSError, ValueError):
        load_avg = []
    disk = shutil.disk_usage(str(ROOT))
    disk_total = round(disk.total / 1048576)
    disk_used = round((disk.total - disk.free) / 1048576)
    disk_free = round(disk.free / 1048576)
    try:
        ip = socket.gethostbyname(socket.gethostname())
    except OSError:
        ip = "unknown"
    proxy_up = False
    try:
        proxy_pid = int((DATA / "proxy.pid").read_text().strip())
        os.kill(proxy_pid, 0)
        proxy_up = True
    except (OSError, ValueError):
        pass
    cloudflared_up = False
    try:
        tunnel_pid = int((DATA / "cloudflared.pid").read_text().strip())
        os.kill(tunnel_pid, 0)
        cloudflared_up = True
    except (OSError, ValueError):
        pass
    tunnel_url = os.getenv("MAYSEE_PUBLIC_URL", "").strip()
    tunnel_log = DATA / "cloudflared.log"
    if not tunnel_url and tunnel_log.exists():
        try:
            log_text = tunnel_log.read_text("utf-8", errors="ignore")[-20000:]
            match = re.findall(r"https://[a-zA-Z0-9.-]+\.trycloudflare\.com", log_text)
            if match:
                tunnel_url = match[-1]
        except OSError:
            pass
    return jsonify({
        "name": os.getenv("MAYSEE_SERVER_NAME", "Hybrid Yaksa Network"),
        "hostname": os.getenv("MAYSEE_HOSTNAME", "Hybrid Yaksa Network"),
        "machine_hostname": socket.gethostname(),
        "user": os.getenv("MAYSEE_SERVER_USER", "devnsepele"),
        "platform": platform.platform(),
        "os": platform.system(),
        "cpu_percent": cpu,
        "cpu_cores": os.cpu_count() or 1,
        "load_average": load_avg,
        "ram": ram,
        "disk": {
            "total_mb": disk_total,
            "used_mb": disk_used,
            "free_mb": disk_free,
            "percent": round((disk_used / disk_total) * 100, 1) if disk_total else 0,
        },
        "services": {"agent": True, "cloudflared": cloudflared_up, "proxy": proxy_up, "hosting": WEB_ROOT.exists()},
        "net": {"lan_ip": ip, "port": PORT},
        "uplink": detect_uplink(),
        "tunnel_url": tunnel_url,
        "tunnel_mode": "cloudflare_named_tcp" if (DATA / "cloudflared.mode").exists() and (DATA / "cloudflared.mode").read_text("utf-8", errors="ignore").strip() == "named" else "cloudflare_http",
        "remote_tcp_proxy": {"enabled": bool(os.getenv("MAYSEE_CF_TUNNEL_TOKEN", "").strip()), "protocol": "Cloudflare Access TCP + SOCKS5", "local_port": int(os.getenv("MAYSEE_PROXY_PORT", "1080"))},
        "internet_gateway": False,
        "socks5_proxy": {"running": proxy_up, "host": "server LAN IP", "port": int(os.getenv("MAYSEE_PROXY_PORT", "1080")), "auth_required": True, "protocol": "SOCKS5 TCP CONNECT only"},
        "tunnel_note": "Named Tunnel + Access dapat membawa koneksi TCP ke SOCKS5 untuk aplikasi yang mendukung proxy; bukan VPN penuh atau gateway seluruh perangkat. Quick Tunnel tetap HTTP/API saja.",
        "ssh": "enabled" if os.getenv("MAYSEE_SSH", "0") == "1" else "disabled",
        "web_local": f"http://127.0.0.1:{PORT}",
        "uptime_s": int(time.monotonic() - STARTED),
        "alerts": (["DISK_HIGH"] if disk_total and (disk_used / disk_total) >= 0.90 else [])
                  + (["RAM_LOW"] if ram["total_mb"] and ram["avail_mb"] / ram["total_mb"] <= 0.10 else [])
                  + (["PROXY_DOWN"] if not proxy_up else [])
                  + (["TUNNEL_DOWN"] if not cloudflared_up else []),
        "hosting": {"sites": len([p for p in WEB_ROOT.iterdir() if p.is_dir()]),
                    "web_root": str(WEB_ROOT)},
    })


@app.get("/api/auth/check")
def auth_check():
    # This endpoint is deliberately protected and is used only to verify an admin token.
    return jsonify(ok=True, message="Token valid")

@app.route("/api/domains", methods=["GET", "POST", "DELETE"])
def domains():
    items = read_domains()
    if request.method == "GET":
        if not authorized():
            return jsonify(domains=[], locked=True)
        return jsonify(domains=items)
    if request.method == "DELETE":
        domain = request.args.get("domain", "").strip().lower()
        updated = [x for x in items if x.get("domain") != domain]
        if len(updated) == len(items):
            return jsonify(error="not_found"), 404
        write_domains(updated)
        return jsonify(ok=True, domains=updated)
    body = request.get_json(silent=True) or {}
    domain = str(body.get("domain", "")).strip().lower()
    target = str(body.get("target", "")).strip()
    parsed = urlparse(target)
    if not domain or len(domain) > 253 or any(not p or len(p) > 63 for p in domain.split(".")):
        return jsonify(error="invalid_domain"), 400
    if any(c not in "abcdefghijklmnopqrstuvwxyz0123456789-." for c in domain):
        return jsonify(error="invalid_domain"), 400
    site_target = target.startswith("site:")
    if site_target:
        slug = target[5:].strip()
        if not re.fullmatch(r"[a-zA-Z0-9_-]{1,48}", slug) or not (WEB_ROOT / slug).is_dir():
            return jsonify(error="invalid_target", message="Target site: harus menunjuk folder website yang sudah di-upload"), 400
    elif parsed.scheme not in ("http", "https") or not parsed.hostname:
        return jsonify(error="invalid_target", message="Target harus site:nama-folder atau URL http/https"), 400
    items = [x for x in items if x.get("domain") != domain]
    items.append({"domain": domain, "target": target, "status": "active" if site_target else "pending", "ssl": parsed.scheme == "https"})
    write_domains(items)
    return jsonify(ok=True, domain=domain), 201


@app.get("/api/hosting")
def hosting():
    sites = []
    try:
        for entry in sorted(WEB_ROOT.iterdir()):
            if entry.is_dir():
                domains = [x.get("domain", "") for x in read_domains()
                           if x.get("target") == "site:" + entry.name]
                sites.append({"name": entry.name, "domain": ", ".join(domains),
                              "root": str(entry), "running": (entry / "index.html").is_file()})
    except OSError:
        pass
    return jsonify(sites=sites, web_root=str(WEB_ROOT),
                   max_upload_mb=int(os.getenv("MAYSEE_MAX_UPLOAD_MB", "32")))


@app.post("/api/hosting/upload")
def hosting_upload():
    if "file" not in request.files:
        return jsonify(error="missing_file", message="Pilih file ZIP website"), 400
    uploaded = request.files["file"]
    if not (uploaded.filename or "").lower().endswith(".zip"):
        return jsonify(error="invalid_file", message="Hanya file .zip yang diterima"), 400
    slug = re.sub(r"[^a-zA-Z0-9_-]", "-", request.form.get("site_name", "website").strip())[:48].strip("-_") or "website"
    archive_bytes = uploaded.read()
    if not archive_bytes or len(archive_bytes) > app.config["MAX_CONTENT_LENGTH"]:
        return jsonify(error="upload_too_large", message="ZIP kosong atau melebihi batas upload"), 413
    destination = WEB_ROOT / slug
    staging = Path(tempfile.mkdtemp(prefix=".maysee-upload-", dir=str(WEB_ROOT)))
    try:
        with zipfile.ZipFile(io.BytesIO(archive_bytes)) as zf:
            members = zf.infolist()
            if len(members) > 5000:
                return jsonify(error="too_many_files", message="ZIP berisi terlalu banyak file"), 400
            total_uncompressed = 0
            for info in members:
                member_path = Path(info.filename.replace("\\", "/"))
                mode = (info.external_attr >> 16) & 0xFFFF
                if member_path.is_absolute() or ".." in member_path.parts or (mode & 0o170000) == 0o120000:
                    return jsonify(error="unsafe_archive", message="ZIP mengandung path atau symlink berbahaya"), 400
                total_uncompressed += info.file_size
                if total_uncompressed > 128 * 1024 * 1024:
                    return jsonify(error="archive_too_large", message="Hasil ekstrak melebihi 128 MB"), 413
            zf.extractall(staging)
        children = list(staging.iterdir())
        source = children[0] if len(children) == 1 and children[0].is_dir() else staging
        if not (source / "index.html").is_file():
            return jsonify(error="missing_index", message="index.html tidak ditemukan pada ZIP"), 400
        backup = WEB_ROOT / ("." + slug + ".previous")
        if backup.exists():
            shutil.rmtree(backup)
        if destination.exists():
            destination.rename(backup)
        try:
            if source == staging:
                staging.rename(destination)
            else:
                source.rename(destination)
            if backup.exists():
                shutil.rmtree(backup)
        except Exception:
            if backup.exists() and not destination.exists():
                backup.rename(destination)
            raise
        return jsonify(ok=True, name=slug, root=str(destination),
                       url_path="/sites/" + slug + "/",
                       message="Website " + slug + " berhasil dipasang"), 201
    except zipfile.BadZipFile:
        return jsonify(error="invalid_zip", message="File ZIP rusak atau tidak valid"), 400
    except OSError as exc:
        return jsonify(error="extract_failed", message=str(exc)), 500
    finally:
        if staging.exists():
            shutil.rmtree(staging, ignore_errors=True)


@app.post("/api/command")
def command():
    body = request.get_json(silent=True) or {}
    cmd = str(body.get("command", "")).strip().lower()
    if cmd in ("status", "refresh"):
        return jsonify(ok=True, message="Status diperbarui")
    return jsonify(
        error="unsupported_command",
        message="Perintah shell jarak jauh dinonaktifkan demi keamanan. Kelola proses dari terminal server."
    ), 501


@app.get("/health")
def health():
    # PID lets the launcher prove it is talking to the process it just started,
    # not an older instance that still owns the port.
    return jsonify(ok=True, service="maysee-server", pid=os.getpid(),
                   started_at=int(time.time() - (time.monotonic() - STARTED)))


def site_for_request():
    host = request.host.split(":", 1)[0].lower().rstrip(".")
    for item in read_domains():
        if item.get("domain", "").lower() == host and str(item.get("target", "")).startswith("site:"):
            slug = str(item["target"])[5:]
            candidate = (WEB_ROOT / slug).resolve()
            if candidate.is_relative_to(WEB_ROOT) and candidate.is_dir():
                return candidate
    return WEB_ROOT / "default"


@app.get("/")
def website_home():
    site_dir = site_for_request()
    if not (site_dir / "index.html").is_file():
        return ("<!doctype html><html><head><meta name='viewport' content='width=device-width'>"
                "<title>Maysee Hosting</title></head><body style='font-family:system-ui;max-width:720px;"
                "margin:12vh auto;padding:24px;background:#101522;color:#eef'>"
                "<h1>Maysee Hosting aktif</h1><p>Upload ZIP website melalui aplikasi Maysee.</p></body></html>")
    return send_from_directory(str(site_dir), "index.html")


@app.get("/<path:site_path>")
def website_files(site_path):
    if site_path.startswith("api/") or site_path == "health":
        abort(404)
    site_dir = site_for_request().resolve()
    candidate = (site_dir / site_path).resolve()
    if not candidate.is_relative_to(site_dir):
        abort(404)
    if candidate.is_dir():
        candidate = candidate / "index.html"
    if not candidate.is_file():
        abort(404)
    return send_from_directory(str(site_dir), str(candidate.relative_to(site_dir)))


@app.get("/sites/<site_name>/")
def named_site_home(site_name):
    if not re.fullmatch(r"[a-zA-Z0-9_-]{1,48}", site_name):
        abort(404)
    site_dir = (WEB_ROOT / site_name).resolve()
    if not site_dir.is_relative_to(WEB_ROOT) or not (site_dir / "index.html").is_file():
        abort(404)
    return send_from_directory(str(site_dir), "index.html")


@app.get("/sites/<site_name>/<path:site_path>")
def named_site_files(site_name, site_path):
    if not re.fullmatch(r"[a-zA-Z0-9_-]{1,48}", site_name):
        abort(404)
    site_dir = (WEB_ROOT / site_name).resolve()
    candidate = (site_dir / site_path).resolve()
    if not candidate.is_relative_to(site_dir) or not candidate.is_file():
        abort(404)
    return send_from_directory(str(site_dir), str(candidate.relative_to(site_dir)))


if __name__ == "__main__":
    # Run one stable Flask process; the launcher verifies this PID via /health.
    app.run(host=HOST, port=PORT, debug=False, use_reloader=False, threaded=True)
