#!/usr/bin/env bash
set -euo pipefail

HOSTNAME="${1:-}"
LOCAL_PORT="${2:-1081}"

if [ -z "$HOSTNAME" ]; then
  echo "Pakai: $0 hostname-tcp.domain-anda.com [port-lokal]"
  exit 2
fi
if ! command -v cloudflared >/dev/null 2>&1; then
  echo "[ERR] cloudflared belum terpasang di perangkat klien."
  echo "Unduh binary resmi: https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/"
  exit 1
fi
case "$HOSTNAME" in
  *://*|*/*) echo "[ERR] Masukkan hostname saja, tanpa https:// atau path."; exit 2 ;;
esac
case "$LOCAL_PORT" in
  ''|*[!0-9]*) echo "[ERR] Port lokal harus angka."; exit 2 ;;
esac

echo "[i] Membuka Cloudflare Access TCP ke $HOSTNAME"
echo "[i] Setelah tersambung, atur aplikasi klien ke SOCKS5 127.0.0.1:$LOCAL_PORT"
echo "[i] Username/password SOCKS5 sama dengan MAYSEE_PROXY_USER dan MAYSEE_PROXY_PASSWORD di server."
echo "[i] Hentikan tunnel dengan Ctrl+C."
exec cloudflared access tcp --hostname "$HOSTNAME" --url "127.0.0.1:$LOCAL_PORT"
