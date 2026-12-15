#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
if [ ! -d .venv ]; then
  echo "Belum diinstal. Jalankan ./install.sh"
  exit 1
fi
set -a
. ./.env
set +a
exec .venv/bin/python agent.py
