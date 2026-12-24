# Neng Browser 1.0.0 — Browser Multi-Akun (Android)

File: `NengBrowser-1.0.0.apk` — browser ringan kanggo nga-clone akun:
tiap profil misah cookie/loginna, **tanpa proxy**, koneksi langsung.

- Package: `id.nansmuse.browser`, versi 1.0.0 (100), Android 9.0+ (minSdk 28)
- Izin: INTERNET + ACCESS_NETWORK_STATE
- Ditandatangani debug key (`debug.keystore` di folder ini — simpan untuk
  update berikutnya; bukan untuk Play Store)

## Cara kerja misahna (leres-leres misah, sanes tipuan tampilan)
Unggal profil (maksimal 8) jalan di **proses Android sorangan** (`:p1`..`:p8`)
kalayan **folder data WebView sorangan** (`WebView.setDataDirectorySuffix`).
Cookie, localStorage, cache, sareng sesi login tiap profil disimpen misah —
login FB akun A di Profil 1, akun B di Profil 2, duanana tetep login
tanpa kaluar-masuk.

## Fitur
- Daptar profil: tambah (maks 8), gentos nami, hapus tina daptar (tahan lami)
- Unggal profil: address bar + pilarian Google, back/forward/reload/home,
  ganti profil (👥), mode desktop, buka di Chrome
- Halaman awal profil: pintasan Facebook, Instagram, TikTok, YouTube,
  Google, X, Telegram Web, Threads
- Upload file (pilih foto/file), unduhan ka folder Download
- Menu ⋮ → Hapus cookie & data profil ieu (profil sanes teu kapangaruhan)
- Halaman terakhir tiap profil diinget

## Cara install di HP
1. Unduh `NengBrowser-1.0.0.apk` ti Drive: https://drive.google.com/file/d/1_CtUIlatzmIU-9jjL8P8dvE7xe9fqHyX/view?usp=drivesdk
   (folder: https://drive.google.com/drive/folders/1Bu7jtRQpE4VXThNhFw4ks5Mny2Q8zV5i)
2. Ketuk file-na → izinkan "Install aplikasi tidak dikenal" upami dipenta.
3. Install → buka ikon **Neng Browser** → pilih Profil 1 → login akun kahiji.
4. Balik (👥) → Profil 2 → login akun kadua. Kitu saterusna.

## Batasan jujur — baca heula
- **Teu aya proxy, IP-na sami.** Profil misah di HP, tapi internet/IP kanggo
  sadaya profil sami. Situs (FB/IG/TikTok) tiasa ningal seueur akun tina
  hiji HP/IP sareng tiasa menta verifikasi/checkpoint. Ieu sanes alat
  kanggo ngakali aturan situs — nganggo kanggo akun sorangan wae.
- **Login Google tiasa ditolak.** Google sering nolak login di browser
  WebView ("browser ini mungkin tidak aman"). Kanggo Gmail/Google nganggo
  Chrome. FB/IG/TikTok/Telegram Web umumna tiasa, tapi tetep tiasa
  checkpoint — utamana akun anu ayeuna keur bermasalah, ulah dipaksa login
  di dieu heula.
- Teu aya tab seueur, teu aya sinkron bookmark/sandi, teu aya mode incognito
  (profil anyar anu bersih tiasa dijantenkeun gagantina).
- Hapus profil tina daptar teu otomatis mupus cookie-na — mupus bersih
  nganggo menu ⋮ di jero profilna sateuacan dihapus tina daptar.
- Acan diuji langsung di Redmi 10 Abdul — cobi login hiji akun heula,
  pariksa profil kadua leres-leres misah, nembe nganggo kanggo sadayana.
- Ulah nganggo proxy gratis di browser mana wae: nu boga proxy di tengah
  jalan, sandi/cookie tiasa dicuri (sapertos pangalaman Aa sateuacanna).

## Build ulang
`./build.sh` (toolchain JDK 17 + build-tools 34 dipinjam ti `../vault-apk/toolchain`).

## ChatGPT / GPT multi-akun
Profil misah hartosna ChatGPT oge tiasa multi-akun: Profil 1 login akun GPT
kahiji, Profil 2 akun GPT kadua, saterusna — cookie/sesi unggal profil
misah, teu kedah kaluar-masuk. Catetan: login Google di jero WebView tiasa
ditolak ku Google; pami kitu, login ChatGPT nganggo email+sandi atanapi
login heula di Chrome. IP tetep sami kanggo sadaya profil.

## Anu aya di GitHub
Kode sumber (Java/XML/script) aya di folder `neng-browser/` ieu. File APK
(binary) sareng `debug.keystore` henteu di-push ka GitHub — APK diunduh ti
Drive di luhur, keystore disimpen lokal kanggo update. Ikon PNG oge henteu
dilebetkeun kana snapshot ieu.
