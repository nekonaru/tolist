# Changelog

Semua perubahan penting di tolist dicatat di sini. Terbaru di atas.

## v2.38.1

Perbaikan lanjutan untuk redesen v2.38.0, agar target sentuh memenuhi batas 48dp dan kontras teks tetap memenuhi WCAG AA.

### Peningkatan

- **Metadata tugas melingkari.** Baris tugas kini mempertahankan metadata waktu, kategori, pengingat, dan pola pada dua baris, bukan memotongnya.
- **Kontras pil ringkasan hero.** Pil ringkasan di bawah tanggal kini memakai warna primary dan onPrimary yang sudah diuji, sehingga teksnya memenuhi WCAG AA.
- **Ukuran target sentuh.** Seluruh sel tab di bilah bawah minimal 48dp.

### Perbaikan bug

- **Kontras label prioritas.** Label prioritas kini kembali mempertahankan kontras aslinya dengan kata dan warnanya.

## v2.38.0

Seluruh aplikasi mendapat tampilan ekspresif yang baru: bilah bawah pil melayang, kartu dan chip lebih bulat, hero Hari ini lebih kaya, dan pegas lebih responsif, tanpa mengubah fitur atau datamu.

### Peningkatan

- **Navigasi pil melayang.** Bilah bawah kini menjadi pil membulat melayang dengan bayangan dan border lembut, tab terpilih berada di indikator pil beranimasi dengan label tebal, dan TalkBack membaca tab sebagai tab.
- **Permukaan lebih bulat di semua layar.** Kartu, sheet, dialog, dan menu Lainnya memakai radius sudut lebih besar dan tona wadah permukaan baru, sehingga skin terang dan gelap mendapat kedalaman tanpa warna baru.
- **Hero Hari ini lebih kaya.** Header gradien mendapat perpaduan diagonal, ring luar tipis yang tenang dan bidang titik di satu sudut, pil ringkasan di bawah tanggal, dan ring kemajuan yang lebih tebal.
- **Baris tugas lebih ramah.** Kartu tugas lebih bulat dengan border lembut, aksen kategori lebih tinggi, prioritas sebagai pil berwarna, jumlah subtugas sebagai pil, dan cakram berwarna di belakang tugas berbintang.
- **Header dan chip lebih jelas.** Header layar memakai judul tebal dengan tombol kembali dalam lingkaran terisi, chip filter lebih tinggi dengan tanda centang pada yang terpilih, hitungan seksi berada di pil, serta tombol kembali, kolom pencarian, dan keadaan kosong mengikuti bentuk baru.
- **Tombol Tambah diperluas.** Hari ini kini memakai satu tombol Tambah diperluas beserta labelnya, dan aksi sheet konteks berada di samping ubin ikon berwarna.
- **Gerak lebih responsif.** Pegas tekan, chip, navigasi, dan penempatan daftar sedikit lebih kaku, jadi interaksi selesai lebih cepat sementara pengaturan gerak berkurang tetap dihormati.

## v2.37.0

Satu tugas kini bisa punya beberapa pengingat, masing-masing dengan alarmnya sendiri, dan pengingat bisa ditunda 10 menit, 1 jam atau besok pagi.

### Fitur baru

- **Beberapa pengingat.** Chip pengingat di editor tugas kini bisa dinyalakan dan dimatikan: tugas menyimpan sebanyak yang kamu pilih (tepat waktu, 10 atau 30 menit, 1 jam atau 1 hari sebelumnya), dan setiap pengingat menjadwalkan alarmnya sendiri. Database naik ke skema 6 dengan migrasi 5 ke 6 yang diuji, yang memindahkan pengingat tunggal lama ke tabel baru, dan menyelesaikan atau menghapus tugas membatalkan semuanya bersama.
- **Preset tunda.** Notifikasi pengingat tetap memakai durasi tunda dari pengaturan sebagai aksi cepat dan menawarkan 10 menit, 1 jam serta besok pukul 09.00 satu ketukan lagi. Tunda menggantikan alarm lain dari tugas itu, jadi tidak ada yang berbunyi dua kali selama menunggu.

### Peningkatan

- **Cadangan menyimpan semua pengingat.** Cadangan yang diekspor memuat baris pengingat (tetap versi format 1), impor memvalidasinya terhadap tugasnya, dan pengingat tunggal dari cadangan lama dipulihkan ke tabel baru.

## v2.36.0

Lainnya kini membuka layar Statistik: tujuh hari terakhir tugas selesai, menit fokus dan konsistensi kebiasaan sekilas, dibanding minggu sebelumnya.

### Fitur baru

- **Statistik mingguan.** Entri Statistik baru di Lainnya menampilkan kartu ringkasan berisi tugas selesai dan menit fokus beserta perubahannya dibanding minggu lalu, grafik batang tujuh hari untuk tugas per hari, titik konsistensi setiap kebiasaan dengan persentase kebiasaan keseluruhan, dan rangkaian kebiasaan terbaik saat ini. Layar ini hanya membaca jendela dua minggu yang dibutuhkannya lewat query database yang sempit, dan tampilan kosong muncul sampai ada yang bisa ditampilkan.

## v2.35.0

Tugas yang dihapus kini menunggu di Tempat sampah selama 30 hari, dan teks yang dibagikan dari aplikasi lain terbuka sebagai draf tambah cepat.

### Fitur baru

- **Tempat sampah.** Menghapus tugas tidak langsung menghilangkannya: tugas pindah ke Tempat sampah di Lainnya, yang menampilkan tanggal hapus dan menyediakan Pulihkan atau Hapus permanen, dan baris yang lebih tua dari 30 hari dibersihkan otomatis saat aplikasi dibuka. Urungkan tetap mengembalikan tugas, dan file lampiran bertahan sampai barisnya benar-benar hilang.
- **Bagikan ke tolist.** Membagikan teks atau tautan dari aplikasi lain, misalnya aksi Bagikan di browser, membuka tolist dengan teks yang sudah diketik di tambah cepat, siap disimpan sebagai tugas.

### Peningkatan

- **Cadangan memuat Tempat sampah.** Cadangan yang diekspor juga memuat tugas di Tempat sampah, dan mengimpornya memulihkan tugas itu ke Tempat sampah, jadi pemulihan tidak pernah kehilangan tugas yang masih bisa diselamatkan.

## v2.34.0

Layar Hari Ini mendapat header dan daftar baru: hero mengecil saat digulir, baris tugas ringkas dan dikelompokkan per waktu, satu tombol Tambah menggantikan dua tombol bawah, dan Material You masuk ke pilihan tema.

### Fitur baru

- **Warna Material You.** Tema punya pilihan Material You di samping delapan skin: di Android 12 ke atas aplikasi mengikuti warna dari wallpaper dalam mode terang dan gelap. Memilih skin atau tema kustom mematikannya lagi.

### Peningkatan

- **Header Hari Ini yang mengecil.** Hero dimulai sebagai blok sapaan dan melipat menjadi satu baris ringkas berisi tanggal, sisa tugas dan cincin progres saat digulir, sementara gradien mesh tetap di belakang keduanya. Tarik ke bawah di bagian atas untuk membukanya lagi, dan lemparan gulir berhenti di keadaan terdekat.
- **Baris tugas ringkas.** Baris Hari Ini setinggi 72 sampai 88 dp: centang, judul beserta jam, kategori, pengingat, pengulangan dan prioritas, serta bintang berbagi satu baris. Geser, sheet tekan lama dan subtugas inline tetap sama.
- **Bagian per waktu.** Daftar Hari Ini dikelompokkan menjadi Terlewat, Pagi, Siang, Sore, Malam dan Tanpa waktu, dengan Selesai di rak yang bisa dilipat. Chip filter dan tombol waktu atau prioritas tetap seperti semula.
- **Satu tombol Tambah.** Dua tombol bawah kini satu FAB Tambah, dan sheet tambah cepat, yang membaca apa yang kamu ketik sambil mengetik, menjadi satu-satunya input pintar di Hari Ini.
- **Mode ubah urutan.** Pegangan tarik hanya muncul saat Ubah urutan aktif. Mode itu menampilkan hari sebagai satu daftar datar, jadi tarikan melewati batas bagian.
- **Token desain.** Jarak, radius dan durasi animasi berasal dari satu objek token bersama di file Hari Ini yang berubah.
- **Plural dan locale.** Sisa hitungan di Hari Ini, widget dan kategori memakai plural, dan tanggal widget serta notifikasi tetap memakai locale bahasa aplikasi.
- **Target sentuh lebih besar.** Centang, bintang, pegangan tarik dan baris subtugas berukuran 48 dp, dan TalkBack mendapat aksi kustom selesai, bintang, hapus, naik dan turun di setiap baris.
- **Prioritas dengan kata.** Prioritas selalu tertulis di samping warnanya, tidak pernah warna saja.

## v2.33.0

Draf editor yang belum disimpan bertahan setelah proses dimatikan, dan layar Hari Ini meminta setiap daftar ke database alih-alih menyaring seluruh tabel tugas.

### Peningkatan

- **Daftar Hari Ini dari database.** Layar Hari Ini tidak lagi menyaring dan mengurutkan semua tugas di memori: hari ini, terlambat, mendatang, selesai, berbintang, kategori dan pencarian masing-masing satu query, dan hanya hasil kecilnya yang diurutkan untuk tombol waktu atau prioritas.
- **Selesai bertahap.** Segmen Selesai memuat 100 tugas sekaligus dengan tombol Muat lagi, jadi riwayat panjang tidak dimuat seluruhnya.

### Perbaikan bug

- **Draf editor hilang setelah proses dimatikan.** Edit yang belum disimpan di editor tugas kini kembali setelah Android mematikan aplikasi di latar belakang: field, subtugas dan path lampiran yang disiapkan ditulis ke saved state saat berubah dan dipulihkan saat dibuka lagi, lalu dihapus oleh simpan atau buang.

## v2.32.0

Logika editor tugas kini berada di ViewModel, dengan unit test untuknya.

### Peningkatan

- **Editor tugas yang bisa diuji.** Memuat tugas, state field dan dialog, validasi, simpan, hapus, duplikat, bagikan serta draf subtugas dan lampiran dipindahkan dari composable editor ke ViewModel Editor, jadi layar hanya menggambar state dan mengirim event, dan logika editor tercakup unit test JVM.

## v2.31.0

Repository dipecah per domain, dengan kelas lama tetap sebagai fasad tipis.

### Peningkatan

- **Kelas repository yang lebih kecil.** Satu repository besar kini menjadi beberapa repository domain (tugas, kebiasaan, catatan, fokus, cadangan, rutinitas dan pemeliharaan) di atas satu core bersama, dan ToListRepository mendelegasikannya, jadi call site dan perilaku tetap sama.

## v2.30.0

Logika layar Hari Ini kini berada di ViewModel, dengan unit test untuknya.

### Peningkatan

- **Layar Hari Ini yang bisa diuji.** Penyaringan, pengurutan, pencarian, pilihan, tambah cepat dan aksi konteks dipindahkan dari composable ke ViewModel Hari Ini, jadi layar hanya menggambar state dan mengirim event, dan logika daftarnya tercakup unit test JVM.

## v2.29.0

Pengerasan alur kunci dan cadangan, kebijakan keamanan yang lebih jelas, dan dukungan Android 16 (target SDK 36).

### Fitur baru

- **Kredensial perangkat di dialog lupa PIN.** Lupa PIN kini menawarkan sidik jari, wajah atau PIN perangkat untuk membuka aplikasi tanpa menghapus apa pun, dan hanya PIN aplikasi yang dihapus.
- **Pilihan kalender.** Sinkron kalender bisa menulis ke kalender yang kamu pilih, bukan selalu kalender pertama yang bisa ditulis.

### Peningkatan

- **Lupa PIN dijaga.** Penghapusan semua data kini membutuhkan kata HAPUS yang diketik dan hitungan mundur 10 detik, jadi satu ketukan tak sengaja tidak bisa menghapus semuanya.
- **Ekspor terenkripsi lebih dulu.** Saat PIN aktif, ekspor meminta PIN lagi, jalur terenkripsi menjadi bawaan, dan ekspor biasa butuh ketukan kedua. Frasa sandi cadangan minimal 8 karakter, dengan petunjuk kekuatan.
- **Aksi Selesai di notifikasi butuh buka kunci.** Di Android 12 ke atas dengan PIN aktif, aksi Selesai pada pengingat meminta perangkat dibuka kuncinya lebih dulu.
- **Peringatan data kalender.** Pengaturan menyatakan bahwa judul, catatan dan waktu tugas ditulis ke kalender pilihan dan bisa sampai ke cloud akun yang tersinkron.
- **Target SDK 36.** Aplikasi kini menargetkan Android 16 (API 36) dan tetap berjalan di Android 8.0 (API 26), dibangun dengan compile SDK 36.
- **Kebijakan keamanan.** SECURITY.md kini menyatakan dengan jelas apa yang dilindungi PIN, apa yang dilindungi sandbox Android, dan apa yang tidak bisa dilindungi keduanya.

## v2.28.0

Penyelesaian dan pengingat yang lebih andal: notifikasi lama tidak bisa lagi menyelesaikan kemunculan berikutnya, setiap penyelesaian bisa diurungkan, dan rangkaian kebiasaan mingguan dihitung per minggu.

### Fitur baru

- **Urungkan penyelesaian.** Menyelesaikan tugas, termasuk tugas berulang yang pindah ke tanggal berikutnya dan pilihan banyak sekaligus, menampilkan Urungkan di snackbar, yang mengembalikan tanggal, status selesai, subtugas dan riwayat penyelesaiannya.
- **Hentikan suara akhir fokus.** Sesi fokus yang selesai bisa dibisukan dengan Hentikan suara, dan nadanya berhenti sendiri setelah 30 detik atau saat layar ditutup.

### Peningkatan

- **Bahasa aplikasi di mana-mana.** Notifikasi, widget dan teks awal pertama kali mengikuti bahasa yang dipilih di aplikasi, bukan hanya bahasa perangkat, dan tanggal notifikasi diformat dengan locale itu, bukan ISO.
- **Pindah tugas berulang dengan sadar.** Pindah ke besok kini menanyakan apakah hanya kemunculan ini atau seluruh rangkaian, dan seluruh rangkaian menyetel ulang jadwal bulanan atau tahunannya.
- **Alarm tepat setelah izin.** Saat izin alarm tepat diberikan, pengingat langsung dijadwalkan ulang tanpa menunggu restart berikutnya.
- **Kemunculan hari ini dipertahankan.** Menyelesaikan tugas harian yang terlewat tidak lagi melewati hari ini dan melompat ke besok.
- **Rangkaian kebiasaan mingguan.** Kebiasaan dengan target mingguan di bawah tujuh menghitung minggu berturut-turut yang mencapai target, dan minggu yang masih berjalan tidak memutus rangkaian.

### Perbaikan bug

- **Pengingat lama menyelesaikan kemunculan berikutnya.** Notifikasi tugas berulang yang sudah selesai dihapus saat penyelesaian, dan aksi Selesai dari notifikasi lama diabaikan saat tanggalnya tidak lagi cocok dengan tugas.
- **Simpan catatan ganda.** Editor catatan mengabaikan ketukan kedua pada Simpan selama yang pertama berjalan.
- **Editor tugas basi.** Simpan tetap nonaktif sampai tugas dimuat, penyimpanan ditolak saat baris berubah di tengah jalan dengan opsi Muat ulang, dan tugas yang dihapus di tempat lain dilaporkan, bukan dibuat ulang.
- **Pengingat hilang diam-diam.** Pengingat yang waktunya sudah lewat kini menampilkan peringatan di editor, bukan menghilang tanpa pesan.
- **Suara akhir fokus bertumpuk.** Penyelesaian manual tidak berbunyi, dan penyelesaian otomatis membatalkan alarm akhirnya lebih dulu sehingga nada layar dan notifikasi tidak berbunyi bersamaan.

## v2.27.0

Cadangan yang selalu bisa dipulihkan, pemulihan terenkripsi yang hemat memori, dan lampiran yang melaporkan kegagalannya.

### Fitur baru

- **Cadangan terenkripsi per potongan.** Ekspor baru memakai format TLST2: potongan AES-256-GCM berukuran 1 MiB dengan nonce berbasis penghitung dan potongan akhir yang terautentikasi. Pemulihan hanya menyimpan satu potongan di memori, bukan seluruh file, jadi cadangan terenkripsi besar tidak lagi berisiko kehabisan memori. Cadangan dengan format lama TLST1 tetap bisa diimpor.

### Peningkatan

- **Satu batas untuk cadangan.** Ekspor dan impor memakai batas yang sama (total 250 MB, 50 MB per lampiran, 10 MB JSON). Ekspor yang tidak akan bisa dipulihkan ditolak sebelum ditulis, dengan pesan yang menyebut batasnya.
- **Cadangan lebih kecil dan terverifikasi.** JSON ditulis tanpa indentasi, lampiran dialirkan dengan buffer tetap, dan setiap ekspor dibaca ulang dan diperiksa sebelum dibagikan.
- **Orientasi foto.** Foto didekode tegak sesuai orientasi EXIF-nya, di thumbnail, galeri, dan editor.
- **Crop lebih tajam.** Editor crop mempertahankan hingga 2048 px, bukan 1200, dan file asli dihapus setelah file hasil crop tersimpan.

### Perbaikan bug

- **Kegagalan lampiran yang senyap.** Foto, audio, atau video yang terlalu besar atau tidak bisa dibaca kini menampilkan pesan, dengan indikator progres kecil saat disalin. File parsial tidak pernah ditinggal.

## v2.26.0

Pekerjaan yang belum selesai kini bertahan: timer fokus, draf, dan undo hapus tidak lagi hilang karena pindah tab, kunci, atau proses dimatikan.

### Fitur baru

- **Timer fokus yang tetap berjalan.** Sesi aktif disimpan (waktu mulai, waktu selesai, sisa waktu, jeda, label, tugas, dan menit rencana) dan dipulihkan setelah pindah tab, kunci PIN, atau proses dimatikan, bukan hanya hidup di layar.
- **Overlay kunci.** Layar kunci kini menutupi aplikasi alih-alih menggantinya, jadi editor yang terbuka mempertahankan draf dan timer yang berjalan mempertahankan statusnya saat aplikasi dikunci. Isi di baliknya tidak digambar, tidak bisa difokuskan, dan tidak dibaca TalkBack.
- **Status per tab.** Setiap tab bawah menyimpan posisi gulir, filter, dan chip saat berpindah dan kembali.

### Peningkatan

- **Simpan lebih cepat.** Refresh widget tidak lagi menahan penyimpanan selama setengah detik: ia berjalan di latar pada scope aplikasi dan menggabungkan beberapa perubahan menjadi satu pembaruan.
- **Perlindungan draf.** Editor catatan dan template menyimpan drafnya melewati kunci atau proses dimatikan dan bertanya sebelum membuangnya, dan pintasan atau notifikasi yang akan mengganti draf terbuka kini bertanya dulu.

### Perbaikan bug

- **Aksi terbatalkan saat sheet ditutup.** Menyelesaikan, membintangi, memindahkan, atau menduplikasi tugas dari sheet-nya berjalan di scope sheet, jadi menutup sheet bisa membatalkan penulisan di tengah jalan. Kini berjalan di scope aplikasi, dan alarm serta entri kalender milik tugas yang tersimpan tetap ditulis walau pemanggilnya dibatalkan.
- **Refresh widget macet setelah pembatalan.** Refresh yang dibatalkan bisa membuat gerbang refresh tetap berstatus berjalan dan memblokir semua pembaruan berikutnya. Gerbang kini melepas saat pembatalan dan menjalankan giliran yang tertunda.
- **Undo hilang saat pindah tab.** Snackbar undo hapus berjalan di scope layar, jadi meninggalkan tab menyelesaikan penghapusan dan membuang file lampirannya. Kini berjalan di scope aplikasi dan bertahan saat pindah tab.

## v2.25.1

Parsing yang lebih pintar untuk jam, pengulangan mingguan, dan teks yang harus tetap seperti diketik.

### Fitur baru

- **Frasa tanggal lain.** Smart create membaca "3 hari lagi" dan "in 2 weeks", tanggal tanpa tahun seperti "25 desember" (yang terdekat berikutnya), dan "<hari> depan" seperti "jumat depan".
- **Interval pengulangan dari kata.** "setiap 3 hari" dan "every 2 weeks" kini mengisi interval pengulangan, bukan hanya satuannya.

### Perbaikan bug

- **Akhiran jam.** "jam 10 siang" menjadi 10:00 bukan 22:00, "jam 1 malam" menjadi 01:00 bukan 13:00, dan "jam 12 malam" menjadi tengah malam. Jam sore dan malam tetap bergeser dengan benar.
- **"Setiap minggu".** Kini berarti pengulangan mingguan, sementara "setiap hari minggu" tetap berarti setiap hari Minggu.
- **Alamat email.** @ pada "budi@example.com" tidak lagi dibaca sebagai kategori.
- **Angka di judul.** "upgrade versi 2.10" dan "beli gula 1.50 kg" mempertahankan angkanya, karena angka bertitik hanya dianggap jam setelah jam, pukul, atau at, atau sebelum pagi, siang, sore, malam, am, atau pm.
- **Tagar di judul.** Hanya tag prioritas yang dikenali yang dihapus, jadi "bayar invoice #12" tetap menyimpan "#12".

## v2.25.0

Enkripsi frasa sandi opsional untuk cadangan, jadi file cadangan bisa keluar dari perangkat tanpa membuka isinya.

### Fitur baru

- **Cadangan terenkripsi.** Ekspor kini menawarkan frasa sandi dengan konfirmasi dan menyimpan cadangan sebagai file .tlst terenkripsi, sementara ekspor ZIP biasa tetap satu ketuk.
- **Impor terenkripsi.** Memilih file terenkripsi akan meminta frasa sandinya, mendekripsi ke file sementara, lalu menjalankan validasi penuh yang sama seperti cadangan biasa. Frasa sandi salah menampilkan pesan jelas dan tidak mengubah apa pun.
- **Detail enkripsi.** AES-256-GCM dengan kunci turunan PBKDF2-HMAC-SHA256 sebanyak 600.000 iterasi, salt dan IV acak di setiap ekspor. Frasa sandi tidak pernah disimpan.

### Peningkatan

- **Teks cadangan.** Bagian cadangan kini menjelaskan bahwa cadangan terenkripsi membutuhkan frasa sandinya dan tidak bisa dipulihkan tanpanya, dalam bahasa Inggris dan Indonesia.

## v2.24.0

Riwayat penyelesaian untuk tugas berulang, tersimpan di setiap pengulangan dan tampil di editor serta Review hari ini.

### Fitur baru

- **Riwayat penyelesaian.** Menyelesaikan tugas, termasuk tugas berulang yang pindah ke tanggal berikutnya atau pilihan banyak tugas, kini menyimpan tanggal kemunculan dan waktu dicentang ke tabel riwayat baru, dan membuka kembali tugas menghapus entri terakhir lagi.
- **Riwayat di editor.** Tugas yang punya riwayat menampilkan sepuluh kemunculan terakhir beserta tanggalnya dan jumlah totalnya, dan tugas berulang merangkumnya sebagai berapa kali sudah dikerjakan.
- **Rangkaian dan hitungan mingguan.** Review hari ini menampilkan berapa tugas yang selesai minggu ini dan rangkaian saat ini untuk setiap tugas berulang, diperkirakan dari tanggal yang tersimpan.
- **Riwayat di backup.** Riwayat penyelesaian ikut dalam backup JSON dan divalidasi saat impor, jadi restore menyimpannya dan penyelesaian yang menunjuk tugas tidak ada menolak file.

### Peningkatan

- **Pembaruan database.** Database naik ke skema 4 dengan migrasi 3 ke 4 yang diuji, menambah tabel riwayat dan indeksnya.

## v2.23.0

Buka dengan sidik jari atau wajah di layar kunci, dengan PIN yang selalu tersedia sebagai cadangan.

### Fitur baru

- **Buka dengan biometrik.** Saat PIN aktif dan perangkat punya sidik jari atau wajah terdaftar, layar kunci menawarkan buka dengan biometrik, mencobanya sekali saat muncul, dan kolom PIN tetap bisa dipakai setelah batal atau gagal.
- **Tombol biometrik.** Sakelar di Pengaturan, Kunci aplikasi, aktif secara default, mematikan tawaran biometrik tanpa menghilangkan PIN.

### Peningkatan

- **Penanganan terkunci.** Setelah terlalu banyak percobaan biometrik, layar kunci menjelaskan bahwa biometrik terkunci atau dimatikan dan mengarahkan ke PIN, dan tawaran biometrik disembunyikan saat jeda PIN berjalan.

## v2.22.0

Widget yang mengikuti pergantian hari, layar Hari ini yang tidak pernah menampilkan kemarin, dan dialog PIN yang memakai jeda yang sama dengan layar kunci.

### Fitur baru

- **Pengingat kalender.** Alarm di kalender perangkat kini punya saklar sendiri, mati secara bawaan, karena tolist sudah mengirim pengingatnya sendiri.

### Peningkatan

- **Satu penyegaran widget per gelombang.** Simpan, selesai, dan tulis kalender yang terjadi bersamaan kini menghasilkan satu pembaruan widget, bukan beberapa, masing-masing membaca tabel tugas sekali.
- **Layar sadar siklus hidup.** Layar utama mengumpulkan data hanya saat terlihat, dan jalur widget, tugas selesai, pengingat, serta pemulihan memakai kueri yang lebih sempit alih-alih seluruh tabel tugas.
- **Bantuan pengingat berulang.** Saat tugas berulang, editor menjelaskan bahwa pengingat berbunyi sekali per kemunculan dan dijadwalkan lagi ketika tugas diselesaikan.
- **Teks cadangan.** Baris ekspor kini menyebut bahwa pengaturan dan PIN tidak ikut tercadang.

### Perbaikan bug

- **Widget setelah tengah malam.** Semua widget dimuat ulang tepat setelah tengah malam lewat alarm tidak eksak miliknya sendiri yang menjadwalkan ulang dirinya, bukan menunggu siaran tanggal yang tidak lagi diterima aplikasi di Android modern.
- **Tanggal Hari ini basi.** Layar Hari ini, header, dan hitungannya mengikuti tanggal sebenarnya saat tengah malam dan saat aplikasi kembali aktif.
- **Hitungan widget minggu dan bulan.** Hanya menghitung tugas terbuka, sama seperti widget hitungan, bukan tugas selesai.
- **Acara kalender.** Tugas tanpa jam menjadi acara sepanjang hari, bukan acara 09.00 sampai 10.00, dan alarm kalender perangkat hanya ditambahkan jika kamu mengaktifkannya.
- **Jeda dialog PIN.** Mengganti atau menghapus PIN kini mencatat percobaan salah dan menunggu jeda yang sama dengan layar kunci.
- **Privasi notifikasi fokus.** Saat PIN aktif, notifikasi fokus menyembunyikan label sesinya di balik teks umum.

## v2.21.2

Stabilitas data: database naik ke skema 3 dengan migrasi yang teruji, jadwal pengulangan tidak lagi bergeser, dan editor menjaga drafnya.

### Perbaikan bug

- **Pengulangan bulanan dan tahunan.** Tugas yang berulang pada tanggal 31 kini kembali ke tanggal 31 setelah bulan pendek, bukan tertahan di 28, dan tugas tahunan pada 29 Februari tetap memakai tanggal kabisatnya.
- **Sesi fokus ganda.** Satu sesi fokus tercatat sekali, meski layar timer dan alarm sama-sama melaporkannya, dan duplikat lama digabung saat upgrade database.
- **Kalender dan widget tidak sinkron.** Memindahkan tugas ke hari lain memperbarui acara kalender perangkatnya, dan membintangi tugas menyegarkan widget di layar utama.
- **Pemulihan cadangan.** Tugas yang kategorinya tidak ada di cadangan dipulihkan ke kategori bawaan alih-alih menolak seluruh file, dan file cadangan lama dibersihkan dari cache.
- **Simpan ganda.** Editor mengabaikan ketukan kedua pada Simpan selama simpanan pertama masih berjalan.
- **Perubahan belum tersimpan.** Keluar dari editor dengan perubahan kini meminta konfirmasi sebelum dibuang.

### Peningkatan

- **Ketahanan state.** Tab yang terbuka, editor beserta drafnya, dan status buka kunci bertahan saat konfigurasi berubah atau sistem membuat ulang, jadi perubahan tema, font, dan bahasa tidak lagi menutup editor.
- **Konfirmasi impor.** Mengimpor cadangan kini meminta konfirmasi dulu dan menyarankan mengekspor data saat ini.
- **Kueri lebih cepat.** Index database baru mempercepat daftar tugas selesai dan pencarian sesi fokus.

## v2.21.1

Enam perbaikan audit: tugas berulang selalu maju, duplikat punya file lampiran sendiri, dan kunci PIN tidak lagi bocor atau memperlambat aplikasi.

### Perbaikan bug

- **Tugas berulang.** Menyelesaikan tugas berulang yang masih di depan atau sudah lama terlewat kini selalu memindahkannya ke tanggal berikutnya setelah hari ini, bukan membiarkannya di hari yang sama atau menandainya selesai selamanya, dan hari khusus tetap dihormati.
- **Lampiran duplikat.** Menduplikasi tugas menyalin file foto, audio dan videonya ke nama baru, jadi menghapus satu tugas tidak menghapus file tugas lain, dan cadangan dengan dua baris bernama file sama hanya mengekspornya sekali alih-alih gagal.
- **Privasi widget.** Saat PIN aktif, setiap isi dan angka widget disamarkan, termasuk Berikutnya, dan widget diperbarui begitu PIN dipasang atau dihapus.
- **Lupa PIN.** Aplikasi hanya terbuka setelah semua data dan PIN benar-benar hilang, dengan dialog progres selama prosesnya.
- **Waktu layar kunci.** Layar kunci tidak lagi muncul terlambat: splash menunggu pengaturan, dan tangkapan layar diblokir sejak frame pertama lewat cermin PIN yang sinkron.
- **Hapus data.** Hapus semua data kini juga membersihkan flag rutinitas, tunda pengingat, penanda pengingat dan cache widget, dan cadangan yang dipulihkan membuang flag rutinitas lama.

### Peningkatan

- **Pemeriksaan PIN di luar thread utama.** Hash dan pemeriksaan PIN kini berjalan di dispatcher latar dengan indikator progres, jadi layar kunci dan dialog PIN tetap responsif.

## v2.21.0

Polesan gerak dan detail kecil: dialog dan layar bergerak dengan satu ritme, dan aksi kecil memberi balasan.

### Peningkatan

- **Gerak dialog.** Setiap dialog (konfirmasi, pemilih, editor, penampil foto, video dan potong) masuk dengan skala dan pudar bersama lalu keluar lebih singkat, jadi penutupan tidak pernah menyentak.
- **Gerak lembar.** Tambah cepat dan lembar konteks tugas memudar dan terangkat saat lembar menetap.
- **Layar Lainnya.** Membuka tujuan di menu Lainnya menggeser dan memudarkan layar baru sesuai arah, dan kembali membaliknya.
- **Bagian editor.** Baris interval ulang dan hari khusus mengembang dan mengempis alih-alih muncul sekaligus.
- **Interaksi kecil.** Chip terpilih menetap sedikit ke depan, bintang memantul saat diubah, sel hari kebiasaan menekan, dan kontrol putar dan jeda fokus berganti dengan skala dan pudar.
- **Onboarding.** Halaman bergeser dan memudar ke satu arah saat berpindah intro, dan tanda splash mendahului tulisan namanya.
- **Getaran.** Chip, bintang, onboarding dan kontrol fokus kini memberi ketukan ringan yang sama dengan bilah tab, di samping ketukan centang dan geser yang sudah ada.
- **Pratinjau widget.** Setiap entri widget di pemilih menampilkan tata letak aslinya di Android 12 ke atas, bukan hanya ikon aplikasi.
- **Gerak dikurangi.** Setiap transisi baru mengikuti skala animasi sistem, jadi Hapus animasi tetap memotongnya menjadi perubahan instan.

## v2.20.1

Tiga perbaikan kecil: pengingat yang tidak lagi hilang, cara menghapus tugas selesai, dan satu tangkapan layar tambahan.

### Perbaikan bug

- **Pengingat tambah cepat.** Pengingat hasil baca teks yang waktu picunya sudah lewat kini menampilkan peringatan di lembar dan tidak disimpan, jadi tugas tetap ditambahkan tanpa alarm yang diam-diam hilang.

### Peningkatan

- **Hapus selesai.** Segmen Selesai punya aksi Hapus tugas selesai dengan konfirmasi, dan keadaan kosongnya sendiri.
- **README.** Layar Lainnya bergabung di galeri tangkapan layar.

## v2.20.0

Polesan dari layar Today kini sampai ke kebiasaan, fokus, kalender, pengaturan dan tema.

### Peningkatan

- **Kebiasaan.** Setiap kartu kebiasaan punya judul dengan warnanya, rangkaian hari dan hitungan mingguan, bilah progres yang beranimasi, dan baris minggu di mana setiap hari adalah area sentuh penuh dengan centang beranimasi. Heatmap mengikuti warna tema dengan garis hari ini, dan keadaan kosong menjadi satu-satunya aksi tambah.
- **Detail kebiasaan.** Statistik dipisah pembatas, kartu minggu memakai progres dan baris hari yang sama, dan heatmap tahunan sama dengan heatmap utama.
- **Fokus.** Lingkar timer punya jalur lebih tipis, busur gradien dengan titik bergerak, angka tabular yang tidak bergetar, dan label sesi di dalam. Memilih tugas, durasi dan suara terlipat saat sesi berjalan; kontrol menjadi satu aksi utama dengan selesai dan batal di bawahnya; riwayat dikelompokkan per hari dengan durasinya dan tombol hapus.
- **Kalender.** Judul bulan di tengah di antara tombol ikon, label hari sejajar di atas kolomnya, tanggal menyimpan angkanya di satu lingkaran dengan titik tugas di bawah, dan strip minggu menjadi pemilih tonal dengan hari ini bergaris. Hari terpilih menampilkan jumlah, keadaan kosong yang tenang, dan daftar dengan ruang napas.
- **Lainnya.** Sepuluh tujuan menjadi satu daftar bergrup dengan ikon tonal, pembatas dan chevron alih-alih sepuluh kartu terpisah.
- **Pengaturan.** Baris memakai satu ritme 56dp, kolom pencarian berbentuk pil, umpan balik tampil sebagai banner tonal, jawaban FAQ membuka dengan chevron berputar, dan Selesai berada di bilah yang menempel.
- **Tema.** Setiap tema menjadi pratinjau layar mini sesuai mode terang atau gelap saat ini, yang terpilih ditandai di baris yang sama agar kartu tidak melompat, dan swatch aksen mendapat area sentuh 44dp dengan centang.


## v2.19.0

Antarmuka yang lebih tenang dan konsisten: jarak yang selaras, tugas selesai yang lebih kalem, dan satu ritme gerak di seluruh aplikasi.

### Peningkatan

- **Layar Today.** Baris chip filter bergulir sampai tepi layar agar chip berikutnya menjadi petunjuk, judul tugas terlambat sejajar dengan kartu, dan daftar berakhir dengan ruang di atas tombol tambah.
- **Kartu tugas.** Tugas yang selesai meredup dengan permukaan yang lebih tenang dan tanpa elevasi, bintang punya area sentuh 44dp, dan chevron subtask berputar alih-alih berganti ikon.
- **Gerak subtask.** Membuka atau menutup subtask menganimasikan tinggi dan pudarnya dengan spesifikasi gerak bersama.
- **Editor.** Setiap bagian memakai satu ritme jarak, dan bilah Simpan kini berupa permukaan dengan pemisah, jadi terlihat menempel di bawah.
- **Bahasa gerak.** Satu set spesifikasi masuk, keluar, warna dan penempatan daftar kini dipakai pratinjau quick add, buka-tutup subtask, chip, centang dan pengurutan ulang daftar.
- **Tanda centang.** Lingkaran selesai menggambar ikon centang milik aplikasi sendiri alih-alih glyph teks, dan statusnya dibacakan ke TalkBack.

## v2.18.1

Tes JVM untuk jalur data paling berisiko: migrasi database, roundtrip backup penuh dan format hash PIN.

### Peningkatan

- **Cakupan tes.** Tes unit Robolectric kini menjalankan migrasi Room 1 ke 2 yang asli terhadap skema yang diekspor (lampiran tugas lama disalin ke tabel attachments, dan tugas tanpa lampiran tidak menambah baris), roundtrip backup penuh (tugas, subtask, kategori, kebiasaan beserta lognya, catatan, baris lampiran dan templat diekspor, dihapus lalu diimpor lagi), dan hashing PIN (hash PBKDF2 menerima PIN-nya sendiri dan menolak PIN yang salah, dan hash SHA-256 lama masih bisa membuka kunci).

## v2.18.0

File sumber UI yang lebih kecil, satu instance repository bersama, dan label TalkBack yang lebih jelas.

### Peningkatan

- **File UI dipecah.** Layar tugas, kalender, smart create, kebiasaan, fokus, perfect day, catatan, templat, kategori, lainnya dan tema kini berada di file masing-masing, bukan di beberapa file raksasa. Tidak ada layar yang berubah perilakunya.
- **Satu instance repository.** Activity, receiver pengingat dan widget kini mengambil ToListRepository dari satu provider, bukan membuatnya di enam tempat.
- **Label TalkBack.** Widget hitungan kini membacakan berapa tugas yang tersisa dan berapa yang terlewat. Setiap ikon di dalam tombol diperiksa: tombol tanpa teks punya label, dan ikon di samping teks tetap dekoratif. Sel hari kebiasaan dan sel hari kalender sudah berlabel dan labelnya dipertahankan.

## v2.17.1

Sinkronisasi kalender yang tidak membuat aplikasi crash karena kegagalan provider, dan build rilis yang tidak lagi butuh keystore untuk dikompilasi.

### Perbaikan bug

- **Sinkronisasi kalender tetap aman.** tolist hanya menulis ke kalender yang mengizinkan perubahan, tidak pernah ke kalender hanya baca, dan kegagalan dari provider kalender ditangkap alih-alih menutup aplikasi.
- **Tidak ada event kalender ganda.** Event yang sudah ada diperbarui di tempat, jadi menghentikan aplikasi di antara menyimpan event baru dan menghapus yang lama tidak lagi meninggalkan duplikat.
- **Setup widget dari id tidak valid.** Layar setup widget kini mendeklarasikan intent filter configure, dan id widget yang tidak valid hanya dibatalkan alih-alih menampilkan layar rusak.

### Peningkatan

- **Build rilis tanpa rahasia.** Varian rilis hanya ditandatangani saat keystore dikonfigurasi, jadi checkout baru atau pull request fork tetap bisa dibangun.
- **Aturan R8 lebih ramping.** Aturan keep ProGuard yang terlalu luas untuk Room dihapus; aturan consumer milik Room menangani kebutuhannya.
- **Satu kolektor pengaturan.** Layar utama kini membaca pengaturan sekali, sadar siklus hidup, untuk flag jendela aman dan gaya bilah status.

## v2.17.0

Restore yang diterapkan sepenuhnya atau tidak menyentuh datamu sama sekali, dan kunci yang tetap terkunci.

### Perbaikan bug

- **Restore atomik.** Backup kini dibuka ke area sementara dan divalidasi penuh sebelum apa pun disentuh. Database diganti dalam satu transaksi, file lampiran dipindahkan hanya setelah berhasil, dan impor yang gagal mempertahankan data lama, file serta pengingatnya.
- **Tidak ada pengingat ganda.** Setiap pengingat yang notifikasinya sudah tampil diingat per tugas, jadi reboot tidak lagi menampilkan pengingat yang sama dan perubahan tanggal tidak menampilkan apa pun. Pengingat yang terlambat hanya dikirim setelah boot atau pembaruan aplikasi yang sebenarnya.
- **Kunci ulang dengan jeda.** Saat PIN aktif, aplikasi kini terkunci lagi hanya setelah satu menit di latar belakang, jadi memilih file atau membuka kamera tidak lagi mengunci kamu. Meninggalkannya lebih lama, atau proses yang dimatikan, tetap menguncinya.

### Peningkatan

- **Backoff PIN lebih kuat.** Jeda setelah PIN salah kini memakai jam monotonik, jadi mengubah waktu perangkat tidak bisa melewatinya, tetap berlaku setelah reboot, dan batasnya satu jam, bukan lima menit.
- **Hash PIN modern.** PIN yang masih tersimpan dengan hash SHA-256 lama di-hash ulang dengan PBKDF2 tepat setelah berhasil dibuka.

## v2.16.0

Satu kolom pencarian untuk tugas, catatan dan templat, serta aksi CI yang diperbarui ke versi terkini.

### Fitur baru

- **Pencarian global.** Entri Cari di Lainnya membuka satu kolom yang menemukan tugas (termasuk judul subtugas), catatan (judul dan isi) dan templat (judul dan catatan) saat kamu mengetik, mulai dua karakter. Hasil dikelompokkan per jenis, dan mengetuk salah satunya membuka editornya.

### Peningkatan

- **CI terbarui.** Workflow CI dan rilis kini memakai versi mayor terkini dari checkout, setup-java, setup-android dan upload-artifact, dan Dependabot memeriksa dependensi Gradle dan GitHub Actions setiap minggu.

## v2.15.1

File lampiran yang tertinggal dari undo yang terhenti atau editor yang crash dibersihkan saat aplikasi dibuka.

### Perbaikan bug

- **Lampiran yatim.** File di folder lampiran yang tidak dirujuk tugas mana pun dan sudah lebih dari satu jam dihapus saat aplikasi dimulai. Undo yang tertunda lalu prosesnya dimatikan, atau file sementara dari editor yang crash, tidak lagi menetap di penyimpanan selamanya. File yang masih dirujuk tugas, dan file yang baru disiapkan editor yang terbuka, tetap disimpan.

## v2.15.0

Widget yang bisa kamu atur tampilannya: pilih warna aksen dan latar terang atau gelap saat menambahkannya.

### Fitur baru

- **Tampilan widget.** Menambahkan widget tolist dari launcher kini membuka layar pengaturan singkat untuk memilih salah satu dari delapan aksen palet atau bawaan tema, serta latar widget terang atau gelap. Pilihan disimpan khusus untuk widget itu.
- **Pratinjau langsung.** Layar pengaturan menampilkan pratinjau widget dengan aksen dan latar yang dipilih sebelum disimpan.
- **Atur ulang nanti.** Di Android 12 ke atas, tekan lama widget dan pakai opsi editnya untuk mengubah tampilan lagi.

### Peningkatan

- **Satu tampilan di semua widget.** Setiap widget (Hari ini, Input cepat, Jumlah, Minggu, Bulan, Berikutnya dan Inspirasi harian) memakai aksen tersimpan untuk judul dan angkanya, serta menyesuaikan warna teks dengan latar yang dipilih.
- **Hapus bersih.** Menghapus widget ikut menghapus tampilan yang tersimpan.

## v2.14.0

Kalender kini menjaga minggumu tetap terlihat saat merencanakan bulan.

### Fitur baru

- **Strip minggu.** Kalender menampilkan tujuh hari dari minggu yang dipilih di atas daftar harian, masing-masing dengan huruf hari, angka tanggal dan titik tugas. Ketuk hari untuk membukanya, dan bulan ikut berpindah jika hari itu ada di bulan lain.
- **Navigasi minggu.** Geser strip atau pakai panahnya untuk berpindah satu minggu.

### Peningkatan

- **Satu pilihan di mana-mana.** Mengetuk hari di grid bulan memindahkan strip ke minggu itu, dan hari yang dipilih masuk dengan pegas dan perubahan warna yang halus.

## v2.13.0

Gestur kembali yang menunjukkan tujuannya, dan menyimpan pekerjaanmu jika berubah pikiran.

### Fitur baru

- **Kembali prediktif.** Geser kembali dari tepi layar dan layar mengikuti jarimu: editor tugas, Buat pintar, dan setiap sublayar Lainnya mengecil, memudar, dan bergeser mengikuti gestur, lalu tertutup saat dilepas. Batalkan gestur dan semuanya kembali dengan pegas, teks dan pilihan yang sudah kamu isi tetap ada.
- **Beranda tetap beranda.** Saat tidak ada yang terbuka, kembali tetap keluar dari aplikasi dengan animasi prediktif bawaan sistem.

## v2.12.0

Atur urutan harimu sendiri, dan batalkan hapus.

### Fitur baru

- **Tarik untuk mengubah urutan.** Setiap tugas Hari ini punya pegangan: tahan lalu tarik tugas ke atas atau ke bawah, dan urutan barunya tersimpan. Urutan manual berlaku saat diurutkan per waktu dan hanya menentukan urutan di dalam slot waktu yang sama.
- **Urungkan hapus.** Menghapus tugas dari geser, lembar aksi, atau multi-pilih kini memunculkan Urungkan di snackbar. Tugas kembali dengan id, subtugas, dan lampiran yang sama, atau seluruh pilihan sekaligus.

### Peningkatan

- **Naikkan dan turunkan.** Lembar aksi bisa memindah tugas Hari ini satu posisi ke atas atau ke bawah, untuk saat menyeret tidak nyaman, termasuk dengan pembaca layar.
- **Dialog hapus lebih jelas.** Sekarang menyebut bahwa penghapusan bisa diurungkan.

## v2.11.0

Pengaturan yang bisa dicari, dan tampilan yang mengikuti pengaturan aksesibilitasmu.

### Fitur baru

- **Pencarian pengaturan.** Kolom pencarian di atas Pengaturan menyaring bagian dan baris saat kamu mengetik, dalam bahasa Inggris atau Indonesia, dan FAQ ikut tersaring.
- **Dukungan teks besar.** Cincin header Hari ini, centang tugas, sel kalender, baris pengaturan, timer fokus dan editor kini membesar atau membungkus pada skala font 200% alih-alih terpotong.
- **Gerak dikurangi.** Animasi kosong yang bernapas dan cahaya fokus berhenti saat skala animator sistem nol, sama seperti animasi Compose yang sudah dimatikan.

### Peningkatan

- **Label TalkBack lebih lengkap.** Aksi kembali, bintang, hapus dan lepas kini mengumumkan fungsinya, dan sel hari kebiasaan serta kalender membacakan tanggal, status dan jumlah tugas.

## v2.10.0

Fokus yang memenuhi layar, daftar centang yang bisa diketuk, dan galeri untuk semua lampiran.

### Fitur baru

- **Fokus imersif.** Saat sesi fokus berjalan, bilah sistem disembunyikan dan gradien bernapas yang lembut muncul di belakang timer. Jeda, selesai, atau keluar mengembalikan semuanya.
- **Pratinjau daftar centang catatan.** Baris yang ditulis sebagai `- [ ] item` atau `- [x] item` di catatan tampil sebagai daftar centang yang bisa diketuk di bawah editor. Mengetuknya membalik status di teks asli, yang tetap bisa diedit.
- **Galeri media.** Galeri kini punya tab Foto, Audio, dan Video. Foto membuka penampil, audio diputar langsung, dan video membuka pemutar.

### Peningkatan

- **Galeri dari semua lampiran.** Galeri menampilkan semua lampiran milik tugas, bukan hanya foto.

## v2.9.0

Kebiasaan yang bisa ditelusuri, dan kalender yang bergerak mengikuti arah.

### Fitur baru

- **Detail kebiasaan.** Ketuk kebiasaan untuk membuka layarnya sendiri: heatmap setahun, total selesai, rangkaian saat ini dan terbaik, serta progres target minggu ini.
- **Pencapaian rangkaian.** Mencapai rangkaian 7, 30 atau 100 hari setelah mencentang mendapat lencana animasi singkat.

### Peningkatan

- **Kalender sesuai arah.** Mengganti bulan kini menggeser judul dan kisi sesuai arah gerakan, dan daftar hari terpilih bertransisi, bukan langsung berganti.

## v2.8.0

Subtugas tanpa meninggalkan daftar.

### Fitur baru

- **Subtugas inline.** Ketuk penghitung subtugas di kartu tugas untuk membukanya, centang item, lalu tutup lagi.

## v2.7.0

Navigasi yang bergerak ke arah yang benar.

### Fitur baru

- **Transisi tab sesuai arah.** Berpindah tab menggeser dan memudarkan layar baru sesuai arah maju atau mundur di bilah bawah.

### Peningkatan

- **Deep link widget.** Mengetuk widget bulan, minggu atau jumlah tugas langsung membuka tab Kalender.

## v2.6.0

Pilih bagaimana harimu diurutkan.

### Fitur baru

- **Tombol urutan.** Ganti daftar Hari ini antara urutan waktu dan prioritas; pilihannya diingat.

## v2.5.2

Status bar yang selalu terbaca.

### Perbaikan bug

- **Ikon status bar.** Kini mengikuti tema aplikasi, bukan hanya mode sistem, jadi tema gelap paksaan tidak lagi meninggalkan ikon gelap di header gelap, dan tema terang paksaan tidak meninggalkan ikon terang di latar terang.

## v2.5.1

Perbaikan kecil untuk aksesibilitas dan dokumentasi.

### Peningkatan

- **Tombol selesai berlabel.** Lingkaran centang tugas kini punya label TalkBack dan peran checkbox.
- **README disinkronkan.** Kedua bahasa kini mendokumentasikan semua yang rilis sejak v1.4: onboarding, aksi geser, lembar aksi, bagikan dan duplikat, pencarian subtugas, heatmap kebiasaan, layar tetap menyala, tujuh widget dan test kontras.

## v2.5.0

Aksesibilitas dan kualitas warna, diperiksa lewat test.

### Fitur baru

- **Test kontras otomatis.** Setiap skin diukur terhadap WCAG AA di unit test, jadi tema baru tidak bisa lolos dengan teks yang sulit dibaca.

### Peningkatan

- **Dua tema diperbaiki.** Forest dan Sunset punya teks putih di atas warna di bawah 4.5:1, warnanya kini lebih gelap.
- **Label aksi ikon.** Bagikan, duplikat, bintang dan panah bulan kini punya label aksesibilitas untuk TalkBack.

## v2.4.0

Lihat konsistensimu sekilas dan tetap fokus.

### Fitur baru

- **Heatmap kebiasaan.** 20 minggu terakhir sebagai kisi hari, diwarnai sesuai jumlah kebiasaan yang selesai tiap hari.
- **Layar tetap menyala.** Layar tidak tidur selama sesi fokus aktif.

## v2.3.0

Semua aksi tugas di satu tempat.

### Fitur baru

- **Lembar aksi tugas.** Tekan lama tugas untuk menyelesaikan, membintangi, menduplikat, membagikan, memindahkan ke besok, membuka, memilih beberapa, atau menghapusnya.

### Peningkatan

- **Multi-pilih dari lembar.** Tekan lama tidak lagi tiba-tiba mengubah seleksi; pilih Pilih saat kamu memang ingin itu.

## v2.2.0

Gesture dan transisi yang membuat aplikasi terasa native.

### Fitur baru

- **Aksi geser pada tugas.** Geser tugas ke kanan untuk menyelesaikannya, atau ke kiri untuk menghapus dengan konfirmasi. Keduanya memberi getaran haptic.
- **Transisi tab.** Berpindah tab memudarkan layar baru, tidak lagi melompat.

### Peningkatan

- **Geser lebih aman.** Aksi geser dimatikan saat multi-pilih aktif, jadi seleksi tetap dapat diprediksi.

## v2.1.0

Identitas yang lebih tajam, dibangun dari satu set ikon yang konsisten.

### Fitur baru

- **Set ikon milik tolist.** Semua ikon navigasi dan aksi kini berupa vektor pada satu grid 24dp dengan gaya garis yang sama, bukan simbol teks.

### Peningkatan

- **Header gradient mesh.** Header Hari ini melapisi cahaya radial lembut di atas gradien utama, di semua tema.
- **Empty state lebih baik.** Ilustrasi kartu berlapis menggantikan lingkaran polos.
- **Aksi konsisten.** Tab bar, header, menu Lainnya, kartu tugas dan aksi editor memakai bahasa visual yang sama.

## v1.11.0

Bagikan, duplikat dan temukan tugas lebih cepat.

### Fitur baru

- **Bagikan tugas.** Kirim tugas sebagai teks biasa (judul, catatan, tanggal, jam, subtugas) ke aplikasi apa pun.
- **Duplikat tugas.** Satu ketukan menyalin tugas beserta subtugas dan lampirannya.

### Peningkatan

- **Pencarian lebih pintar.** Pencarian kini juga mencocokkan judul subtugas, bukan hanya judul tugas dan catatan.

## v1.10.0

Pengenalan singkat saat pertama dibuka supaya pengguna baru tahu kemampuan tolist.

### Fitur baru

- **Onboarding.** Tiga halaman singkat saat pertama dibuka: satu daftar untuk hari ini, mengetik secara alami, dan privat secara bawaan, dengan tombol Lewati dan Lanjut.

### Peningkatan

- **Hanya sekali.** Pengenalan diingat dan tidak muncul lagi, serta menunggu di belakang kunci PIN jika dipasang.

## v1.9.0

Satu widget lagi dan jalan lebih cepat ke Hari ini dari layar utama.

### Fitur baru

- **Widget Berikutnya.** Lima tugas mendatang dengan tanggal dan jamnya.
- **Sematkan pintasan.** Tambahkan pintasan Hari ini ke layar utama dari Pengaturan dengan satu ketukan.

### Peningkatan

- **Tujuh jenis widget.** Hari ini, input cepat, jumlah tugas, minggu, bulan, inspirasi harian dan berikutnya.

## v1.8.0

Tangkap tugas dalam hitungan detik tanpa meninggalkan daftar.

### Fitur baru

- **Lembar tambah cepat.** Tombol tambah membuka lembar yang fokus: ketik secara alami, lihat apa yang dipahami tolist (tanggal, jam, kategori, prioritas, pengulangan) sebagai chip, lalu tambahkan dengan satu ketukan atau lompat ke editor lengkap dengan semua terisi.

### Peningkatan

- **Pencatatan harian lebih cepat.** Tanpa pindah layar saat mengetik, dan pratinjau hasil baca ikut diperbarui memakai pengaturan input pintar yang sama.

## v1.7.0

Polesan terakhir: daftar dan kalender lebih halus, target sentuh lebih besar, dan tema hitam pekat.

### Fitur baru

- **Hitam AMOLED.** Sakelar yang mengubah mode gelap menjadi latar hitam pekat, lebih nyaman di layar OLED dan hemat baterai.

### Peningkatan

- **Transisi kalender halus.** Ganti bulan atau hari memudarkan kisi dan daftar harian, tidak lagi melompat.
- **Animasi penempatan daftar.** Tugas bergeser mulus saat daftar berubah urutan setelah selesai atau ganti filter.
- **Target sentuh nyaman.** Lingkaran centang tampak sama, tapi area ketuknya kini 44dp.

## v1.6.0

Pembaruan visual dan gerak yang modern di seluruh aplikasi.

### Fitur baru

- **Header hero bergradien.** Hari ini dibuka dengan sapaan sesuai waktu dan ring progres harian yang beranimasi.
- **Navigasi bawah beranimasi.** Tab terpilih mendapat pil ber-pegas dan transisi warna, dengan getaran haptic ringan.
- **Ring progres fokus.** Timer fokus kini berupa ring gradien melingkar dengan sapuan beranimasi dan hitungan di tengahnya.
- **Splash beranimasi.** Splash singkat bermerek tolist yang membesar lalu memudar ke aplikasi.

### Peningkatan

- **Satu bahasa gerak.** Preset pegas dan tween bersama menjaga semua transisi konsisten, dan centang daftar muncul dengan pegas.
- **Kartu tugas didesain ulang.** Bar warna kategori, sudut lebih lembut, umpan balik tekan, elevasi dan perubahan warna beranimasi.
- **Chip beranimasi.** Filter terpilih memudar antar state, tidak lagi melompat.
- **Empty state yang hidup.** Ilustrasi kosong bernapas lembut, tidak diam.
- **Edge-to-edge yang benar.** Konten menghormati system bar di semua layar, termasuk editor dan layar kunci, dan predictive back diaktifkan.
- **Skala tipe dan bentuk.** Skala tipografi dan bentuk Material 3 yang disetel untuk rasa lebih native.

## v1.5.0

Buat aplikasi ini milikmu dengan tema yang kamu rancang sendiri.

### Fitur baru

- **Tema kustom.** Pilih nama, warna utama dan warna latar, lalu pakai seperti skin bawaan. Tersimpan di perangkat dan bertahan setelah restart.

### Peningkatan

- **Studio tema.** Layar Tema menampilkan tema kustommu di paling atas dengan pratinjau langsung.

## v1.4.0

Lampiran video, widget inspirasi harian, dan kendali atas apa yang dibaca Buat pintar.

### Fitur baru

- **Lampiran video.** Lampirkan video ke tugas dan putar di dalam aplikasi.
- **Widget inspirasi harian.** Kalimat pendek yang berganti setiap hari, dalam bahasa Inggris atau Indonesia, dengan tanggal hari ini.
- **Pengaturan input pintar.** Pilih tepat apa yang dibaca Buat pintar: tanggal, jam, @kategori, #prioritas atau kata berulang.

### Peningkatan

- **Enam jenis widget.** Hari ini, input cepat, jumlah tugas, minggu, bulan dan inspirasi harian.

## v1.3.0

Scan teks, widget bulan, suara alarm rekaman sendiri, dan cadangan lengkap.

### Fitur baru

- **Scan pintar.** Foto atau pilih gambar, baca teksnya di perangkat, edit, lalu kirim langsung ke Buat pintar.
- **Widget bulan.** Kisi sebulan penuh dengan titik di setiap hari yang punya tugas, dan hari ini disorot.
- **Rekam suara alarm.** Rekam suara dengan mikrofon dan pakai sebagai nada dering alarm.
- **Cadangan lengkap.** Cadangan kini berupa file ZIP berisi data JSON dan semua file lampiran, jadi pemulihan juga mengembalikan foto dan audio.

### Peningkatan

- **Lima jenis widget.** Hari ini, input cepat, jumlah tugas, minggu dan bulan.
- **Pemulihan lebih aman.** Entri ZIP divalidasi, dan batas ukuran melindungi dari file raksasa atau rusak.

## v1.2.0

Pengelolaan media lebih kaya, galeri, review akhir hari, dan warna aksen kustom.

### Fitur baru

- **Banyak lampiran.** Satu tugas kini bisa menyimpan beberapa foto dan klip audio, di tabel khusus dengan migrasi database dari v1.
- **Potong foto.** Pilih foto, lalu potong dengan preset bebas, 1:1, 4:3 atau 16:9 sebelum dilampirkan.
- **Galeri.** Semua foto yang dilampirkan ke tugas dalam satu kisi, dengan penampil layar penuh.
- **Review hari ini.** Lihat apa yang selesai, masih dikerjakan dan terlewat, lalu pindahkan yang belum selesai ke besok dengan satu ketukan.
- **Warna aksen kustom.** Ganti warna utama tema dengan salah satu dari delapan warna palet.

### Peningkatan

- **Penyimpanan lebih bersih.** File lampiran dihapus saat tugas, lampirannya, atau semua data dihapus.
- **Lampiran di cadangan.** File cadangan kini membawa metadata lampiran, dan hanya file yang masih ada yang dipulihkan.

## v1.1.0

Dua widget tambahan dan peningkatan privasi untuk kunci PIN.

### Fitur baru

- **Widget jumlah tugas.** Menampilkan tugas terbuka hari ini plus jumlah yang terlewat.
- **Widget minggu.** Menampilkan minggu ini dengan jumlah tugas per hari, termasuk tugas berulang.
- **Pratinjau tersembunyi saat terkunci.** Screenshot dan pratinjau app switcher diblokir, dan notifikasi menyembunyikan isinya, selama PIN aktif.

### Peningkatan

- **Empat jenis widget.** Hari ini, input cepat, jumlah tugas dan minggu, semuanya diperbarui saat tugas berubah.

## v1.0.1

Bahasa kini bisa diganti di dalam aplikasi, dan proyek punya logo sendiri.

### Fitur baru

- **Bahasa di dalam aplikasi.** Pilih Sistem, English atau Bahasa Indonesia di Pengaturan. Pilihan diingat dan langsung diterapkan.
- **Logo asli.** Mark checklist untuk header README.

### Peningkatan

- **Dokumen bahasa lebih jelas.** README kini menjelaskan bahwa widget dan notifikasi mengikuti bahasa perangkat.

## v1.0.0

Rilis pertama: daftar tugas sepenuhnya offline dengan kebiasaan, sesi fokus, catatan, templat dan widget, semua fitur gratis.

### Fitur baru

- **Tugas.** Buat, ubah, bintangi, selesaikan dan hapus tugas dengan catatan, subtugas, kategori, prioritas, tanggal, jam, tenggat, pengulangan, pengingat dan lampiran foto atau audio.
- **Pengulangan khusus.** Harian, mingguan, bulanan, tahunan atau kombinasi hari apa pun, dengan interval.
- **Hari ini dan segmen.** Daftar Hari ini, Mendatang, Selesai, Berbintang dan per kategori, plus pencarian dan aksi massal multi-pilih.
- **Kalender bulanan.** Setiap kemunculan tugas berulang muncul di kisi hari.
- **Buat pintar.** Pembacaan bahasa alami Inggris dan Indonesia dengan pratinjau sebelum disimpan.
- **Kebiasaan.** Kisi hari mingguan, rangkaian hari dan target mingguan.
- **Timer fokus.** Preset, jeda dan lanjut, nada ambiens, riwayat tersimpan meski aplikasi ditutup.
- **Catatan, templat dan Hari sempurna.** Catatan berwarna yang bisa disematkan, templat tugas yang dipakai ulang, dan rutinitas pagi serta malam.
- **Widget dan pintasan.** Widget Hari ini dan input cepat plus pintasan launcher.
- **Pengingat.** Alarm eksak saat diizinkan, aksi tunda dan selesai, penjadwalan ulang setelah restart, pengiriman pengingat terlewat, suara khusus dan durasi tunda.
- **Tema.** Delapan skin terang dan gelap, atau ikuti sistem.
- **Kunci PIN.** Kunci opsional 4 sampai 6 digit dengan hash PBKDF2, jeda setelah salah dan jalur reset yang dikonfirmasi.
- **Cadangan dan pulihkan.** Satu file JSON tervalidasi untuk semua data.
- **Sinkron kalender opsional.** Tugas berjam bisa ditulis ke kalender perangkat.
- **UI Inggris dan Indonesia.**

### Peningkatan

- **Privat sejak desain.** Tanpa izin internet, akun, iklan, analitik, atau pembayaran.
- **Lokal dulu.** Database Room, pengaturan DataStore, serta state widget dan pengingat disimpan di perangkat.

### Perbaikan bug

- Belum ada yang perlu diperbaiki, ini rilis pertama.
