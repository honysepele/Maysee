#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  echo "[ERR] Folder ini bukan hasil git clone. Update manual dari GitHub diperlukan."
  exit 1
fi
echo "[+] Mengambil update dari GitHub..."
git pull --ff-only
if [ -x .venv/bin/python ]; then
  . .venv/bin/activate
  python -m pip install -r requirements.txt
else
  echo "[!] Virtualenv belum ada. Jalankan ./install.sh"
  exit 1
fi
echo "[OK] Source dan dependensi diperbarui."
if command -v systemctl >/dev/null 2>&1 && systemctl is-enabled maysee >/dev/null 2>&1; then
  echo "Restart layanan VPS dengan: sudo systemctl restart maysee"
fi
