Versi 1.1.8 Overlay (source, belum diuji build).
Buka aplikasi, tekan Overlay, izinkan tampil di atas aplikasi lain, kembali dan tekan Overlay lagi.
Kunci sentuhan untuk meneruskan sentuhan ke aplikasi bawah. Saat tidak dikunci, area overlay menerima sentuhan untuk pengaturan manual. Hide menyembunyikan papan, menu tetap ada. Tutup melalui menu atau notifikasi.
Simulator asli tetap tersedia. Overlay memakai instance PoolView terpisah, bukan deteksi otomatis aplikasi lain.
Build: ekstrak isi folder proyek ke root repository GitHub, jalankan Actions > Build Latihan Biliar Overlay. Atau gunakan Android Studio dengan JDK 17 dan SDK 34.

1.2.1: Cue ketuk/geser ON memindahkan cue ke titik sentuhan; OFF kembali ke bidik/atur. Kunci sentuhan menonaktifkan input overlay.

Meja ON/OFF dan Line ON/OFF independen; cue dan resize tetap tersedia.

V1.2.8: Seret tengah cue untuk pindah, seret cincin luar untuk rotasi 360 derajat. Double tap tetap pindah cue. Lock tetap meneruskan sentuhan ke aplikasi di bawah; gunakan tombol arah floating saat terkunci. Tidak memakai MediaProjection.
