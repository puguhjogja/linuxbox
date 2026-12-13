# LinuxBox - Linux di Android (proot, tanpa root)

Aplikasi Android (Kotlin) yang mengunduh rootfs Alpine Linux, menjalankannya lewat proot,
dan menyediakan shell sederhana serta desktop XFCE lewat VNC.

## Struktur
- `ProotRunner.kt`   : menyusun perintah proot dan environment-nya
- `LinuxInstaller.kt`: unduh + ekstrak rootfs, membuat skrip setup desktop dan VNC
- `MainActivity.kt`  : UI (tombol Pasang / Shell / Desktop, konsol teks)

## Binary proot (otomatis di CI)
Workflow GitHub Actions mengambil `proot` dan `libtalloc` aarch64 dari repositori paket Termux
bila berkas di bawah belum ada di repo (belum teruji; periksa log langkah "Siapkan binary proot").
Bagian berikut hanya perlu jika Anda ingin menyediakannya sendiri.

## Menyediakan binary proot sendiri
Binary proot tidak disertakan. Taruh dua berkas ini (arsitektur aarch64) di
`app/src/main/jniLibs/arm64-v8a/` dengan nama persis:

- `libproot.so`         (binary proot)
- `libproot-loader.so`  (binary proot-loader)

Sumber yang umum: paket `proot` dari repositori Termux (ambil .deb aarch64, ekstrak
`usr/bin/proot` dan `usr/libexec/proot/loader`), atau build sendiri dari
https://github.com/proot-me/proot. Periksa lisensi (GPL) bila ingin mendistribusikan APK.

Mengapa di jniLibs: sejak Android 10, berkas di folder data aplikasi tidak boleh dieksekusi.
Binary di nativeLibraryDir boleh, asalkan `useLegacyPackaging = true` (sudah diatur).

## Build
1. Buka folder ini di Android Studio (JDK 17), tunggu sync, lalu Build > Build APK.
   Atau: `gradle assembleDebug` (perlu Gradle 8.7+ dan Android SDK 34).
2. APK ada di `app/build/outputs/apk/debug/`.

## Pemakaian
1. Tekan **Pasang** (butuh internet) untuk mengunduh Alpine.
2. Tekan **Shell**, lalu ketik perintah. Contoh: `apk add nano`
3. Tekan **Desktop**: memasang XFCE + tigervnc (sekali, ~300 MB), menjalankan VNC di
   127.0.0.1:5901, lalu membuka aplikasi VNC viewer eksternal (mis. bVNC).
   Anda akan diminta membuat password VNC di output konsol.

## Batasan saat ini (jujur)
- Shell memakai pipa biasa, bukan PTY: program interaktif penuh (vim, htop, nano) belum
  berjalan baik. Langkah lanjut: ganti `TextView` dengan `terminal-view` dari Termux.
- Viewer VNC belum tertanam; masih lewat aplikasi eksternal.
- proot lebih lambat dari Linux asli; tidak ada systemd.
- Belum diuji di perangkat. Versi Alpine di `LinuxInstaller.ROOTFS_URL` bisa perlu diperbarui.
