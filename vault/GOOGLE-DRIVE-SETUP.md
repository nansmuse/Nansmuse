# Vault — Cadangan Google Drive: panduan Client ID OAuth

Vault v2.2 sudah berisi kode sinkron cadangan Google Drive lengkap
(login Google resmi via Google Identity Services, scope
`https://www.googleapis.com/auth/drive.appdata`, file `vault-backup.json`
di folder khusus aplikasi/appDataFolder). Yang diunggah hanya blob
terenkripsi yang sama seperti file cadangan unduhan — master password dan
isi vault yang terbuka tidak pernah dikirim ke Google. Token akses hanya
di memori perangkat dan hilang saat vault dikunci.

Satu-satunya yang belum ada adalah **OAuth Client ID** milik pemilik
aplikasi. Itu hanya bisa dibuat dari akun Google pemiliknya di Google
Cloud Console; developer tidak bisa menggantikannya.

## Langkah membuat Client ID (±5 menit, sekali saja)

1. Buka https://console.cloud.google.com dengan akun Google Anda,
   buat project misalnya bernama **Vault**.
2. **APIs & Services → Library** → cari **Google Drive API** → **Enable**.
3. **APIs & Services → OAuth consent screen** → **External** →
   nama aplikasi **Vault**, email dukungan email Anda → simpan.
   Selama status **Testing**, tambahkan email Anda sendiri di
   **Test users** (hanya test user yang bisa login).
   Untuk dipakai publik, consent screen perlu di-**Publish**.
4. **APIs & Services → Credentials → Create credentials →
   OAuth client ID → Web application**.
5. Di **Authorized JavaScript origins** tambahkan persis:

   ```
   https://nansmuse.github.io
   ```

   (hanya origin, tanpa `/Nansmuse/vault/`).
   Di **Authorized redirect URIs** tambahkan juga (untuk tombol
   **Login cara kedua** jika popup login mentok kosong di Android):

   ```
   https://nansmuse.github.io/Nansmuse/vault/
   ```
6. Salin **Client ID** yang berakhiran `.apps.googleusercontent.com`.
7. Buka Vault → menu **Cadangan** → tempel Client ID di kolom
   **Client ID OAuth Google** → **Simpan Client ID** →
   **Sambungkan Google** → login seperti biasa.
8. Tekan **Unggah ke Drive** untuk cadangan pertama. Di perangkat lain:
   buka Vault, isi Client ID yang sama, **Sambungkan Google**, lalu
   **Pulihkan dari Drive**, dan buka dengan master password cadangan itu.

## Catatan keamanan

- Client ID bersifat publik dan aman ditempel di aplikasi.
  Yang tidak boleh dibagikan: **Client Secret** dan **master password**.
- Scope `drive.appdata` hanya memberi akses ke folder khusus aplikasi
  ini, bukan ke seluruh isi Drive Anda. File tidak tampil di daftar
  Drive biasa dan hanya Vault ini yang bisa membukanya.
- Jika Client ID diganti dengan project lain, folder aplikasi lama
  tidak terbaca dari Client ID baru — unduh/pulihkan dulu sebelum ganti.
- Cadangan di Drive tetap terenkripsi AES-GCM 256-bit (PBKDF2-SHA256
  600.000 putaran). Lupa master password = cadangan tidak bisa dibuka
  oleh siapa pun, termasuk Google dan developer.

## Untuk rilis publik (opsional)

Setelah Client ID jadi, developer dapat menanamkannya sebagai nilai
default `GDRIVE_CLIENT_ID_DEFAULT` di `vault/index.html` supaya semua
pengguna langsung bisa menekan **Sambungkan Google** tanpa menempel
Client ID sendiri. Sebelum itu, publish OAuth consent screen agar
pengguna di luar Test users bisa login.

Developer: **Jea & Nansmuse** 🤍
