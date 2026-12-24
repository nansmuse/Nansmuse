# Changelog Vault

## v2.4.0 Final — 24 Desember 2026

Rilis final: polish QA, performa, aksesibilitas, dokumentasi.
Format data & enkripsi tidak berubah — vault/cadangan lama tetap terbuka.

- Label versi final di aplikasi dan dokumentasi (README + changelog ini).
- Aksesibilitas: toast kini `aria-live` (dibacakan pembaca layar),
  navigasi bawah menandai halaman aktif dengan `aria-current`, modal
  panduan bisa ditutup dengan tombol Escape dan fokus berpindah ke
  tombol tutup saat dibuka, kontras teks sekunder diperkuat,
  bahasa awal halaman disamakan dengan default Sunda.
- Performa Android: blur kaca diringankan di layar kecil, latar tidak
  lagi `fixed` di HP, ikon logo `decoding="async"`.
- Service worker: aset statis kini stale-while-revalidate (buka lebih
  cepat, tetap diperbarui di latar belakang); navigasi offline
  mengembalikan halaman yang benar (privasi tidak lagi jatuh ke Vault).

## v2.3.0 — 24 Desember 2026

- TOTP/2FA lokal, favorit & terakhir digunakan, peringatan keamanan +
  filter, impor/ekspor CSV, generator frasa sandi, tombol pasang PWA,
  pulihkan cadangan dari layar kunci.
- Perbaikan audit keamanan: data rusak tidak tertimpa, validasi blob
  ketat, token Google hanya di memori, URL akun disaring http/https,
  CSP, pembersihan DOM saat mengunci, jeda PIN salah berulang.

## v2.2.x — 24 Desember 2026

- Cadangan Google Drive terenkripsi (`drive.appdata`) + login cara
  kedua (redirect) untuk Android; OAuth dipublish untuk umum.
- Halaman kebijakan privasi Sunda/Indonesia.

## v2.1 — 24 Desember 2026

- Dashboard lebih rapih, ikon layanan lokal, placeholder Drive jujur.

## v2.0 — 24 Desember 2026

- Visual Lavender Premium, dashboard informatif, manajemen akun &
  generator ditingkatkan, buka cepat PIN/biometrik opsional.

## v1.x — 24 Desember 2026

- Vault lokal terenkripsi pertama, UI bening, ikon modern, panduan &
  FAQ, bahasa universal Sunda + Indonesia, developer Jea & Nansmuse.
