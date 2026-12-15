#!/usr/bin/env bash
set -Eeuo pipefail
cd "$(dirname "$0")"
echo " __  __   _   __   __ ____  _____ _____"
echo "|  \/  | / \  \ \ / / / ___|| ____| ____|"
echo "| |\/| |/ _ \  \ V /  \___ \|  _| |  _|"
echo "| |  | / ___ \  | |    ___) | |___| |___"
echo "|_|  |_/_/   \_\ |_|   |____/|_____|_____/"
echo "             MAYSEE AUTO INSTALLER"
echo
if command -v pkg >/dev/null 2>&1; then
  echo "[+] Termux terdeteksi"
  pkg update -y
  pkg install -y python git curl
  echo "[+] Memasang Cloudflare Tunnel..."
  if ! command -v cloudflared >/dev/null 2>&1; then
    pkg install -y cloudflared || {
      echo "[WARN] Paket cloudflared tidak tersedia di mirror Termux ini."
      echo "       API lokal tetap dapat berjalan; akses luar jaringan belum aktif."
      echo "       Coba: termux-change-repo, pilih mirror resmi, lalu pkg install cloudflared"
    }
  fi
  PYTHON=python
elif command -v apt-get >/dev/null 2>&1; then
  echo "[+] Ubuntu/Debian terdeteksi"
  if [ "$(id -u)" -eq 0 ]; then SUDO=""; else SUDO="sudo"; fi
  $SUDO apt-get update
  $SUDO apt-get install -y python3 python3-venv python3-pip git curl
  PYTHON=python3
else
  echo "[!] Sistem tidak didukung. Butuh Termux atau Ubuntu/Debian."
  exit 1
fi

if [ ! -d .venv ]; then "$PYTHON" -m venv .venv; fi
. .venv/bin/activate
python -m pip install --no-cache-dir -r requirements.txt

if [ ! -f .env ]; then
  cp .env.example .env
  python - <<'PY'
import secrets
from pathlib import Path
p = Path(".env")
s = p.read_text()
s = s.replace("CHANGE_THIS_TO_A_LONG_RANDOM_SECRET", secrets.token_urlsafe(40))
p.write_text(s)
PY
  echo "[+] Token API acak dibuat otomatis."
fi
mkdir -p data sites
chmod 700 data
chmod 600 .env

# Install a global launcher that always calls this repository's current script.
COMMAND_DIR=""
if [ -n "${PREFIX:-}" ] && [ -d "$PREFIX/bin" ] && [ -w "$PREFIX/bin" ]; then
  COMMAND_DIR="$PREFIX/bin"
elif [ -d /usr/local/bin ] && [ -w /usr/local/bin ]; then
  COMMAND_DIR="/usr/local/bin"
else
  COMMAND_DIR="$HOME/.local/bin"
  mkdir -p "$COMMAND_DIR"
fi
SERVER_PATH="$(pwd)"
# printf dengan tanda kutip tunggal: "$@" ditulis apa adanya ke file launcher,
# sehingga argumen seperti "status" dan "logs" diteruskan ke script maysee.
{
  printf '%s\n' '#!/usr/bin/env bash'
  printf 'exec bash "%s/maysee" "$@"\n' "$SERVER_PATH"
} > "$COMMAND_DIR/maysee"
chmod 755 "$COMMAND_DIR/maysee"
echo "[OK] Perintah global terpasang: $COMMAND_DIR/maysee"

if command -v systemctl >/dev/null 2>&1 && [ "$(uname -s)" = "Linux" ] && command -v apt-get >/dev/null 2>&1; then
  SERVICE_USER="$(id -un)"
  SERVICE_DIR="$(pwd)"
  $SUDO tee /etc/systemd/system/maysee.service >/dev/null <<EOF
[Unit]
Description=Maysee Server API
After=network-online.target
Wants=network-online.target

[Service]
Type=simple
User=$SERVICE_USER
WorkingDirectory=$SERVICE_DIR
EnvironmentFile=$SERVICE_DIR/.env
ExecStart=$SERVICE_DIR/.venv/bin/python $SERVICE_DIR/agent.py
Restart=on-failure
RestartSec=4
NoNewPrivileges=true
PrivateTmp=true

[Install]
WantedBy=multi-user.target
EOF
  $SUDO systemctl daemon-reload
  $SUDO systemctl enable maysee
  echo "[+] Auto-start systemd VPS diaktifkan."
fi

echo
echo "[OK] Instalasi selesai. Berikutnya cukup ketik: maysee"
echo "Token API tersimpan aman di server/.env; tidak ditampilkan di layar."
if ! command -v cloudflared >/dev/null 2>&1; then
  echo "[WARN] cloudflared belum terpasang: URL publik belum tersedia."
fi
