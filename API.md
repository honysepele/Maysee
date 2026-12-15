# Kontrak API Maysee

Server implementasi berada di folder \`server/\`. Semua endpoint \`/api/*\` memerlukan header autentikasi (nama header dari \`API_HEADER\`, default \`X-Token\`, nilainya dari \`API_TOKEN\` di file server \`.env\`).

## Status

### GET /api/status

Mengembalikan \`cpu_percent\`, \`ram\`, \`disk\`, \`services\`, \`net\`, \`tunnel_url\`, \`ssh\`, \`web_local\`, dan \`uptime_s\`.

### GET /health

Health check tanpa autentikasi, hanya untuk memastikan proses API hidup. Tidak menampilkan informasi sensitif.

## Domain

### GET /api/domains

\`\`\`json
{"domains":[{"domain":"app.example.com","target":"http://127.0.0.1:8080","status":"pending","ssl":false}]}
\`\`\`

### POST /api/domains

Body: \`{"domain":"app.example.com","target":"http://127.0.0.1:8080"}\`

Domain dan target divalidasi lalu disimpan di \`server/data/domains.json\`. Status \`pending\` berarti konfigurasi tersimpan, bukan berarti DNS atau reverse proxy sudah aktif.

### DELETE /api/domains?domain=app.example.com

Menghapus konfigurasi domain.

## Hosting situs

### GET /api/hosting

Menampilkan folder situs di \`MAYSEE_WEB_ROOT\` (default \`server/sites\`). Setiap folder ditampilkan sebagai site. Endpoint ini belum mengonfigurasi web server/reverse proxy.

## Perintah

### POST /api/command

Body \`{"command":"status"}\` atau \`{"command":"refresh"}\`. Perintah shell bebas tidak didukung demi keamanan; perintah lain membalas HTTP 501.

## Keamanan

- Token tidak boleh ditanam permanen di APK yang dibagikan ke publik.
- Gunakan HTTPS untuk akses di luar LAN.
- CORS bukan mekanisme autentikasi. API ini tidak mengaktifkan CORS wildcard.
- Jangan membuka port API ke internet tanpa HTTPS, firewall, dan token kuat.
