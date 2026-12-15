#!/usr/bin/env bash
set -Eeuo pipefail
SERVER_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SERVER_DIR"
mkdir -p data
UPDATE_LOG="data/update.log"

if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  echo "[ERR] Folder ini bukan hasil git clone: $SERVER_DIR"
  exit 1
fi

if ! git pull --ff-only >"$UPDATE_LOG" 2>&1; then
  echo "[ERR] Update Git gagal. Detail: server/data/update.log"
  tail -n 15 "$UPDATE_LOG"
  exit 1
fi

if [ ! -x .venv/bin/python ]; then
  if ! bash ./install.sh >>"$UPDATE_LOG" 2>&1; then
    echo "[ERR] Instalasi dependensi gagal. Detail: server/data/update.log"
    tail -n 15 "$UPDATE_LOG"
    exit 1
  fi
else
  if ! .venv/bin/python -m pip install --disable-pip-version-check --no-cache-dir -r requirements.txt >>"$UPDATE_LOG" 2>&1; then
    echo "[ERR] Update dependensi gagal. Detail: server/data/update.log"
    tail -n 15 "$UPDATE_LOG"
    exit 1
  fi
fi

COMMAND_DIR=""
if [ -n "${PREFIX:-}" ] && [ -d "$PREFIX/bin" ] && [ -w "$PREFIX/bin" ]; then
  COMMAND_DIR="$PREFIX/bin"
elif [ -d /usr/local/bin ] && [ -w /usr/local/bin ]; then
  COMMAND_DIR="/usr/local/bin"
else
  COMMAND_DIR="$HOME/.local/bin"
  mkdir -p "$COMMAND_DIR"
fi
{
  printf '%s\n' '#!/usr/bin/env bash'
  printf 'exec bash "%s/maysee" "$@"\n' "$SERVER_DIR"
} > "$COMMAND_DIR/maysee"
chmod 755 "$COMMAND_DIR/maysee"

echo "[OK] Maysee diperbarui • versi $(git rev-parse --short HEAD)"
