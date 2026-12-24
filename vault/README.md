# Vault v2.4.0 Final 🔐

Penyimpan kata sandi (password manager) gratis untuk semua orang — perempuan
maupun laki-laki. Kata sandi Anda, kunci Anda, tetap di perangkat Anda.

**Live:** https://nansmuse.github.io/Nansmuse/vault/
**Developer:** Jea & Nansmuse 🤍
**Bahasa:** Sunda (default) + Indonesia — ganti di Pengaturan / layar kunci.

## Fitur

- Master password + enkripsi lokal **AES-GCM 256-bit**, kunci diturunkan
  dengan **PBKDF2-SHA256 600.000 iterasi** (salt & IV acak). Tanpa server,
  tanpa akun Vault.
- Dashboard: pencarian, statistik, skor & peringatan keamanan, favorit &
  terakhir digunakan, aktivitas terakhir.
- Akun: ikon layanan lokal, filter kategori, pencarian pintar, urutkan,
  lihat/salin/edit/hapus, kata sandi tersembunyi secara default.
- **TOTP/2FA** lokal (RFC 6238) dengan hitung mundur dan salin kode.
- Generator kata sandi + frasa sandi, indikator kekuatan.
- Buka cepat opsional: PIN / biometrik (WebAuthn PRF, tergantung perangkat).
- Auto-lock (default 5 menit), clipboard dibersihkan otomatis.
- Cadangan terenkripsi: unduh file JSON, impor/pulihkan, impor/ekspor CSV
  (teks biasa — hati-hati), dan sinkron **Google Drive** terenkripsi
  (scope `drive.appdata`, hanya folder khusus aplikasi di Drive Anda).
- PWA: bisa dipasang ke layar utama, bekerja offline setelah dibuka sekali.

## Keamanan & batas jujur

- Master password **tidak disimpan di mana pun**. Lupa = data tidak bisa
  dibuka siapa pun, termasuk developer. Catat di tempat aman di rumah.
- Data utama hanya di perangkat ini. Ganti HP / hapus data browser tanpa
  cadangan = data hilang. Rutin unduh cadangan atau aktifkan Drive.
- PWA tidak bisa autofill ke aplikasi lain — alurnya salin-tempel.
- PIN adalah kenyamanan, bukan pengganti master password; gunakan PIN 8+
  angka atau biometrik.
- Vault belum diaudit pihak independen. Kebijakan privasi:
  https://nansmuse.github.io/Nansmuse/vault/privacy.html

## Pengembangan

Satu file `index.html` (HTML/CSS/JS), `sw.js` (offline cache),
`manifest.json`, `icon.svg`, `privacy.html`. Tanpa build step, tanpa
dependensi. Format data & kunci penyimpanan dipertahankan antar versi
supaya vault dan file cadangan lama tetap bisa dibuka.

Setup Google Drive (OAuth): lihat `GOOGLE-DRIVE-SETUP.md`.
Riwayat versi: lihat `CHANGELOG.md`.
