#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
PID_FILE="data/maysee.pid"
LOG_FILE="data/server.log"
mkdir -p data sites
cyan='\033[96m'; purple='\033[95m'; green='\033[92m'; red='\033[91m'; yellow='\033[93m'; reset='\033[0m'
banner() {
  clear 2>/dev/null || true
  printf "\${cyan}"
  cat <<'ART'
 __  __   _   __   __ ____  _____ _____
|  \/  | / \  \ \ / / / ___|| ____| ____|
| |\/| |/ _ \  \ V /  \___ \|  _| |  _|
| |  | / ___ \  | |    ___) | |___| |___|
|_|  |_/_/   \_\ |_|   |____/|_____|_____|
ART
  printf "\${purple}             SERVER CONTROL CENTER\${reset}\n"
  printf "\${cyan}=================================================\${reset}\n"
}
load_env() { if [ -f .env ]; then set -a; . ./.env; set +a; fi; }
is_running() { [ -f "$PID_FILE" ] && kill -0 "$(cat "$PID_FILE")" 2>/dev/null; }
start_server() {
  if is_running; then echo -e "\${yellow}[!] Server sudah berjalan (PID $(cat "$PID_FILE"))\${reset}"; return; fi
  if [ ! -x .venv/bin/python ]; then echo -e "\${red}[!] Jalankan ./install.sh dahulu\${reset}"; return; fi
  load_env
  nohup .venv/bin/python agent.py >> "$LOG_FILE" 2>&1 &
  echo $! > "$PID_FILE"
  sleep 1
  if is_running; then echo -e "\${green}[OK] Server aktif pada port \${MAYSEE_PORT:-9090}\${reset}"; else echo -e "\${red}[ERR] Server gagal. Periksa $LOG_FILE\${reset}"; fi
}
stop_server() {
  if is_running; then kill "$(cat "$PID_FILE")" || true; rm -f "$PID_FILE"; echo -e "\${yellow}[OK] Sinyal stop dikirim\${reset}"
  else rm -f "$PID_FILE"; echo -e "\${yellow}[i] Server sedang mati\${reset}"; fi
}
show_status() {
  load_env
  if is_running; then echo -e "STATUS : \${green}ONLINE\${reset} (PID $(cat "$PID_FILE"))"; else echo -e "STATUS : \${red}OFFLINE\${reset}"; fi
  echo "API    : http://127.0.0.1:\${MAYSEE_PORT:-9090}"
  if command -v curl >/dev/null 2>&1; then curl -fsS "http://127.0.0.1:\${MAYSEE_PORT:-9090}/health" 2>/dev/null || true; echo; fi
}
while true; do
  banner
  show_status
  printf "\${cyan}-------------------------------------------------\${reset}\n"
  echo " [1] START SERVER"
  echo " [2] STOP SERVER"
  echo " [3] RESTART SERVER"
  echo " [4] LIHAT LOG"
  echo " [5] INSTALL / UPDATE DEPENDENCIES"
  echo " [6] JALANKAN CLOUDFLARE QUICK TUNNEL"
  echo " [0] EXIT"
  printf "\${purple}maysee@server > \${reset}"
  read -r choice
  case "$choice" in
    1) start_server ;;
    2) stop_server ;;
    3) stop_server; sleep 1; start_server ;;
    4) if [ -f "$LOG_FILE" ]; then tail -n 40 "$LOG_FILE"; else echo "Log belum tersedia"; fi ;;
    5) ./install.sh ;;
    6) if command -v cloudflared >/dev/null 2>&1; then load_env; cloudflared tunnel --url "http://127.0.0.1:\${MAYSEE_PORT:-9090}"; else echo "cloudflared belum terpasang. Install dari dokumentasi resmi Cloudflare."; fi ;;
    0) exit 0 ;;
    *) echo "Pilihan tidak dikenal" ;;
  esac
  echo
  read -r -p "Tekan Enter untuk kembali ke menu..." _
done
