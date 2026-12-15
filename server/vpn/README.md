# Maysee VPN Gateway — Android server tanpa root

## Status dan batasan

Target perangkat server: Android 7, tanpa root, menjalankan Termux. Jangan jalankan
`install-wireguard.sh` di Termux; skrip itu khusus Ubuntu/Debian dengan akses root.

**Penting:** Termux tanpa root tidak memiliki hak untuk membuat interface TUN sistem,
mengaktifkan IP forwarding kernel, atau menambahkan aturan NAT/iptables. Karena itu,
Flask/Cloudflare/Termux saja tidak dapat menjadi gateway WireGuard yang meneruskan
seluruh internet HP klien melalui Wi-Fi atau data seluler HP server.

Aplikasi Android yang memakai `VpnService` dapat membuat interface VPN untuk
perangkat itu sendiri setelah izin pengguna. Itu tidak otomatis membuat perangkat
menjadi router VPN untuk perangkat lain.

## Pemeriksaan HP server

Di Termux, dari folder hasil clone Maysee:

```bash
bash server/vpn/check-android-host.sh
```

Skrip hanya membaca kondisi perangkat dan tidak mengubah konfigurasi, tidak
memerlukan root, serta tidak menyentuh `.env` atau `server/data`.

## Apa yang dapat berjalan sekarang

- Maysee Flask API dan dashboard tetap berjalan seperti biasa.
- Cloudflare Quick Tunnel hanya membawa HTTP/API, bukan paket VPN.
- Pemeriksaan akan menunjukkan apakah perangkat memiliki akses root, TUN, dan
  utilitas jaringan yang dibutuhkan.
- Jangan menganggap status API ONLINE sebagai status VPN atau gateway ONLINE.

## Agar HP klien benar-benar memakai internet HP server

Dibutuhkan jalur data-plane yang dapat menerima paket dari klien, meneruskannya
melalui uplink server, dan melakukan routing/NAT. Pada Android 7 tanpa root,
Termux tidak dapat mengaktifkan kemampuan kernel tersebut. Pilihan yang realistis
adalah perangkat server dengan root, router yang mendukung WireGuard, atau endpoint
Linux publik. Jangan memasukkan private key ke chat atau repository.

## Installer Linux (opsional, bukan untuk HP Android)

`install-wireguard.sh` tetap disediakan hanya untuk Ubuntu/Debian Linux yang
memiliki root dan IP publik. Jangan jalankan skrip tersebut pada Android/Termux.
