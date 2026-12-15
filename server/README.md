# Maysee Server

Server terpisah dari aplikasi Android. Folder ini dapat dijalankan di **Termux (HP Android)** atau **VPS Linux (Ubuntu/Debian)**. Android app tetap berada di folder \`app/\` dan hanya menjadi panel pengelola.

## Fitur saat ini

- REST API di port \`9090\`, header token default \`X-Token\`.
- \`GET /api/status\`: CPU, RAM, disk, uptime, jaringan, dan status API.
- \`GET/POST/DELETE /api/domains\`: menyimpan daftar domain dan target sebagai konfigurasi.
- \`GET /api/hosting\`: mendeteksi folder situs di \`sites/\`.
- Health check \`/health\`.
- Terminal launcher dengan banner ASCII.
- Data runtime dan token tidak disimpan ke Git.

> Domain yang ditambahkan saat ini baru disimpan sebagai konfigurasi. Belum otomatis mengubah DNS, membuat sertifikat SSL, atau memasang reverse proxy. Untuk hosting publik, siapkan domain dan reverse proxy (misalnya Caddy/Nginx) secara terpisah. VPS juga harus disewa dan disiapkan oleh pemilik akun; repo ini tidak membeli atau membuat VPS otomatis.

## Instalasi Termux

Buka Termux, lalu jalankan:

\`\`\`bash
pkg update -y
pkg install -y git
git clone https://github.com/honysepele/Maysee.git
cd Maysee/server
chmod +x install.sh start.sh panel.sh
./install.sh
./panel.sh
\`\`\`

Biarkan Termux berjalan. Untuk penggunaan stabil, nonaktifkan battery optimization Termux dan gunakan wakelock bila perlu. HP harus tetap menyala dan terhubung internet.

## Instalasi VPS Ubuntu/Debian

\`\`\`bash
sudo apt update
sudo apt install -y git
git clone https://github.com/honysepele/Maysee.git
cd Maysee/server
chmod +x install.sh start.sh
./install.sh
./start.sh
\`\`\`

Untuk produksi, jalankan di belakang HTTPS reverse proxy dan atur firewall agar port API tidak terbuka ke publik tanpa TLS. Jangan expose port 9090 langsung ke internet tanpa perlindungan.

## Panel terminal ASCII

Jalankan `./panel.sh` untuk membuka menu terminal bergaya dashboard. Menu menyediakan start, stop, restart, status, log, update dependensi, dan Cloudflare Quick Tunnel (jika `cloudflared` sudah terpasang).

## Konfigurasi

Installer membuat \`.env\` dan token acak otomatis. Lihat nilainya dengan:

\`\`\`bash
grep -E '^(MAYSEE_PORT|API_HEADER|API_TOKEN)=' .env
\`\`\`

Jangan kirim token ke chat, jangan commit \`.env\`, dan jangan masukkan token server permanen ke APK publik. Simpan token di pengaturan perangkat dan gunakan HTTPS saat diakses dari luar jaringan lokal.

## Tes API lokal

\`\`\`bash
curl http://127.0.0.1:9090/health
\`\`\`

Tes endpoint terproteksi:

\`\`\`bash
curl -H "X-Token: TOKEN_ANDA" http://127.0.0.1:9090/api/status
\`\`\`

## Cloudflare Tunnel (opsional)

Install \`cloudflared\` dari sumber resmi Cloudflare pada perangkat/server, lalu jalankan:

\`\`\`bash
cloudflared tunnel --url http://127.0.0.1:9090
\`\`\`

Masukkan URL HTTPS \`trycloudflare.com\` yang diberikan ke konfigurasi koneksi Maysee. URL quick tunnel dapat berubah setiap kali proses dimulai ulang. Simpan URL dan token secara privat.

## Batas keamanan

- API mewajibkan token pada semua rute \`/api/*\`.
- Tidak ada endpoint untuk menjalankan perintah shell bebas dari aplikasi.
- Endpoint \`/api/command\` hanya menerima \`status\` atau \`refresh\`; perintah lain ditolak.
- Domain belum otomatis diprovisikan ke DNS, Caddy, Nginx, atau Cloudflare.
- Gunakan token kuat, HTTPS, firewall, dan backup folder \`data/\`.
