# Neng Browser 1.2.0 — Browser Multi-Akun (Android) 💜

File: `NengBrowser-1.2.0.apk` — browser ringan kanggo nga-clone akun:
tiap profil misah cookie/loginna, **tanpa proxy**, koneksi langsung.
UI modern bening lavender glass: bodas transparan, ikon geulis, cozy, smooth.

- Package: `id.nansmuse.browser`, versi 1.2.0 (120), Android 9.0+ (minSdk 28)
- Izin: INTERNET + ACCESS_NETWORK_STATE (teu menta kamera)
- Unduh APK: https://drive.google.com/file/d/1SImK1mHGwpZneFEjQcXry8QH8k1PIkON/view?usp=drivesdk (folder: https://drive.google.com/drive/folders/1Bu7jtRQpE4VXThNhFw4ks5Mny2Q8zV5i)
- Install nimpah versi lama — data profil teu leungit (package + sertifikat sami), ulah uninstall heula.
- Ditandatangani debug key (`debug.keystore` lokal — simpan untuk update; bukan Play Store)

## Cara kerja misahna
Unggal profil (maksimal 8) jalan di **proses Android sorangan** (`:p1`..`:p8`)
kalayan **folder data WebView sorangan** (`WebView.setDataDirectorySuffix`).
Cookie, localStorage, cache, sesi login misah — login akun A di Profil 1,
akun B di Profil 2, duanana tetep login tanpa kaluar-masuk. GPT multi-akun oge kitu.

## Fitur anyar 1.2.0
- **🕶 Mode Incognito**: proses sorangan (`:incognito`), riwayat/bookmark/tab
  teu disimpen, cookie & cache dihapus pas kaluar. Tombol di layar profil.
- **🛡 Adblock dasar**: blokir domain iklan/pelacak umum (doubleclick,
  taboola, criteo, jrrd), bisa ON/OFF per profil, aya cacah anu diblokir.
  Dasar wae — sanes uBlock, sababaraha iklan (misal di jero FB/YouTube) tetep aya.
- **🔍 Pilari dina halaman**: find bar glass, cacah hasil, ↑ ↓.
- **📖 Mode maca (reader)**: téks artikel bersih lavender, ketuk deui kanggo pareum.
- **🔠 Ukuran téks**: 80–150%, disimpen per profil.
- **↗ Bagikeun halaman**: share judul + link ka aplikasi sanes.
- **📷 Scan QR**: muka aplikasi pemindai QR anu tos aya (ZXing/Binary Eye),
  hasilna langsung dibuka. Upami teu aya pemindai, aplikasi ngawartosan —
  Neng Browser teu menta izin kamera sorangan.
- **UI white transparent glass**: gradasi lavender-biru-pink lemes, kartu bodas
  transparan, ikon emoji geulis di menu/pintasan, animasi fade/slide + efek
  pencét lemes (smooth), cozy.

## Fitur sateuacanna
- Tab maks 10/profil, bookmark ☆/★, riwayat 100, unduhan + status
- Mode poek, ikon & warna profil, mode desktop, buka di Chrome
- Address bar + pilarian, pintasan FB/IG/TikTok/YouTube/Google/X/Telegram/
  Threads/ChatGPT/Gemini, upload file, unduhan ka Download
- Hapus cookie & data per profil

## Batasan jujur
- **Teu aya proxy, IP sami** kanggo sadaya profil incognito oge. Situs tiasa
  menta verifikasi/checkpoint. Kanggo akun sorangan wae.
- Login Google tiasa ditolak ku Google di WebView — kanggo Google nganggo Chrome.
- Incognito ngan teu nyimpen di HP ieu; situs/internet tetep ningal IP Aa.
- Acan diuji langsung di Redmi 10 Abdul — cobi hiji akun heula.
- Ulah nganggo proxy gratis: sandi/cookie tiasa dicuri ku nu bogana.

## Build ulang
`./build.sh` (toolchain JDK 17 + build-tools 34 dipinjam ti `../vault-apk/toolchain`).
