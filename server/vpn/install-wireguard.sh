#!/usr/bin/env bash
# Install a real WireGuard VPN endpoint on an Ubuntu/Debian VPS.
# Run as root: VPN_ENDPOINT=your.public.ip ./install-wireguard.sh
set -Eeuo pipefail
umask 077

if [[ "${EUID}" -ne 0 ]]; then
  echo "Jalankan dengan sudo/root." >&2
  exit 1
fi
if [[ -e /etc/wireguard/wg0.conf ]]; then
  echo "WireGuard wg0 sudah ada. Script tidak menimpa konfigurasi yang ada." >&2
  exit 1
fi
if ! . /etc/os-release || [[ "${ID:-}" != "ubuntu" && "${ID:-}" != "debian" ]]; then
  echo "Sistem yang didukung: Ubuntu atau Debian." >&2
  exit 1
fi

WG_PORT="${WG_PORT:-51820}"
VPN_SUBNET="${VPN_SUBNET:-10.66.0.0/24}"
VPN_SERVER_ADDR="${VPN_SERVER_ADDR:-10.66.0.1/24}"
VPN_CLIENT_ADDR="${VPN_CLIENT_ADDR:-10.66.0.2/32}"
VPN_ENDPOINT="${VPN_ENDPOINT:-}"
WG_IFACE="${WG_IFACE:-wg0}"

if [[ ! "$WG_PORT" =~ ^[0-9]+$ ]] || (( WG_PORT < 1 || WG_PORT > 65535 )); then
  echo "WG_PORT tidak valid." >&2; exit 1
fi
if [[ -z "$VPN_ENDPOINT" ]]; then
  if command -v curl >/dev/null 2>&1; then
    VPN_ENDPOINT="$(curl -4fsS --max-time 8 https://api.ipify.org || true)"
  fi
fi
if [[ -z "$VPN_ENDPOINT" ]]; then
  echo "Set VPN_ENDPOINT ke IP publik atau hostname VPS." >&2; exit 1
fi
if [[ ! "$VPN_ENDPOINT" =~ ^[A-Za-z0-9.-]+$ ]]; then
  echo "VPN_ENDPOINT hanya boleh berupa IPv4/hostname." >&2; exit 1
fi

PUBLIC_IF="$(ip -4 route get 1.1.1.1 | awk '{for(i=1;i<=NF;i++) if($i=="dev"){print $(i+1); exit}}')"
if [[ -z "$PUBLIC_IF" ]]; then
  echo "Interface internet VPS tidak terdeteksi." >&2; exit 1
fi

export DEBIAN_FRONTEND=noninteractive
apt-get update
apt-get install -y wireguard-tools iptables curl

install -d -m 700 /etc/wireguard /etc/wireguard/clients
SERVER_PRIVATE="$(wg genkey)"
SERVER_PUBLIC="$(printf '%s' "$SERVER_PRIVATE" | wg pubkey)"
CLIENT_PRIVATE="$(wg genkey)"
CLIENT_PUBLIC="$(printf '%s' "$CLIENT_PRIVATE" | wg pubkey)"
CLIENT_PSK="$(wg genpsk)"

printf '%s\n' 'net.ipv4.ip_forward=1' > /etc/sysctl.d/99-maysee-wireguard.conf
sysctl --system >/dev/null

cat > "/etc/wireguard/${WG_IFACE}.conf" <<EOF
[Interface]
Address = ${VPN_SERVER_ADDR}
ListenPort = ${WG_PORT}
PrivateKey = ${SERVER_PRIVATE}
SaveConfig = false
PostUp = iptables -A FORWARD -i ${WG_IFACE} -j ACCEPT; iptables -A FORWARD -o ${WG_IFACE} -j ACCEPT; iptables -t nat -A POSTROUTING -s ${VPN_SUBNET} -o ${PUBLIC_IF} -j MASQUERADE
PostDown = iptables -D FORWARD -i ${WG_IFACE} -j ACCEPT; iptables -D FORWARD -o ${WG_IFACE} -j ACCEPT; iptables -t nat -D POSTROUTING -s ${VPN_SUBNET} -o ${PUBLIC_IF} -j MASQUERADE

[Peer]
# Maysee initial client
PublicKey = ${CLIENT_PUBLIC}
PresharedKey = ${CLIENT_PSK}
AllowedIPs = ${VPN_CLIENT_ADDR}
EOF
chmod 600 "/etc/wireguard/${WG_IFACE}.conf"

cat > /etc/wireguard/clients/maysee-client.conf <<EOF
[Interface]
PrivateKey = ${CLIENT_PRIVATE}
Address = ${VPN_CLIENT_ADDR}
DNS = 1.1.1.1

[Peer]
PublicKey = ${SERVER_PUBLIC}
PresharedKey = ${CLIENT_PSK}
Endpoint = ${VPN_ENDPOINT}:${WG_PORT}
AllowedIPs = 0.0.0.0/0
PersistentKeepalive = 25
EOF
chmod 600 /etc/wireguard/clients/maysee-client.conf

if command -v ufw >/dev/null 2>&1 && ufw status 2>/dev/null | grep -q 'Status: active'; then
  ufw allow "${WG_PORT}/udp"
fi
systemctl enable --now "wg-quick@${WG_IFACE}"

echo
echo "[OK] WireGuard server aktif."
echo "Endpoint : ${VPN_ENDPOINT}:${WG_PORT}/udp"
echo "Interface: ${WG_IFACE}"
echo "Client config tersimpan aman di /etc/wireguard/clients/maysee-client.conf"
echo "Ambil file konfigurasi itu secara aman; jangan kirim private key lewat chat."
echo "Pastikan firewall/security-group VPS mengizinkan UDP port ${WG_PORT}."
echo "Status: wg show ${WG_IFACE}"
