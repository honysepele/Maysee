#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
PID_FILE="data/maysee.pid"
LOG_FILE="data/server.log"
TUNNEL_PID="data/cloudflared.pid"
TUNNEL_LOG="data/cloudflared.log"
mkdir -p data sites
cyan='\033[96m'; purple='\033[95m'; green='\033[92m'; red='\033[91m'; yellow='\033[93m'; reset='\033[0m'

banner() {
  clear 2>/dev/null || true
  printf '%b' "$cyan"
  cat <<'ART'
 __  __   _   __   __ ____  _____ _____
|  \/  | / \  \ \ / / / ___|| ____| ____|
| |\/| |/ _ \  \ V /  \___ \|  _| |  _|
| |  | / ___ \  | |    ___) | |___| |___|
|_|  |_/_/   \_\ |_|   |____/|_____|_____|
ART
  printf '%b' "$purple"
  echo "             SERVER CONTROL CENTER"
  printf '%b' "$cyan"
  echo "=================================================="
  printf '%b\n' "$reset"
}
load_env() { if [ -f .env ]; then set -a; . ./.env; set +a; fi; }
is_running() { [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; }
is_tunnel_running() { [ -f "$TUNNEL_PID" ] && kill -0 "$(cat "$TUNNEL_PID")" 2>/dev/null; }

start_server() {
  if is_running; then printf '%b\n' "${yellow}[!] Server sudah berjalan (PID $(cat "$PID_FILE"))$reset"; return; fi
  if [ ! -x .venv/bin/python ]; then printf '%b\n' "${red}[!] Jalankan ./install.sh dahulu$reset"; return; fi
  load_env
  nohup .venv/bin/python agent.py >> "$LOG_FILE" 2>&1 &
  echo $! > "$PID_FILE"
  sleep 1
  if is_running; then printf '%b\n' "${green}[OK] API aktif pada port ${MAYSEE_PORT:-9090}$reset"; else rm -f "$PID_FILE"; printf '%b\n' "${red}[ERR] Gagal. Periksa $LOG_FILE$reset"; fi
}
stop_server() {
  if is_running; then kill "$(cat "$PID_FILE")" || true; rm -f "$PID_FILE"; printf '%b\n' "${yellow}[OK] Sinyal stop dikirim$reset"
  else rm -f "$PID_FILE"; echo "[i] Server sedang mati"; fi
}
start_tunnel() {
  load_env
  if is_tunnel_running; then echo "[i] Tunnel sudah berjalan"; return; fi
  if ! command -v cloudflared >/dev/null 2>&1; then
    echo "[!] cloudflared belum terpasang. Ikuti panduan resmi Cloudflare."
    return
  fi
  nohup cloudflared tunnel --no-autoupdate --url "http://127.0.0.1:${MAYSEE_PORT:-9090}" > "$TUNNEL_LOG" 2>&1 &
  echo $! > "$TUNNEL_PID"
  sleep 3
  if is_tunnel_running; then
    echo "[OK] Tunnel dimulai. URL akan muncul di log:"
    grep -Eo 'https://[a-zA-Z0-9.-]+\.trycloudflare\.com' "$TUNNEL_LOG" | tail -n 1 || true
    echo "Lihat menu log tunnel untuk detail."
  else
    rm -f "$TUNNEL_PID"
    echo "[ERR] Tunnel gagal dimulai. Periksa log tunnel."
  fi
}
stop_tunnel() {
  if is_tunnel_running; then kill "$(cat "$TUNNEL_PID")" || true; rm -f "$TUNNEL_PID"; echo "[OK] Tunnel dihentikan"
  else rm -f "$TUNNEL_PID"; echo "[i] Tunnel tidak berjalan"; fi
}
show_status() {
  load_env
  if is_running; then printf 'API    : %bONLINE%b (PID %s)\n' "$green" "$reset" "$(cat "$PID_FILE")"; else printf 'API    : %bOFFLINE%b\n' "$red" "$reset"; fi
  if is_tunnel_running; then printf 'TUNNEL : %bONLINE%b\n' "$green" "$reset"; else printf 'TUNNEL : %bOFFLINE%b\n' "$yellow" "$reset"; fi
  echo "API URL: http://127.0.0.1:${MAYSEE_PORT:-9090}"
  echo "MODE   : $(command -v pkg >/dev/null 2>&1 && echo Termux || echo Linux/VPS)"
}
while true; do
  banner
  show_status
  printf '%b\n' "$cyan--------------------------------------------------$reset"
  echo " [1] START API SERVER"
  echo " [2] STOP API SERVER"
  echo " [3] RESTART API SERVER"
  echo " [4] LIHAT LOG API"
  echo " [5] INSTALL / UPDATE DEPENDENCIES"
  echo " [6] START CLOUDFLARE QUICK TUNNEL"
  echo " [7] STOP CLOUDFLARE TUNNEL"
  echo " [8] LIHAT LOG TUNNEL"
  echo " [9] UPDATE SOURCE DARI GITHUB"
  echo " [10] START SEMUA LAYANAN"
  echo " [11] STOP SEMUA LAYANAN"
  echo " [0] KELUAR"
  printf '%b' "$purple"
  read -r -p "maysee@server > " choice
  printf '%b' "$reset"
  case "$choice" in
    1) start_server ;;
    2) stop_server ;;
    3) stop_server; sleep 1; start_server ;;
    4) tail -n 60 "$LOG_FILE" 2>/dev/null || echo "Log belum tersedia" ;;
    5) ./install.sh ;;
    6) start_tunnel ;;
    7) stop_tunnel ;;
    8) tail -n 60 "$TUNNEL_LOG" 2>/dev/null || echo "Log tunnel belum tersedia" ;;
    9) ./update.sh ;;
    10) ./run-all.sh ;;
    11) ./stop-all.sh ;;
    0) exit 0 ;;
    *) echo "Pilihan tidak dikenal" ;;
  esac
  echo
  read -r -p "Tekan Enter untuk kembali ke menu..." _
done
