#!/usr/bin/env bash
set -Eeuo pipefail
SERVER_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$SERVER_DIR"

echo "[+] Memeriksa folder Maysee..."
if ! git rev-parse --is-inside-work-tree >/dev/null 2>&1; then
  echo "[ERR] Folder ini bukan hasil git clone: $SERVER_DIR"
  echo "[TIP] Jalankan: cd ~/Maysee/server && bash ./update.sh"
  exit 1
fi

echo "[+] Mengambil kode terbaru dari GitHub (tanpa menghapus .env atau data)..."
if ! git pull --ff-only; then
  echo "[ERR] Update Git gagal. Periksa koneksi internet atau perubahan lokal."
  echo "[SAFE] .env dan server/data tidak dihapus atau di-reset."
  exit 1
fi

if [ ! -x .venv/bin/python ]; then
  echo "[+] Virtualenv belum ada; menjalankan installer..."
  bash ./install.sh
else
  echo "[+] Memperbarui dependensi Python..."
  .venv/bin/python -m pip install --disable-pip-version-check --no-cache-dir -r requirements.txt
fi

# Refresh the global command so it always points to this checkout.
COMMAND_DIR=""
if [ -n "${PREFIX:-}" ] && [ -d "$PREFIX/bin" ] && [ -w "$PREFIX/bin" ]; then
  COMMAND_DIR="$PREFIX/bin"
elif [ -d /usr/local/bin ] && [ -w /usr/local/bin ]; then
  COMMAND_DIR="/usr/local/bin"
else
  COMMAND_DIR="$HOME/.local/bin"
  mkdir -p "$COMMAND_DIR"
fi
cat > "$COMMAND_DIR/maysee" <<EOF
#!/usr/bin/env bash
exec bash "$SERVER_DIR/maysee" "\$@"
EOF
chmod 755 "$COMMAND_DIR/maysee"

echo "[OK] Maysee berhasil diperbarui."
echo "[INFO] Versi aktif: $(git rev-parse --short HEAD)"
echo "[INFO] Perintah global diperbarui: $COMMAND_DIR/maysee"
echo "[NEXT] Jalankan: maysee"
