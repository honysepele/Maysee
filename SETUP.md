# Setup Maysee

App Android (Kotlin + Jetpack Compose) untuk kontrol server, tampilan glass ala iOS.

## Secret koneksi

API base, token, dan nama header **tidak** ditulis di kode. Nilainya dibaca saat build dari:

| Nama | Isi | Contoh |
|---|---|---|
| `API_BASE` | URL dasar server | `https://192.168.x.x` |
| `API_TOKEN` | nilai token | (isi sendiri) |
| `API_HEADER` | nama header (opsional, default `X-Token`) | `X-Token` |

### Di GitHub

Repo > Settings > Secrets and variables > Actions > New repository secret. Buat `API_BASE`, `API_TOKEN`, dan (opsional) `API_HEADER`. Workflow `Build APK` akan memakainya otomatis.

### Lokal

Buat `local.properties` di root (sudah di-.gitignore):

```
API_BASE=https://192.168.x.x
API_TOKEN=isi_token
API_HEADER=X-Token
```

## Build

```
gradle assembleDebug
```

APK ada di `app/build/outputs/apk/debug/`.

## Catatan

- Nilai secret masuk ke `BuildConfig`, jadi tetap bisa diekstrak dari APK. Jangan bagikan APK ke pihak yang tidak dipercaya.
- Endpoint `api/status` dan `api/command` adalah placeholder, sesuaikan di `ApiClient.kt`.
