#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p data sites
PID_FILE="data/maysee.pid"
TUNNEL_PID="data/cloudflared.pid"
PROXY_PID="data/proxy.pid"
PROXY_LOG="data/proxy.log"
API_LOG="data/server.log"
TUNNEL_LOG="data/cloudflared.log"

cyan='\033[96m'; green='\033[92m'; red='\033[91m'; yellow='\033[93m'; reset='\033[0m'
load_env() {
  if [ ! -f .env ]; then
    echo "[ERR] .env belum ada. Jalankan ./install.sh dahulu."
    exit 1
  fi
  set -a
  . ./.env
  set +a
}
alive() { [ -f "$1" ] && kill -0 "$(cat "$1")" 2>/dev/null; }

printf '%b' "$cyan"
cat <<'ART'
 __  __   _   __   __ ____  _____ _____
|  \/  | / \  \ \ / / / ___|| ____| ____|
| |\/| |/ _ \  \ V /  \___ \|  _| |  _|
| |  | / ___ \  | |    ___) | |___| |___|
|_|  |_/_/   \_\ |_|   |____/|_____|_____/
             MAYSEE ONE-CLICK START
ART
printf '%b\n' "$reset"

load_env
# Keep SOCKS5 credentials separate from the API admin token. Generate once,
# persist in .env, and never overwrite an existing password.
if [ -z "${MAYSEE_PROXY_PASSWORD:-}" ]; then
  PROXY_SECRET="$(.venv/bin/python -c 'import secrets; print(secrets.token_urlsafe(24))' 2>/dev/null || python -c 'import secrets; print(secrets.token_urlsafe(24))')"
  printf '\\nMAYSEE_PROXY_PASSWORD=%s\\n' "$PROXY_SECRET" >> .env
  export MAYSEE_PROXY_PASSWORD="$PROXY_SECRET"
  echo "[+] Password SOCKS5 terpisah berhasil dibuat dan disimpan di server/.env."
fi
if [ ! -x .venv/bin/python ]; then
  echo "[ERR] Dependencies belum terpasang. Jalankan ./install.sh"
  exit 1
fi

PORT="${MAYSEE_PORT:-9090}"
# Find stale Maysee API processes even when an old PID file was lost.
# Only stop processes whose working directory is this exact server folder.
mapfile -t OLD_PIDS < <(.venv/bin/python - "$PWD" <<'PY'
import os, sys
root = os.path.realpath(sys.argv[1])
for entry in os.listdir("/proc"):
    if not entry.isdigit():
        continue
    try:
        cwd = os.path.realpath(f"/proc/{entry}/cwd")
        raw = open(f"/proc/{entry}/cmdline", "rb").read()
        argv = [part.decode(errors="ignore") for part in raw.split(bytes([0])) if part]
        # Match the actual script argument, not the executable path. The
        # repository path itself contains "Maysee" and must not exclude it.
        is_agent = len(argv) > 1 and (argv[1] == "agent.py" or argv[1].endswith("/agent.py"))
        if cwd == root and is_agent:
            print(entry)
    except (OSError, IndexError):
        pass
PY
)
for OLD_PID in "${OLD_PIDS[@]}"; do
  [ "$OLD_PID" = "$" ] && continue
  echo "[i] Menghentikan proses Maysee lama (PID $OLD_PID)..."
  kill "$OLD_PID" 2>/dev/null || true
done
for _ in $(seq 1 20); do
  STILL_RUNNING=0
  for OLD_PID in "${OLD_PIDS[@]}"; do
    if kill -0 "$OLD_PID" 2>/dev/null; then STILL_RUNNING=1; fi
  done
  [ "$STILL_RUNNING" -eq 0 ] && break
  sleep 0.25
done
rm -f "$PID_FILE"

# Start with a fresh log so old requests cannot be mistaken for this session.
: > "$API_LOG"
nohup .venv/bin/python agent.py >> "$API_LOG" 2>&1 &
NEW_PID=$!
echo "$NEW_PID" > "$PID_FILE"
echo "[+] API dimulai dengan PID baru: $NEW_PID"

# A response from an old process is NOT a successful start. Verify the PID
# reported by /health is exactly the process launched above.
ready=0
for _ in $(seq 1 25); do
  if ! kill -0 "$NEW_PID" 2>/dev/null; then break; fi
  if .venv/bin/python - "$PORT" "$NEW_PID" <<'PY'
import json, sys, urllib.request
try:
    with urllib.request.urlopen("http://127.0.0.1:%s/health" % sys.argv[1], timeout=1) as r:
        data = json.load(r)
    raise SystemExit(0 if int(data.get("pid", -1)) == int(sys.argv[2]) else 1)
except Exception:
    raise SystemExit(1)
PY
  then ready=1; break; fi
  sleep 1
done
if [ "$ready" -ne 1 ]; then
  echo "[ERR] API baru tidak berhasil mengambil port $PORT."
  echo "[ERR] Jika port dipakai aplikasi lain, Maysee tidak akan mematikannya otomatis."
  rm -f "$PID_FILE"
  echo "[ERR] Log proses terbaru:"
  tail -n 40 "$API_LOG" || true
  exit 1
fi
printf '%b\n' "${green}[OK] API aktif: http://127.0.0.1:$PORT$reset"

# Start authenticated SOCKS5 TCP proxy for devices on the same LAN/hotspot.
PROXY_PORT="${MAYSEE_PROXY_PORT:-1080}"
if alive "$PROXY_PID"; then
  echo "[i] SOCKS5 proxy sudah berjalan"
else
  rm -f "$PROXY_PID"
  : > "$PROXY_LOG"
  nohup .venv/bin/python proxy.py >> "$PROXY_LOG" 2>&1 &
  echo $! > "$PROXY_PID"
  echo "[+] SOCKS5 TCP proxy dimulai pada port $PROXY_PORT"
fi

if command -v cloudflared >/dev/null 2>&1; then
  # A named tunnel is required for remote TCP proxying. Quick Tunnel is HTTP-only.
  if [ -n "${MAYSEE_CF_TUNNEL_TOKEN:-}" ]; then
    if alive "$TUNNEL_PID" && [ "$(cat data/cloudflared.mode 2>/dev/null || true)" != "named" ]; then
      kill "$(cat "$TUNNEL_PID")" 2>/dev/null || true
      rm -f "$TUNNEL_PID"
    fi
    if alive "$TUNNEL_PID"; then
      echo "[i] Cloudflare named tunnel sudah berjalan"
    else
      rm -f "$TUNNEL_PID"
      : > "$TUNNEL_LOG"
      nohup cloudflared tunnel --no-autoupdate run --token "$MAYSEE_CF_TUNNEL_TOKEN" >> "$TUNNEL_LOG" 2>&1 &
      echo $! > "$TUNNEL_PID"
      echo "named" > data/cloudflared.mode
      echo "[+] Cloudflare named tunnel dimulai (token tidak ditampilkan)"
    fi
    echo "[i] Pastikan hostname TCP di Cloudflare diarahkan ke tcp://127.0.0.1:$PROXY_PORT dan dilindungi Cloudflare Access."
  else
    if alive "$TUNNEL_PID" && [ "$(cat data/cloudflared.mode 2>/dev/null || true)" = "named" ]; then
      kill "$(cat "$TUNNEL_PID")" 2>/dev/null || true
      rm -f "$TUNNEL_PID"
    fi
    if alive "$TUNNEL_PID"; then
      echo "[i] Cloudflare Quick Tunnel sudah berjalan"
    else
      rm -f "$TUNNEL_PID"
      : > "$TUNNEL_LOG"
      nohup cloudflared tunnel --no-autoupdate --url "http://127.0.0.1:$PORT" > "$TUNNEL_LOG" 2>&1 &
      echo $! > "$TUNNEL_PID"
      echo "quick" > data/cloudflared.mode
      echo "[+] Memulai Cloudflare Quick Tunnel (HTTP/API saja)..."
    fi
    PUBLIC_URL=""
    for _ in $(seq 1 25); do
      PUBLIC_URL="$(grep -Eo 'https://[a-zA-Z0-9.-]+\.trycloudflare\.com' "$TUNNEL_LOG" | tail -n 1 || true)"
      [ -n "$PUBLIC_URL" ] && break
      sleep 1
    done
    if [ -n "$PUBLIC_URL" ]; then
      printf '%b\n' "${green}[OK] URL publik API: $PUBLIC_URL$reset"
      echo "$PUBLIC_URL" > data/public-url.txt
    else
      printf '%b\n' "${yellow}[WARN] Tunnel belum memberi URL. Periksa log: $TUNNEL_LOG$reset"
    fi
  fi
else
  printf '%b\n' "${yellow}[WARN] cloudflared belum terpasang; API lokal tetap aktif.$reset"
  echo "Pasang cloudflared dari dokumentasi resmi Cloudflare, lalu jalankan ulang ./run-all.sh"
fi

echo
echo "API status : http://127.0.0.1:$PORT/health"
echo "API log    : $API_LOG"
echo "Tunnel log : $TUNNEL_LOG"
echo "Hentikan   : ./stop-all.sh"
echo "Panel      : ./panel.sh"
