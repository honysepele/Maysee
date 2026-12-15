# Maysee Server

Server berjalan **terpisah dari aplikasi Android**. Folder ini dapat dipasang pada Termux (HP Android) atau VPS Ubuntu/Debian. Aplikasi Android di `app/` berfungsi sebagai panel pemantau/pengelola koneksi API; server tetap berjalan mandiri pada perangkat hosting.

## Fitur

- REST API terautentikasi pada port `9090` (header default `X-Token`).
- Status CPU, RAM, disk, uptime, hostname, dan alamat LAN.
- Penyimpanan konfigurasi domain pada `data/domains.json`.
- Daftar folder website pada `sites/`.
- Panel terminal ASCII: start/stop/restart, status, log, tunnel, dan update source.
- VPS: layanan systemd otomatis aktif saat boot.
- Tidak menyediakan eksekusi shell bebas melalui API.

> **Batas hosting saat ini:** endpoint domain menyimpan konfigurasi saja; belum mengubah DNS, membuat SSL, atau memasang reverse proxy. Endpoint hosting hanya mendeteksi folder situs. Untuk melayani website publik, pasang Caddy/Nginx dan konfigurasi domain/DNS secara terpisah. Repo ini tidak membeli VPS, domain, atau layanan hosting.

## 1. Termux (HP Android)

Jalankan perintah berikut di Termux:

```bash
pkg update -y
pkg install -y git
git clone https://github.com/honysepele/Maysee.git
cd Maysee/server
chmod +x install.sh start.sh panel.sh update.sh
./install.sh
./panel.sh
```

Di menu panel, pilih **1** untuk menjalankan API dan **6** untuk memulai Cloudflare Quick Tunnel (jika `cloudflared` sudah terpasang). URL tunnel ditampilkan pada log. Masukkan URL HTTPS `trycloudflare.com` ke pengaturan koneksi aplikasi Maysee.

Agar server HP tetap berjalan, jangan paksa berhenti Termux, izinkan aktivitas latar belakang, nonaktifkan optimasi baterai Termux, dan jaga HP tetap menyala serta tersambung internet. HP bukan pengganti VPS dengan uptime tinggi.

## 2. VPS Ubuntu/Debian

Sewa VPS dari penyedia pilihan Anda, lalu SSH ke VPS dan jalankan:

```bash
sudo apt update
sudo apt install -y git
git clone https://github.com/honysepele/Maysee.git
cd Maysee/server
chmod +x install.sh update.sh
./install.sh
sudo systemctl start maysee
sudo systemctl status maysee
```

Layanan `maysee` diaktifkan otomatis saat boot. Perintah pengelolaan:

```bash
sudo systemctl start maysee
sudo systemctl stop maysee
sudo systemctl restart maysee
sudo journalctl -u maysee -f
```

Jangan buka port 9090 ke publik tanpa HTTPS dan firewall yang sesuai. Untuk produksi, gunakan reverse proxy HTTPS (Caddy/Nginx) atau Cloudflare Tunnel.

## 3. Update dari GitHub

Dari folder `server/` jalankan:

```bash
./update.sh
```

Script mengambil perubahan terbaru dari branch saat ini dan memperbarui dependensi Python. Pada VPS, restart layanan setelah update:

```bash
sudo systemctl restart maysee
```

## 4. Cloudflare Quick Tunnel (opsional)

Pasang `cloudflared` dari dokumentasi resmi Cloudflare, lalu pilih menu 6 pada `./panel.sh`. Tunnel diarahkan ke API lokal port 9090. Quick Tunnel memberikan URL acak dan URL dapat berubah setelah tunnel dimulai ulang.

Jika perlu menjalankan manual:

```bash
cloudflared tunnel --url http://127.0.0.1:9090
```

Pastikan API berjalan terlebih dahulu. Jangan pernah memasukkan token ke URL publik.

## 5. Konfigurasi dan keamanan

Installer membuat `.env` dengan token acak panjang. Lihat/edit secara lokal:

```bash
nano .env
```

- Jangan commit `.env`, token, log, atau data runtime.
- Jangan tanam token permanen di APK publik; token dalam APK dapat diekstrak.
- Gunakan HTTPS untuk koneksi dari luar jaringan lokal.
- CORS bukan autentikasi. API menggunakan header token untuk rute `/api/*`.
- Ganti token jika pernah terlihat di screenshot, chat, atau log yang dibagikan.

## 6. Tes

```bash
curl http://127.0.0.1:9090/health
curl -H "X-Token: TOKEN_ANDA" http://127.0.0.1:9090/api/status
```
