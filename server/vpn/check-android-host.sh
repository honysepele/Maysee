#!/data/data/com.termux/files/usr/bin/bash
# Read-only capability check for an Android 7 Termux host.
set -u
echo "MAYSEE ANDROID VPN HOST CHECK"
echo "-----------------------------"
echo "Android release : ${ANDROID_VERSION:-unknown}"
echo "Kernel          : $(uname -r 2>/dev/null || echo unknown)"
echo "UID             : $(id -u 2>/dev/null || echo unknown)"
if [ "$(id -u 2>/dev/null || echo 1)" -eq 0 ]; then
  echo "Root            : yes"
else
  echo "Root            : no"
fi
for bin in ip iptables wg wg-quick su; do
  if command -v "$bin" >/dev/null 2>&1; then
    echo "$bin : available ($(command -v "$bin"))"
  else
    echo "$bin : missing"
  fi
done
if [ -c /dev/net/tun ] || [ -e /dev/net/tun ]; then
  echo "TUN device      : present"
else
  echo "TUN device      : not accessible"
fi
if [ -r /proc/sys/net/ipv4/ip_forward ]; then
  printf "IPv4 forwarding: "
  cat /proc/sys/net/ipv4/ip_forward
else
  echo "IPv4 forwarding: cannot read"
fi
if command -v iptables >/dev/null 2>&1; then
  if iptables -L -n >/dev/null 2>&1; then
    echo "iptables access : permitted"
  else
    echo "iptables access : denied (expected without root)"
  fi
fi
echo
echo "RESULT:"
if [ "$(id -u 2>/dev/null || echo 1)" -ne 0 ]; then
  echo "Termux non-root cannot enable kernel forwarding/NAT for a full VPN gateway."
  echo "This check is read-only; it does not configure or start a VPN."
fi
