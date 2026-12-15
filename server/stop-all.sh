#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
stop_pid() {
  file="$1"
  label="$2"
  if [ -f "$file" ]; then
    pid="$(cat "$file" 2>/dev/null || true)"
    if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then
      kill "$pid" 2>/dev/null || true
      echo "[OK] Sinyal stop $label (PID $pid)"
    else
      echo "[i] $label sudah mati"
    fi
    rm -f "$file"
  else
    echo "[i] $label tidak berjalan"
  fi
}
stop_pid data/proxy.pid "SOCKS5 Proxy"
stop_pid data/cloudflared.pid "Cloudflare Tunnel"
stop_pid data/maysee.pid "Maysee API"
