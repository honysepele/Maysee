# Kontrak API server untuk Maysee

Semua request membawa header autentikasi (nama header dari `API_HEADER`, default `X-Token`, nilainya `API_TOKEN`).

Kalau sebuah endpoint di bawah ini membalas **404 atau 501**, app menampilkan "Fitur belum aktif di server". Jadi cukup tambahkan endpoint-nya di server kapan pun siap.

## Sudah dipakai

### GET /api/status

Respons yang sudah ada (cpu_percent, ram, disk, services, net, tunnel_url, ssh, web_local, uptime_s, dll).

Catatan: `uptime_s` seharusnya durasi dalam detik sejak boot. Saat ini nilainya sama dengan timestamp epoch, jadi app menampilkannya sebagai "Tidak tersedia".

## Domain custom (belum ada di server)

### GET /api/domains

```json
{
  "domains": [
    { "domain": "app.example.com", "target": "http://127.0.0.1:8080", "status": "active", "ssl": true }
  ]
}
```

`status`: `active` untuk aktif, nilai lain (mis. `pending`, `error`) ditampilkan apa adanya.

### POST /api/domains

Body:

```json
{ "domain": "app.example.com", "target": "http://127.0.0.1:8080" }
```

Balas 200 atau 201 jika berhasil, 4xx/5xx jika gagal.

### DELETE /api/domains?domain=app.example.com

Balas 200 jika berhasil.

## Hosting situs (belum ada di server)

### GET /api/hosting

```json
{
  "sites": [
    { "name": "blog", "domain": "blog.example.com", "root": "/var/www/blog", "running": true }
  ]
}
```

## Catatan

- Mengarahkan domain milik Anda ke server (DNS CNAME atau record tunnel Cloudflare) dilakukan di sisi DNS dan server, bukan oleh app.
- Endpoint `/api/command` (Start/Stop/Restart di Dashboard) juga masih placeholder.
