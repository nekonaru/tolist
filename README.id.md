<div align="center">
  <img src="assets/tolist-mark.png" alt="Logo tolist" width="120" />
  <h1>tolist: Daftar Tugas dan Perencana Harian Offline</h1>
  <p><b>Rencanakan tugas, kebiasaan, sesi fokus dan pengingat dalam satu daftar yang tenang,<br/>
  dengan kalender bulanan, widget layar utama dan input cepat bahasa alami.</b></p>

  <a href="https://github.com/nekonaru/tolist/releases"><img src="https://img.shields.io/github/v/release/nekonaru/tolist?style=flat-square&color=blue" alt="Release" /></a>
  <a href="https://github.com/nekonaru/tolist/actions/workflows/ci.yml"><img src="https://github.com/nekonaru/tolist/actions/workflows/ci.yml/badge.svg" alt="CI" /></a>
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=flat-square&logo=android&logoColor=white" alt="Platform" />
  <img src="https://img.shields.io/badge/License-MIT-green?style=flat-square" alt="License" />
  <img src="https://img.shields.io/badge/Status-Active-brightgreen?style=flat-square" alt="Status" />
</div>

<br />

[English](README.md) | **Bahasa Indonesia**

> [!NOTE]
> tolist bekerja sepenuhnya offline. Aplikasi ini tidak meminta izin internet, tidak punya akun, iklan, atau tingkat berbayar, dan semua tugas, kebiasaan, catatan serta pengingat tetap di perangkatmu.

---

## Daftar Isi

- [Tentang](#tentang)
- [Tangkapan Layar](#tangkapan-layar)
- [Fitur](#fitur)
- [Kebutuhan](#kebutuhan)
- [Instalasi](#instalasi)
- [Pemakaian](#pemakaian)
- [Bahasa Tampilan](#bahasa-tampilan)
- [Struktur Proyek](#struktur-proyek)
- [Pengembangan](#pengembangan)
- [Pengujian](#pengujian)
- [Keamanan](#keamanan)
- [Integrasi Berkelanjutan](#integrasi-berkelanjutan)
- [FAQ](#faq)
- [Penulis](#penulis)
- [Lisensi](#lisensi)

---

## Tentang

**tolist** adalah daftar tugas Android native untuk kamu yang ingin satu tempat untuk tugas, kebiasaan, waktu fokus dan catatan tanpa akun atau langganan. Tambahkan tugas lewat editor lengkap (subtugas, kategori, prioritas, tenggat, pengulangan, pengingat, lampiran foto atau audio), atau ketik secara alami di Buat pintar dan biarkan aplikasi membaca tanggal, jam, kategori dan prioritasnya. Kalender bulanan menampilkan setiap kemunculan tugas berulang, widget layar utama menjaga harimu tetap terlihat, dan pengingat tetap datang setelah ponsel restart. Semua data disimpan lokal dan semua fitur terbuka sejak pertama dibuka.

> _"Harimu, direncanakan dalam satu daftar yang tenang, sepenuhnya offline."_

---

## Tangkapan Layar

| Hari ini | Kalender |
|-------|----------|
| ![Daftar hari ini](assets/screenshots/today.png) | ![Kalender bulan](assets/screenshots/calendar.png) |

| Kebiasaan | Fokus |
|--------|-------|
| ![Pelacak kebiasaan](assets/screenshots/habits.png) | ![Timer fokus](assets/screenshots/focus.png) |

| Lainnya | |
|------|---|
| ![Daftar tujuan Lainnya](assets/screenshots/more.png) | |

---

## Fitur

### Tugas

| Fitur | Deskripsi |
|---------|-------------|
| **Lembar tambah cepat** | Ketik secara alami dari layar Hari ini, lihat chip hasil baca, tambahkan dengan satu ketukan atau lanjut ke editor lengkap |
| **Editor tugas lengkap** | Judul, catatan, kategori, prioritas, bintang, tanggal, jam, tenggat, pengulangan, beberapa pengingat, dan beberapa lampiran foto, audio atau video |
| **Potong foto dan galeri** | Potong foto dengan preset bebas, 1:1, 4:3 atau 16:9, dan jelajahi semua lampiran foto, audio atau video di Galeri |
| **Subtugas** | Tambah, centang dan hapus subtugas di dalam tugas |
| **Pengulangan khusus** | Harian, mingguan, bulanan, tahunan, atau kombinasi hari apa pun, dengan interval seperti setiap 2 minggu |
| **Riwayat penyelesaian** | Setiap kemunculan tugas berulang yang selesai tersimpan, dengan tanggalnya di editor dan rangkaian di Review hari ini |
| **Tenggat** | Tenggat yang terlewat ditandai merah |
| **Multi-pilih** | Tekan lama untuk memilih banyak tugas, lalu selesaikan atau hapus sekaligus |
| **Pencarian** | Pencarian langsung pada judul, catatan dan judul subtugas |
| **Aksi geser** | Geser kanan untuk menyelesaikan tugas, kiri untuk menghapus dengan konfirmasi |
| **Mode ubah urutan** | Aktifkan Ubah urutan di Hari Ini untuk daftar datar yang bisa ditarik. Urutannya tersimpan dan berlaku di dalam setiap slot waktu |
| **Urungkan hapus** | Menghapus tugas atau pilihan memunculkan Urungkan di snackbar, yang mengembalikannya beserta subtugas dan lampirannya |
| **Lembar aksi** | Tekan lama untuk bintang, duplikat, bagikan, pindah ke besok, naik atau turun satu posisi, pilih, buka atau hapus |
| **Bagikan dan duplikat** | Kirim tugas sebagai teks, atau salin beserta subtugas dan lampirannya |
| **Tempat sampah** | Tugas yang dihapus menunggu 30 hari di Lainnya, tempat kamu bisa memulihkan atau menghapusnya permanen |
| **Bagikan ke tolist** | Bagikan teks atau tautan dari aplikasi lain dan itu terbuka di tambah cepat, siap disimpan sebagai tugas |

### Tampilan

| Fitur | Deskripsi |
|---------|-------------|
| **Hari ini** | Header yang mengecil saat digulir, jumlah tugas terbuka dan selesai, bagian per waktu, dan rak Selesai yang bisa dilipat |
| **Segmen** | Hari ini, Mendatang, Selesai, Berbintang, dan satu tab per kategori |
| **Kalender bulanan** | Titik per hari untuk setiap tugas dan kemunculan, ketuk hari untuk melihat daftarnya, dengan strip minggu untuk minggu yang dipilih |
| **Review hari ini** | Hitungan selesai, dikerjakan dan terlewat, selesai minggu ini dan rangkaian tugas berulang, dengan satu ketukan untuk memindahkan yang belum selesai ke besok |
| **Pencarian global** | Satu kolom dari Lainnya yang mencari tugas (termasuk judul subtugas), catatan dan templat, dengan hasil dikelompokkan per jenis |
| **Statistik mingguan** | Tujuh hari tugas selesai, menit fokus, konsistensi kebiasaan dan rangkaian saat ini, dengan grafik batang per hari dan perubahan dibanding minggu sebelumnya |

### Buat Pintar

| Fitur | Deskripsi |
|---------|-------------|
| **Input bahasa alami** | Ketik "Ke dokter besok jam 9 pagi @Kesehatan #penting" dan lihat pratinjaunya |
| **Bahasa Indonesia dan Inggris** | Mengerti kata seperti "besok", "jam 7 malam", "lusa", "setiap senin rabu jumat" |
| **Tidak ada yang tersembunyi** | Pratinjau menampilkan setiap kolom hasil baca, lalu editor biasa terbuka untuk pemeriksaan akhir |
| **Scan pintar** | Foto atau pilih gambar, baca teksnya di perangkat dengan ML Kit, edit, lalu kirim ke Buat pintar |
| **Pengaturan parser** | Pilih bagian mana yang dibaca Buat pintar: tanggal, jam, kategori, prioritas atau kata berulang |

### Kebiasaan

| Fitur | Deskripsi |
|---------|-------------|
| **Kisi harian** | Centang setiap hari di minggu berjalan |
| **Rangkaian hari** | Hitungan hari berturut-turut dengan toleransi untuk kemarin |
| **Target mingguan** | Bilah progres terhadap target hari per minggu |
| **Warna per kebiasaan** | Pilih warna untuk setiap kebiasaan |
| **Heatmap** | 20 minggu terakhir diwarnai sesuai jumlah kebiasaan yang selesai tiap hari |
| **Detail kebiasaan** | Ketuk kebiasaan untuk melihat heatmap setahun, total selesai, rangkaian saat ini dan terbaik |
| **Pencapaian rangkaian** | Lencana animasi singkat saat rangkaian mencapai 7, 30 atau 100 hari |

### Fokus

| Fitur | Deskripsi |
|---------|-------------|
| **Timer fokus** | Preset 5 sampai 90 menit, tugas atau label bebas, jeda dan lanjut |
| **Nada ambiens** | Nada lembut berulang opsional selama sesi |
| **Riwayat nyata** | Setiap sesi yang selesai tersimpan dengan label, rencana dan waktu berjalan, termasuk saat aplikasi ditutup |
| **Daftar riwayat** | Tinjau dan hapus sesi yang lalu |
| **Layar tetap menyala** | Layar tidak tidur selama sesi berjalan |
| **Sesi imersif** | Bilah sistem disembunyikan dan gradien bernapas yang lembut muncul di belakang timer selama sesi berjalan, keduanya kembali saat dijeda, selesai atau keluar |

### Catatan, Templat dan Hari Sempurna

| Fitur | Deskripsi |
|---------|-------------|
| **Catatan** | Catatan berwarna dengan sematan, terpisah dari tugas, dengan pratinjau daftar centang yang bisa diketuk untuk baris `- [ ] item` |
| **Templat** | Simpan bentuk tugas sekali, buat tugas nyata darinya dalam satu ketukan |
| **Hari sempurna** | Checklist rutinitas pagi dan malam per hari, bisa diubah, bagikan sebagai teks |

### Widget dan Pintasan

| Fitur | Deskripsi |
|---------|-------------|
| **Widget Hari ini** | Tugas hari ini, judul tanggal, dan tombol yang membuka editor tugas |
| **Widget input cepat** | Satu ketukan membuka tugas baru |
| **Widget jumlah tugas** | Tugas terbuka hari ini plus jumlah yang terlewat |
| **Widget minggu** | Seminggu sekilas, dengan jumlah tugas per hari |
| **Widget bulan** | Kisi sebulan penuh dengan titik di setiap hari yang punya tugas |
| **Widget inspirasi harian** | Kalimat pendek yang berganti setiap hari, dengan tanggal hari ini |
| **Widget berikutnya** | Lima tugas mendatang dengan tanggal dan jamnya |
| **Tampilan widget** | Pilih warna aksen dan latar terang atau gelap untuk setiap widget saat menambahkannya, dan ubah lagi dari opsi edit widget |
| **Pintasan launcher** | Tugas baru dan buka Hari ini, dari tekan lama ikon, serta semat sekali ketuk ke layar utama |

### Pengingat

| Fitur | Deskripsi |
|---------|-------------|
| **Alarm eksak saat diizinkan** | Memakai alarm eksak saat sistem mengizinkan, dengan cadangan yang tetap aman |
| **Tunda dan selesaikan** | Tangani pengingat langsung dari notifikasinya, dengan durasi tunda dari pengaturan sebagai aksi cepat |
| **Beberapa pengingat** | Satu tugas bisa punya beberapa pengingat (tepat waktu, 10 atau 30 menit, 1 jam atau 1 hari sebelumnya), masing-masing dengan alarmnya sendiri yang dibatalkan bersama tugasnya |
| **Preset tunda** | Tunda 10 menit, 1 jam atau besok pukul 09.00, di samping durasi bawaan dari pengaturan |
| **Bertahan setelah restart** | Alarm dijadwalkan ulang setelah boot, perubahan waktu atau update aplikasi, dan pengingat yang terlewat saat perangkat mati tetap dikirim |
| **Suara pilihanmu** | Pilih nada alarm dan notifikasi, termasuk senyap, rekam suara alarm sendiri, dan atur durasi tunda |
| **Sinkron kalender (opsional)** | Tugas juga bisa ditulis ke kalender perangkat yang kamu pilih, yang tanpa jam sebagai acara sepanjang hari, dengan alarm kalender opsional, mati secara bawaan |

### Privasi, Tampilan dan Bahasa

| Fitur | Deskripsi |
|---------|-------------|
| **Sepenuhnya offline** | Tanpa izin internet sama sekali |
| **Tanpa akun** | Tanpa login, iklan atau pembayaran. Semua fitur dan tema gratis |
| **Kunci PIN** | Kunci opsional 4 sampai 6 digit, di-hash dengan PBKDF2, dengan jeda setelah salah, jalur reset yang dikonfirmasi, pratinjau tersembunyi saat terkunci, dan buka dengan sidik jari atau wajah bila perangkat mendukung |
| **Cadangan dan pulihkan** | Ekspor tugas, kebiasaan, catatan, dan lampiran sebagai satu file ZIP (JSON plus lampiran) atau file .tlst terenkripsi dengan frasa sandi, impor keduanya dengan validasi penuh. Pengaturan dan PIN tidak ikut tercadang |
| **8 tema, Material You atau kustom** | Ocean, Forest, Sunset, Sakura, Grape, Teal, Coffee dan Mono, masing-masing terang dan gelap, atau ikuti sistem, plus warna wallpaper Material You di Android 12+, warna aksen kustom, tema kustom yang kamu rancang sendiri, dan mode hitam pekat AMOLED |
| **Redesain ekspresif** | Bilah bawah pil melayang, kartu, chip, dan sheet lebih bulat, header Hari ini gradien lebih kaya dengan pil ringkasan dan ring kemajuan lebih tebal, pil prioritas dan subtugas berwarna pada baris tugas, header layar tebal, dan gerak pegas lebih kaku yang tetap menghormati gerak berkurang |
| **Perbaikan lanjutan redesen** | Metadata tugas melingkari ke dua baris, pil ringkasan hero memakai warna primary dan onPrimary yang sudah diuji, sel tab di bilah bawah minimal 48dp, dan label prioritas mempertahankan kontras aslinya |
| **UI Inggris dan Indonesia** | Ganti bahasa di dalam aplikasi, bahasa Inggris adalah bahasa sumber |
| **Onboarding** | Tiga halaman pengenalan saat pertama dibuka, tampil sekali |
| **Kontras teruji** | Setiap skin diukur terhadap WCAG AA di unit test |
| **Label aksesibilitas** | Aksi berikon diberi label untuk TalkBack |
| **Pencarian pengaturan** | Ketik kata untuk menyaring bagian pengaturan, baris dan FAQ |
| **Teks besar** | Tata letak tetap terbaca pada skala font 200% |
| **Gerak dikurangi** | Animasi dekoratif berhenti saat sistem mematikan animasi |
| **Kembali prediktif** | Layar mengikuti gestur kembali dan tertutup saat dilepas, atau kembali dengan pegas saat dibatalkan tanpa kehilangan isian |

---

## Kebutuhan

| Dependensi | Versi Minimum | Catatan |
|------------|-----------------|-------|
| **Perangkat atau emulator Android** | Android 8.0 (API 26) | Wajib untuk menjalankan aplikasi |
| **JDK** | 17 | Hanya untuk build dari source |
| **Android SDK** | API 36 (compile), build-tools 36.0.0 | Hanya untuk build dari source |

> [!TIP]
> Kalau hanya ingin memakai aplikasinya, kamu tidak perlu JDK atau Android SDK. Download APK dari halaman [Releases](https://github.com/nekonaru/tolist/releases) saja.

### Belum pernah pakai terminal? Mulai di sini

<details>
<summary><b>Cara membuka terminal di Windows</b></summary>

1. Tekan tombol **Windows**, ketik `PowerShell`, lalu tekan **Enter**
2. Jendela biru terbuka. Di situ kamu mengetik perintah
3. Setiap perintah `gradlew` atau `git` di panduan ini diketik di jendela itu, lalu **Enter**

</details>

---

## Instalasi

### Opsi A: Download APK (paling mudah)

1. Buka halaman [Releases](https://github.com/nekonaru/tolist/releases)
2. Download `tolist-vX.Y.Z.apk`
3. Buka di ponsel dan izinkan instalasi dari sumber tidak dikenal jika diminta
4. Buka tolist dan izinkan notifikasi saat diminta, supaya pengingat bisa masuk

> [!IMPORTANT]
> Beri izin notifikasi dan, jika sistem menawarkan, izin alarm eksak. Tanpa itu pengingat bisa tertunda oleh sistem.

### Opsi B: Build dari source (untuk pengembangan / membaca atau mengubah kode)

#### 1. Ambil kode proyek

<details>
<summary><b>Saya sudah punya Git</b></summary>

```bash
git clone https://github.com/nekonaru/tolist.git
cd tolist
```

</details>

<details>
<summary><b>Saya belum punya Git</b></summary>

1. Buka halaman repository di GitHub
2. Klik tombol hijau **`Code`**, pilih **`Download ZIP`**
3. Ekstrak ZIP ke folder pilihanmu
4. Di terminal, masuk ke folder hasil ekstrak, misalnya:

```bash
cd Downloads/tolist-main
```

</details>

#### 2. Pasang dependensi dan verifikasi

```bash
./gradlew testDebugUnitTest lintDebug
```

> [!IMPORTANT]
> Test harus lulus dan `lintDebug` harus bersih sebelum build.

#### 3. Build APK

```bash
./gradlew assembleDebug
```

Hasilnya ada di `app/build/outputs/apk/debug/app-debug.apk`.

---

## Pemakaian

### Pertama dibuka

1. Izinkan notifikasi saat diminta, supaya pengingat bisa muncul
2. Layar Hari ini terbuka dengan enam kategori awal yang sudah dibuat
3. Ketuk **Tambah tugas** untuk menulis tugas pertama, atau **Buat pintar** untuk mengetiknya secara alami

> [!NOTE]
> Semua tersimpan saat kamu menekan Simpan. Tidak ada langkah sinkronisasi dan tidak ada akun.

### Pemakaian sehari-hari

- Ketuk lingkaran di tugas untuk menyelesaikannya. Tugas berulang pindah ke kemunculan berikutnya
- Tekan lama tugas untuk multi-pilih, lalu selesaikan atau hapus banyak sekaligus
- Aktifkan Ubah urutan di Hari Ini untuk menyeret tugas ke urutan baru, atau pakai Naikkan dan Turunkan di lembar aksi
- Setelah menghapus, ketuk Urungkan di snackbar untuk mengembalikan tugas beserta subtugas dan lampirannya
- Ketuk tugas untuk mengubahnya, menambah subtugas, atau memulai sesi fokus untuknya
- Ganti segmen untuk melihat Mendatang, Selesai, Berbintang atau satu kategori
- Buka **Kalender** untuk melihat sebulan sekaligus, atau geser strip minggu untuk berpindah satu minggu
- Buka **Lainnya** untuk pencarian, catatan, templat, Hari sempurna, kategori, tema dan pengaturan
- Tambahkan widget **Hari ini** dari pemilih widget launcher

---

## Bahasa Tampilan

UI aplikasi tersedia dalam **Bahasa Inggris** dan **Bahasa Indonesia**.

1. Buka **Lainnya**, lalu **Pengaturan**
2. Di bagian **Bahasa**, pilih **Sistem**, **English** atau **Bahasa Indonesia**
3. Aplikasi memuat ulang dirinya dalam bahasa pilihan dan mengingatnya

**Sistem** mengikuti bahasa perangkat. Bahasa Inggris adalah bahasa sumber. Widget dan notifikasi sistem mengikuti pilihan yang sama, dan tanggalnya memakai locale pilihan itu.

---

## Struktur Proyek

```
tolist/
├── app/
│   ├── schemas/                      # skema Room hasil ekspor untuk migrasi
│   └── src/
│       ├── main/
│       │   ├── java/com/tolist/app/
│       │   │   ├── MainActivity.kt   # activity utama, intent tertunda, seeding
│       │   │   ├── data/             # entity Room, DAO, database, preferensi, repository, sinkron kalender
│       │   │   ├── domain/           # logika pengulangan, hitungan kebiasaan, parser pintar
│       │   │   ├── reminder/         # alarm, channel, notifikasi, receiver
│       │   │   ├── ui/               # tema Compose, komponen bersama, semua layar
│       │   │   └── widget/           # widget layar utama
│       │   └── res/                  # string (Inggris, Indonesia), layout, ikon
│       └── test/java/com/tolist/app/ # unit test pengulangan, parser dan kebiasaan
├── assets/
│   ├── tolist-mark.png               # logo header README
│   └── screenshots/                  # tangkapan layar untuk README
├── scripts/make_release_notes.py      # menyusun isi rilis dua bahasa dari changelog
├── gradle/libs.versions.toml          # versi dependensi yang dipin
├── .github/workflows/ci.yml           # test, lint, APK debug dan rilis
├── .github/workflows/release.yml      # rilis bertag dengan APK terlampir
├── CHANGELOG.md                      # riwayat rilis (Inggris)
├── CHANGELOG.id.md                   # riwayat rilis (Indonesia)
├── README.md                         # dokumentasi utama (Inggris)
└── README.id.md                      # dokumentasi (Bahasa Indonesia)
```

---

## Pengembangan

### Menambah string baru untuk pengguna

1. Tambahkan kunci ke `app/src/main/res/values/strings.xml` (Inggris)
2. Tambahkan kunci yang sama ke `app/src/main/res/values-in/strings.xml` (Indonesia)
3. Pakai dengan `stringResource(R.string.kunci_kamu)`

> [!WARNING]
> File di bawah `app/build/` adalah hasil generate. Jangan diedit manual, ubah file sumbernya.

### Mengubah database

1. Ubah entity di `app/src/main/java/com/tolist/app/data/Entities.kt`
2. Naikkan versi di `data/Database.kt` dan tambahkan migrasi
3. Jalankan build agar `app/schemas/` mengekspor skema baru, lalu commit

---

## Pengujian

Jalankan verifikasi lengkap sebelum setiap push, keduanya harus bersih:

```bash
./gradlew testDebugUnitTest lintDebug
```

| Pemeriksaan | Syarat |
|-------|-------------|
| `testDebugUnitTest` | Seluruh suite harus lulus |
| `lintDebug` | Tidak boleh ada error |

Lint berjalan dengan aturan Android lint standar dari AGP.

---

## Keamanan

tolist tidak punya izin internet, jadi aplikasinya sendiri tidak pernah mengunggah apa pun. Sinkron kalender bersifat opsional dan menulis ke kalender yang kamu pilih: jika kalender itu milik akun yang tersinkron, aplikasi kalendermu bisa mengunggahnya. Cadangan dimatikan di level OS, cadangan yang diekspor bisa dienkripsi dengan frasa sandi (AES-256-GCM, kunci PBKDF2), PIN opsional hanya disimpan sebagai hash PBKDF2 bersalt, dan file apa pun yang diimpor sebagai cadangan divalidasi penuh sebelum database disentuh. APK rilis diperkecil dan ditandatangani dengan kunci rilis yang disimpan di luar repository. Dependensi hanya AndroidX, tanpa SDK analitik atau iklan.

> [!NOTE]
> Menemukan celah keamanan? Laporkan secara privat lewat proses di [`SECURITY.md`](SECURITY.md), bukan di issue publik.

---

## Integrasi Berkelanjutan

| Workflow | Tujuan |
|----------|---------|
| `ci.yml` | Menjalankan unit test dan lint, lalu build APK debug dan rilis pada setiap push dan pull request |
| `release.yml` | Build APK rilis bertanda tangan pada tag `v*` dan menerbitkan GitHub release dengan catatan dua bahasa |

---

## FAQ

<details>
<summary><b>Kenapa pengingat datang terlambat?</b></summary>

Alarm eksak butuh izin sistem, dan penghemat baterai agresif bisa menunda kerja. Aktifkan izin alarm eksak di Pengaturan, lalu kecualikan tolist dari optimasi baterai.

</details>

<details>
<summary><b>Di mana dataku disimpan?</b></summary>

Hanya di perangkat ini, di database lokal. Tidak ada yang diunggah. Ekspor file cadangan dari Pengaturan untuk menyimpan salinan atau pindah perangkat.

</details>

<details>
<summary><b>Betulkah semua fitur gratis?</b></summary>

Ya. Tidak ada iklan, akun, atau tingkat berbayar. Semua tema, widget dan tipe pengingat terbuka.

</details>

<details>
<summary><b>Bagaimana cara memakai Buat pintar?</b></summary>

Ketik tugas seperti kamu mengatakannya, misalnya "Ke dokter gigi besok jam 9 pagi @Kesehatan". tolist membaca tanggal, jam, kategori dan prioritas, lalu membuka editor biasa untuk pemeriksaan akhir.

</details>

<details>
<summary><b>Apa yang terjadi pada tugas berulang saat diselesaikan?</b></summary>

Tugas pindah ke kemunculan berikutnya, tidak pernah lebih awal dari hari ini, jadi menyelesaikan tugas harian kemarin tetap menyisakan hari ini. Subtugas direset, pengingat baru dijadwalkan, dan kemunculan yang selesai tetap tersimpan di riwayat penyelesaian tugas. Urungkan di snackbar mengembalikan tugas persis seperti sebelumnya.

</details>

---

## Penulis

<div align="center">

| [![Nicolas Dwi Dharma](https://github.com/nekonaru.png?size=100)](https://github.com/nekonaru) |
|:---:|
| **Nicolas Dwi Dharma** |
| [github.com/nekonaru](https://github.com/nekonaru) |

</div>

---

## Lisensi

Didistribusikan di bawah **MIT License**. Lihat [`LICENSE`](LICENSE) untuk informasi lebih lanjut.
