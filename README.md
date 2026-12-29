# Lucy Assistant (Android Floating Overlay + Web App)

Pakej ini mengandungi semua fail projek Android + GitHub Actions untuk membina **Lucy Assistant (.APK)** secara automatik terus dari telefon (tanpa perlu PC).

## Kandungan Fail
- `app/src/main/AndroidManifest.xml` — Kebenaran `SYSTEM_ALERT_WINDOW`, `INTERNET`, `FOREGROUND_SERVICE`.
- `app/src/main/java/com/arth/lucy/MainActivity.kt` — Skrin utama (WebView) + butang minta izin *Display over other apps*.
- `app/src/main/java/com/arth/lucy/FloatingLucyService.kt` — Servis overlay bulat putih-merah yang boleh diseret (drag) di atas semua app.
- `app/src/main/assets/` — Tempat untuk letak `lucy_assistant.html` dan `lucy.jpg`.
- `.github/workflows/build-apk.yml` — Workflow automatik untuk GitHub compile jadi `.apk`.

## Cara Build APK di GitHub (Dari Telefon)
1. Buat repositori baru di GitHub (contoh: `lucy-assistant`).
2. Upload kesemua fail di dalam folder ini ke repositori tersebut.
3. Masukkan fail `lucy_assistant.html` dan `lucy.jpg` ke dalam folder `app/src/main/assets/`.
4. Masukkan gambar avatar Lucy ke dalam folder `app/src/main/res/drawable/lucy_avatar.jpg`.
5. Pergi ke tab **Actions** → pilih **Build Lucy APK** → tekan **Run workflow**.
6. Setelah siap, muat turun fail **Lucy-Assistant-APK** dan install di telefon anda.
