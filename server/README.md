# Maysee Server

Maysee Server dipisahkan dari aplikasi Android. Satu server dapat dijalankan di Termux HP Android atau VPS Ubuntu/Debian. Aplikasi Android hanya mengatur URL/token dan memantau API; server tidak berjalan di dalam APK.

## Satu perintah untuk menjalankan semua

Setelah clone repo dan install pertama kali:

```bash
cd Maysee/server
chmod +x *.sh
./install.sh
maysee server
```

`install.sh` memasang perintah global `maysee`. Setelah instalasi pertama, cukup ketik `maysee`. Perintah ini otomatis menyiapkan dependensi yang hilang, membuat token acak jika belum ada, lalu menyalakan API, website, dan Cloudflare Tunnel jika paket tersedia. Perintah ini menyalakan API dan website, mencoba menjalankan Cloudflare Quick Tunnel jika `cloudflared` sudah tersedia, menampilkan ringkasan status, lalu membuka log API dan tunnel secara live. Tekan Ctrl+C untuk keluar dari tampilan log; server tetap berjalan di latar belakang. API dan website statis default sama-sama diakses melalui URL tunnel tersebut.

Hentikan semua proses:

```bash
./stop-all.sh
```

Perintah tambahan untuk pemeriksaan: `maysee status` dan `maysee logs`. Tidak perlu menjalankan perintah stop untuk pemakaian normal.\n\nBuka panel ASCII interaktif:

```bash
./panel.sh
```

Pilih menu **10** untuk start semua dan **11** untuk stop semua.

## Instalasi Termux (HP Android)

```bash
pkg update -y
pkg install -y git
git clone https://github.com/honysepele/Maysee.git
cd Maysee/server
chmod +x *.sh
./install.sh
./run-all.sh
```

### Mode HP spesifikasi rendah (RAM 1 GB / storage 8 GB, tanpa root)

Server berjalan tanpa root dan tidak membutuhkan Docker. Dependensi dipangkas menjadi Flask saja; statistik RAM dibaca langsung dari `/proc/meminfo`, tanpa psutil. API berjalan satu thread agar penggunaan memori lebih terkontrol. Installer tidak meng-upgrade pip dan tidak menyimpan cache unduhan.

- Sisakan ruang kosong sekitar 1 GB sebelum instalasi; kebutuhan aktual bergantung versi Android dan paket.
- Tutup aplikasi berat dan jangan jalankan build Android bersamaan.
- Nonaktifkan optimasi baterai untuk Termux, izinkan aktivitas latar belakang, dan jangan force-stop Termux.
- Cloudflare Tunnel opsional dan menambah pemakaian RAM/jaringan. Jika HP terasa berat, jalankan API lokal saja atau pindahkan tunnel ke VPS.
- Android dapat membatasi proses latar belakang. RAM 1 GB sangat terbatas, jadi uptime tidak dijamin; VPS lebih cocok untuk server publik 24/7.

## Instalasi VPS Ubuntu/Debian

```bash
sudo apt update
sudo apt install -y git
git clone https://github.com/honysepele/Maysee.git
cd Maysee/server
chmod +x *.sh
./install.sh
sudo systemctl start maysee
sudo systemctl status maysee
```

Installer membuat layanan systemd dan mengaktifkan auto-start saat boot. Untuk menjalankan Quick Tunnel juga, pasang `cloudflared` sesuai dokumentasi resmi Cloudflare lalu jalankan `./run-all.sh`. Pada VPS produksi, lebih baik gunakan named Cloudflare Tunnel atau reverse proxy HTTPS yang dikelola sendiri.

## Hosting website statis

Website default disajikan pada port API yang sama, sehingga dapat diakses melalui root URL tunnel:

- Folder website: `server/sites/default/`
- Halaman utama: `server/sites/default/index.html`
- Aset: simpan CSS/JS/gambar di folder yang sama atau subfoldernya.

Contoh:

```bash
mkdir -p sites/default
nano sites/default/index.html
```

Website statis default dan API berbagi host/port. Fitur ini belum melakukan upload file dari aplikasi, otomatis mengubah DNS domain, menerbitkan sertifikat domain custom, atau membuat virtual host untuk banyak domain. Data domain di API saat ini hanya berupa konfigurasi tersimpan, bukan aktivasi DNS/SSL otomatis.

## Proxy internet dari HP server (tanpa root)

Maysee menjalankan proxy SOCKS5 TCP berautentikasi pada port 1080 saat
`maysee server` dimulai. Untuk akses satu jaringan, gunakan IP LAN:1080.
Untuk akses dari internet luar jaringan, siapkan Cloudflare Named Tunnel + Access
seperti bagian berikut; jangan membuka port 1080 langsung ke internet.

- Username default: `maysee`
- Password: nilai `MAYSEE_PROXY_PASSWORD` di `server/.env` (ditampilkan pada dashboard lokal; jangan bagikan).
- Hanya TCP CONNECT; UDP, DNS leak protection, dan seluruh trafik perangkat
  tidak otomatis dialihkan.
- Ini **proxy aplikasi, bukan VPN penuh atau router gateway**. Aplikasi yang
  tidak mendukung SOCKS5 tidak akan melewati proxy ini.
- Jangan expose port 1080 ke internet publik. Android/Termux tanpa root tidak
  dapat mengaktifkan kernel forwarding/NAT untuk gateway penuh.
- `./stop-all.sh` menghentikan proxy bersama layanan lain.

## Cloudflare Tunnel

`run-all.sh` mendeteksi perintah `cloudflared`. Jika belum ada, instal dari panduan resmi:
https://developers.cloudflare.com/cloudflare-one/connections/connect-networks/downloads/

Quick Tunnel membuat URL acak `https://....trycloudflare.com`; URL dapat berubah setelah tunnel dimulai ulang. Tunnel diarahkan ke `http://127.0.0.1:9090`, tidak perlu membuka port API ke internet secara langsung.

## Hubungkan aplikasi Android

1. Jalankan `maysee server` atau `./run-all.sh`.
2. Untuk aplikasi di HP yang sama, gunakan `http://127.0.0.1:9090`. Untuk HP lain, masukkan URL HTTPS tunnel satu kali di Setting; dashboard pemantauan hanya-baca tidak membutuhkan token.
3. Untuk aplikasi di HP lain, buka Maysee > Setting dan isi API Base URL dengan IP LAN server atau URL HTTPS tunnel.
4. Token tidak diperlukan untuk pemantauan dashboard yang hanya-baca. Token dari file `.env` dengan header `X-Token` tetap diperlukan untuk operasi pengelolaan yang dilindungi.

## Keamanan

- Installer membuat token acak di `.env`. Jangan commit atau bagikan file ini.
- Endpoint `GET /api/status` dan `/health` bersifat publik dan hanya-baca. Endpoint API lain tetap membutuhkan header token.
- Jangan menanam token permanen di APK publik karena token di APK dapat diekstrak.
- Ganti token jika pernah terekspos di screenshot/chat/log.
- Jangan gunakan server Termux sebagai hosting produksi ber-uptime tinggi.

## Pengelolaan VPS

```bash
sudo systemctl start maysee
sudo systemctl stop maysee
sudo systemctl restart maysee
sudo journalctl -u maysee -f
```

## Tes lokal

```bash
curl http://127.0.0.1:9090/health
curl -H "X-Token: TOKEN_ANDA" http://127.0.0.1:9090/api/status
```


## Akses proxy jarak jauh melalui Cloudflare Access TCP

Mode ini menambah jalur TCP jarak jauh untuk proxy SOCKS5. Ini **bukan VPN penuh**:
hanya aplikasi klien yang mendukung SOCKS5 yang dapat memakai koneksi tersebut.
Cloudflare Access TCP juga memerlukan klien menjalankan `cloudflared` dan
menyelesaikan autentikasi Access. Perangkat klien tetap harus mempunyai jalur
internet awal yang diizinkan operator untuk mencapai Cloudflare.

### Konfigurasi satu kali di Cloudflare

1. Buat **Named Tunnel** pada akun Cloudflare dan salin token tunnel.
2. Di hostname public-hostname tunnel, buat hostname khusus, misalnya
   `proxy.domain-anda.com`, dengan service type **TCP** dan URL
   `tcp://127.0.0.1:1080`.
3. Lindungi hostname itu dengan aplikasi **Cloudflare Access** dan policy yang
   hanya mengizinkan identitas Anda. Jangan publikasikan TCP proxy tanpa Access.
4. Simpan token tunnel di `server/.env` sebagai
   `MAYSEE_CF_TUNNEL_TOKEN=TOKEN_NAMED_TUNNEL` dan hostname yang dibuat di Cloudflare
   sebagai `MAYSEE_PROXY_PUBLIC_HOSTNAME=proxy.domain-anda.com`. `MAYSEE_PROXY_PUBLIC_PORT=443`
   adalah port edge Cloudflare yang umum dipakai untuk Access TCP; port SOCKS5 lokal tetap
   `MAYSEE_PROXY_PORT=1080`. Jangan kirim atau commit token.

**Penting tentang otomatisasi:** Quick Tunnel menghasilkan hostname acak untuk HTTP/API saja.
Token Named Tunnel tidak memuat hostname publik atau konfigurasi DNS yang dapat dibaca lokal.
Karena itu Maysee tidak bisa menebak/mengambil hostname TCP atau port publik dari token tunnel.
Hostname harus dibuat pada akun Cloudflare dan dicatat di `.env`; dashboard Maysee sekarang
memisahkan URL API, hostname SOCKS5, port edge, mode tunnel, dan status proses agar tidak
menampilkan Quick Tunnel sebagai SOCKS5 publik. Port 443 adalah nilai default Cloudflare,
bukan hasil deteksi otomatis dari tunnel.
5. Jalankan ulang `./run-all.sh`. Jika token tersedia, server memakai named
   tunnel; tanpa token, Quick Tunnel lama tetap hanya untuk HTTP/API.

### Hubungkan perangkat klien

Pasang `cloudflared` pada perangkat klien yang mendukungnya, lalu jalankan:

```bash
bash server/vpn/connect-cloudflare-proxy.sh proxy.domain-anda.com
```

Selesaikan login Cloudflare Access jika diminta. Atur aplikasi yang mendukung
SOCKS5 ke host `127.0.0.1`, port `1081`, username `maysee`, dan password
sesuai `MAYSEE_PROXY_PASSWORD` di server `.env`. Dashboard Maysee menampilkan
hostname publik, username, password, dan perintah koneksi setelah dikonfigurasi. Port lokal dapat
diubah dengan argumen kedua. Biarkan proses tunnel klien tetap berjalan.

**Batasan penting:** mode ini meneruskan TCP aplikasi melalui SOCKS5, bukan semua
trafik HP, bukan UDP, dan tidak menyediakan DNS leak protection. Untuk internet
seluruh perangkat dibutuhkan klien VPN berbasis `VpnService` dan gateway yang
dapat melakukan routing/NAT. Android 7 server tanpa root tidak dapat melakukan
routing/NAT kernel dari Termux. Tidak ada mekanisme yang dapat membuat klien
menghubungi server ketika klien benar-benar tidak memiliki koneksi data apa pun;
akses gratis hanya mungkin bila operator menyediakan koneksi zero-rated/whitelist.


## Hosting website ZIP dan domain custom

- Buka tab **Hosting** di aplikasi Maysee, pilih ZIP website (harus memiliki `index.html` di root ZIP atau satu folder tingkat atas), lalu upload.
- Batas upload default 32 MB; hasil ekstrak dibatasi 128 MB dan 5.000 file. Folder situs tersimpan di `server/sites/<nama-situs>/`.
- Situs dapat diuji melalui `https://URL-TUNNEL/sites/<nama-situs>/` atau `http://IP-LAN:9090/sites/<nama-situs>/`.
- Untuk mengikat domain, tambahkan domain di aplikasi dengan target `site:<nama-situs>`. Contoh: `site:website`.
- Domain publik tetap perlu DNS yang diarahkan ke Cloudflare/Tunnel atau IP publik server. Untuk Cloudflare Named Tunnel, buat Public Hostname untuk domain tersebut dengan service **HTTP** ke `http://127.0.0.1:9090`; aktifkan SSL di Cloudflare. Quick Tunnel acak `trycloudflare.com` bukan alamat tetap untuk domain sendiri.
- DNS dan konfigurasi hostname pada penyedia domain/Cloudflare tidak dapat dibuat otomatis hanya dengan menyimpan domain di Maysee. Setelah hostname meneruskan request ke port 9090, Maysee memilih folder situs berdasarkan Host header.

## Pemantauan dan notifikasi

Aplikasi menjadwalkan pemeriksaan latar belakang setiap 15 menit. Notifikasi dikirim ketika server tidak terjangkau, layanan proxy/tunnel/hosting mati, CPU/RAM tinggi, atau disk hampir penuh; notifikasi pemulihan dikirim ketika kondisi kembali normal. Android 13+ meminta izin notifikasi. Android dapat menunda pemeriksaan saat mode hemat baterai aktif.


## Tampilan dashboard dan log

Perintah `maysee` menampilkan dashboard statis satu layar. Tidak ada lagi
pemutaran ulang log startup atau tail log yang terus menambah baris ke bawah.
Gunakan `maysee status` untuk dashboard, dan `maysee logs` untuk cuplikan
beberapa baris log terbaru saja. Dashboard lokal menampilkan token API dan
password SOCKS5 lengkap sesuai permintaan administrator; jangan bagikan
screenshot atau output tersebut.
