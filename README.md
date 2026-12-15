# Maysee

Maysee adalah proyek kontrol server dengan dua bagian terpisah:

- **Android app** — kode aplikasi Kotlin + Jetpack Compose berada di \`app/\`.
- **Server** — API dan runtime untuk Termux HP atau VPS Linux berada di \`server/\`.

## Mulai server

Panduan lengkap: [server/README.md](server/README.md)

\`\`\`bash
git clone https://github.com/honysepele/Maysee.git
cd Maysee/server
chmod +x install.sh start.sh
./install.sh
./start.sh
\`\`\`

Server mendengarkan port 9090 secara default. Installer membuat token API acak di \`server/.env\`. Jangan commit atau membagikan file tersebut.

## Android app

Buka proyek ini dengan Android Studio, atau gunakan workflow GitHub Actions **Build APK**. APK memakai alamat default `http://127.0.0.1:9090` untuk server Termux yang berjalan di HP yang sama. Dashboard membaca status server tanpa token (hanya-baca); token tetap diperlukan untuk operasi pengelolaan. Untuk server di perangkat lain, atur URL dan token di tab Setting. Kontrak API: [API.md](API.md).

## Catatan

Maysee Server adalah software server yang Anda jalankan sendiri. Repo ini tidak menyediakan VPS berbayar, domain, atau sertifikat SSL otomatis. Untuk akses internet publik gunakan HTTPS reverse proxy atau Cloudflare Tunnel dan jaga token tetap rahasia.
