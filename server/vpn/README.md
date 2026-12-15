# Maysee VPN Gateway (WireGuard)

This is a real layer-3 VPN endpoint for the Maysee Android client. The VPN endpoint must be a Linux VPS with a public IPv4 address; the existing Termux phone server and Cloudflare HTTP Tunnel are not VPN endpoints.

## 1. Requirements

- Ubuntu 22.04+ or Debian 12+ VPS with a public IPv4 address.
- Root/sudo access.
- UDP port 51820 open in both the VPS provider firewall/security group and the host firewall.
- A reachable internet connection on the client phone.

A VPS provider/account and its network charges are separate from this repository. The VPS is the internet egress point, so client traffic uses VPS bandwidth, not the server phone's mobile-data quota.

## 2. Install the WireGuard endpoint

On the VPS:

```bash
git clone https://github.com/honysepele/Maysee.git
cd Maysee/server/vpn
sudo VPN_ENDPOINT=YOUR_VPS_PUBLIC_IP bash install-wireguard.sh
```

The installer:
- installs WireGuard tools;
- enables IPv4 forwarding;
- configures NAT from the VPN subnet to the VPS internet interface;
- creates the first peer and starts `wg-quick@wg0`;
- writes a client profile to `/etc/wireguard/clients/maysee-client.conf` with root-only permissions.

It refuses to overwrite an existing `/etc/wireguard/wg0.conf`. Back up and inspect an existing VPN before changing it.

If UFW is active, the installer adds the UDP rule. Also allow UDP 51820 in the VPS provider firewall. Check with:

```bash
sudo wg show
sudo systemctl status wg-quick@wg0
```

## 3. Verify before using the Android app

Transfer `/etc/wireguard/clients/maysee-client.conf` to the client phone using a secure channel. Do not paste its private key into a chat, issue, screenshot, or public repository. Import it into the official WireGuard Android app for the first connectivity test. Open a website or check the public IP; it should show the VPS egress IP. A successful handshake appears in `sudo wg show`.

## 4. Maysee integration status

The installer is the VPS endpoint foundation. The Maysee Android app still needs its WireGuard tunnel integration and user-consented Android `VpnService` flow before it can connect from inside Maysee. Until that app work is complete and tested, the Maysee dashboard must report the VPN as not connected. Cloudflare Quick Tunnel remains only for HTTP/API access and does not carry VPN packets.

## 5. Important limits

- This setup routes IPv4 traffic through the VPS. IPv6 is not routed by this initial profile.
- The client still needs some internet connection to reach the VPS endpoint; VPN cannot create internet access without an underlying connection or bypass a carrier's data billing.
- Do not expose WireGuard client private keys through the Flask status API.
