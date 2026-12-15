#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
echo " __  __   _   __   __ ____  _____ _____"
echo "|  \/  | / \  \ \ / / / ___|| ____| ____|"
echo "| |\/| |/ _ \  \ V /  \___ \|  _| |  _|"
echo "| |  | / ___ \  | |    ___) | |___| |___"
echo "|_|  |_/_/   \_\ |_|   |____/|_____|_____/"
echo "              MAYSEE SERVER"
echo
if command -v pkg >/dev/null 2>&1; then
  echo "[+] Termux detected"
  pkg update -y
  pkg install -y python
elif command -v apt-get >/dev/null 2>&1; then
  echo "[+] Debian/Ubuntu detected"
  sudo apt-get update
  sudo apt-get install -y python3 python3-venv python3-pip
else
  echo "[!] Install Python 3.10+ and pip manually, then rerun."
  exit 1
fi
python3 -m venv .venv 2>/dev/null || python -m venv .venv
. .venv/bin/activate
python -m pip install --upgrade pip
pip install -r requirements.txt
if [ ! -f .env ]; then
  cp .env.example .env
  python - <<'PY'
import secrets
from pathlib import Path
p = Path(".env")
s = p.read_text()
s = s.replace("CHANGE_THIS_TO_A_LONG_RANDOM_SECRET", secrets.token_urlsafe(36))
p.write_text(s)
PY
  echo "[+] Secret API dibuat otomatis di server/.env"
fi
mkdir -p data sites
echo
echo "[OK] Instalasi selesai."
echo "Jalankan: ./start.sh"
echo "Edit konfigurasi: nano .env"
