# NyamSiim

> COPYCAT of JAAMSIM

JaamSim yang dipersonalkan untuk **Debian**, pemakaian pribadi, target desktop.

NyamSiim adalah fork dari [JaamSim](https://github.com/jaamsim/jaamsim) —
simulasi *discrete-event* berbasis Java dengan UI drag-and-drop dan grafis 3D
interaktif. Source upstream di-vendor apa adanya di repo ini (bukan submodule);
rincian versi, lisensi, dan apa saja yang dibuang ada di [`UPSTREAM.md`](UPSTREAM.md).

**Status:** Fase 0 (fork + vendor + bersihkan artefak non-Linux), Fase 1
(penyesuaian desktop Linux), dan Fase 2 (hapus lapisan koreksi OS `OSFix`) selesai.
Arsitektur windowing (Control Panel + 7 tool window terpisah + N View) **belum diubah**;
yang sudah dipangkas baru lapisan koreksi border OS. Rencana single-window bertab ada di
[`docs/jaamsim-ui-windowing-map.md`](docs/jaamsim-ui-windowing-map.md).

---

## Prasyarat build di Debian

```sh
sudo apt install default-jdk ant
```

Cukup JDK 17. `build.xml` mengkompilasi `src/main/java` dengan `release="17"`,
dan `src/main/java25` dengan `release="25"` — bagian yang kedua **dilewati
otomatis** bila JDK yang dipakai lebih tua dari 25 (kondisi `skip.java25` di
`build.xml`). Jar tetap multi-release, hanya tanpa kelas khusus Java 25.

Untuk desktop: GTK look and feel butuh `libgtk-3-0`, yang sudah ada di Debian
dengan lingkungan grafis.

## Build

```sh
ant jar          # -> build/jars/NyamSiim2026-09.jar (fat jar, natives Linux di dalamnya)
ant rebuild      # clean + jar; WAJIB setelah git pull yang mengubah signature/superclass
```

`ant jar` **selalu mengompilasi ulang dari nol** (`build/classes` dikosongkan dulu).
Ini disengaja: `<javac>` Ant hanya membandingkan timestamp sumber vs `.class`, jadi
build inkremental bisa meninggalkan class basi yang gagal saat verifikasi JVM
(`VerifyError`) — lihat `docs/nyamsiim-changes.md` bagian *Build kedua*. Untuk
iterasi cepat saat hanya isi method yang berubah:

```sh
ant jar -Dincremental=true
```

Target lain: `clean`, `compile`, `compile-main`, `compile-java25`,
`notice-java25-skipped`, `clean-classes`, `clean-testclasses`,
`notice-incremental`, `compile-test`, `compile-test-fast`, `test`,
`test-fast`, `jar` (default), `run`, `rebuild`.

`build/jars/NyamSiim2026-09-bare.jar` juga dihasilkan; varian itu **tidak**
memuat natives JOGL dan hanya berguna bila `jogl-all.jar` + `gluegen-rt.jar`
disediakan lewat `Class-Path`.

## Jalankan

```sh
ant run                       # build lalu jalankan
./nyamsiim                    # launcher, mencari jar di build/jars atau lokasi terpasang
./nyamsiim model.cfg          # buka model langsung
java -jar build/jars/NyamSiim2026-09.jar
```

Argumen yang dikenali (diwarisi dari JaamSim, `GUIFrame.java` `main`):
`-b`/`-batch`, `-s`/`-script`, `-m`/`-minimize`, `-headless`, `-quiet`,
`-sg`/`-safegraphics`, `-og`/`-optionalgraphics`. Argumen tanpa tanda hubung
diperlakukan sebagai file konfigurasi `.cfg`.

## Pasang sebagai aplikasi desktop

```sh
ant jar
packaging/install.sh          # pasang ke $HOME/.local, tanpa root
```

Yang dipasang: jar ke `~/.local/share/nyamsiim/`, launcher ke
`~/.local/bin/nyamsiim`, entry menu ke `~/.local/share/applications/`, ikon ke
`~/.local/share/icons/hicolor/128x128/apps/`. Pastikan `~/.local/bin` ada di
`PATH`. Untuk pemasangan sistem: `sudo PREFIX=/usr/local packaging/install.sh`.

Setelah itu NyamSiim muncul di menu aplikasi (`Exec` diarahkan langsung ke
binary terpasang) dan menerima argumen file `.cfg`.

## Opsi khusus NyamSiim

### Look and feel

Default NyamSiim di Linux adalah **GTK**, bukan Metal seperti JaamSim upstream
(upstream memakai `getCrossPlatformLookAndFeelClassName()` di semua OS selain
Windows). Pilih lewat system property `nyamsiim.laf`:

| Nilai | Efek |
|---|---|
| `gtk` (default) | `com.sun.java.swing.plaf.gtk.GTKLookAndFeel` |
| `system` | look and feel sistem menurut JVM |
| `metal` | cross-platform — **sama dengan perilaku upstream** |
| nama class lengkap | class itu |

```sh
java -Dnyamsiim.laf=metal -jar build/jars/NyamSiim2026-09.jar
# atau lewat launcher:
NYAMSIM_JAVA_OPTS="-Dnyamsiim.laf=metal" ./nyamsiim
```

Look and feel yang aktif dicatat ke log saat startup. Bila GTK menimbulkan
artefak pada canvas 3D, kembali ke `metal` — tidak perlu mengubah kode.

Variabel lingkungan launcher: `NYAMSIM_JAR` (path jar eksplisit),
`NYAMSIM_JAVA_OPTS` (opsi JVM tambahan), `JAVA` (binary java).

### Preferensi dan folder default

JaamSim upstream menyimpan "folder terakhir yang dipakai" lewat
`java.util.prefs` (di Linux berakhir di `~/.java/.userPrefs/`) dan, bila belum
ada nilai, jatuh ke direktori kerja saat proses dijalankan — yang di bawah
launcher `.desktop` biasanya `/` atau `$HOME`, sehingga dialog Open/Save
terbuka di tempat yang tidak berguna.

NyamSiim menyimpannya di **`~/.config/nyamsiim/preferences.properties`**
(mengikuti `$XDG_CONFIG_HOME`), tetap membaca nilai lama di `java.util.prefs`
sebagai fallback agar preferensi lama tidak hilang, dan memakai
**`$XDG_DOCUMENTS_DIR`** (env var atau `~/.config/user-dirs.dirs`) →
`~/Documents` → `$HOME` sebagai fallback folder.
Implementasinya: `src/main/java/com/jaamsim/basicsim/NyamSiimPrefs.java`.

## Test

```sh
ant test                              # build jar + jalankan seluruh suite test
ant test-fast -Dincremental=true      # iterasi cepat tanpa mempaket ulang fat JAR
```

63 file test (`62` dari upstream termasuk `Test0001.cfg` +
`TestNyamSiimPrefs.java` untuk preferensi XDG). **Tidak ada test untuk
lapisan UI** — 0 file test menyentuh `ui`/`render`/`controllers`. Membuat
harness UI adalah prasyarat Fase 3; lihat `docs/jaamsim-ui-windowing-map.md`
Bagian 13.5.

## Struktur repo

```
src/main/java/       548 file .java  - source JaamSim (paket com.jaamsim.*)
src/main/java25/     1 file          - EventManager khusus Java 25 (multi-release)
src/main/resources/  620 file        - palette .inc, contoh .cfg, gambar, bentuk 3D, help
src/test/java/       62 file         - test upstream
jar/                 7 jar           - JOGL/GlueGen + natives Linux + JUnit console
build.xml                            - build Ant (sudah disesuaikan NyamSiim)
nyamsiim                             - launcher shell
packaging/                           - .desktop, ikon, install.sh
docs/                                - analisis arsitektur & catatan perubahan
```

## Dokumentasi

| Dokumen | Isi |
|---|---|
| [`docs/jaamsim-ui-windowing-map.md`](docs/jaamsim-ui-windowing-map.md) | Peta arsitektur UI/windowing JaamSim: inventaris class pembuat window, alur show/hide/posisi/shutdown, 13 kontrak kopling, 2 opsi single-window + risiko, analisis improve-vs-rebuild, keputusan final NyamSiim. Semua klaim pakai `file:baris`. |
| [`docs/nyamsiim-changes.md`](docs/nyamsiim-changes.md) | Daftar lengkap perubahan NyamSiim terhadap upstream. Wajib diperbarui tiap perubahan — cherry-pick dari upstream bergantung pada dokumen ini. |
| [`UPSTREAM.md`](UPSTREAM.md) | Provenance: commit dasar, rilis, lisensi, apa yang dibuang, cara menyambung lagi ke upstream. |
| [`docs/jaamsim-upstream-README.md`](docs/jaamsim-upstream-README.md) | README JaamSim asli (dipertahankan untuk atribusi). |

## Status verifikasi build

Build pertama sudah dijalankan di Debian (JDK Debian, `javac release="17"`):

- **Kompilasi Java lolos** — 550 file (549 dari upstream + `NyamSiimPrefs.java`),
  termasuk seluruh perubahan Fase 1: blok look and feel di `GUIFrame.java`,
  `selectLookAndFeelClass()`, `NyamSiimPrefs.java`, dan delegasi dua method
  `JaamSimModel`. Deteksi `skip.java25` juga terbukti bekerja.
- Satu bug sintaks Ant ditemukan dan sudah diperbaiki: atribut `if`/`unless`
  pernah dipakai pada `<echo>` dan `<javac>`, padahal Ant hanya mendukungnya
  pada `<target>` (`build.xml:84: echo doesn't support the "if" attribute`).
  Pemilihan bersyarat kini dilakukan di level target.

**Build kedua (setelah Fase 2) sudah dijalankan di Debian dan hasilnya lebih jauh:**
`ant jar` **selesai** dan `ant run` **benar-benar menjalankan aplikasi** — JVM fork,
`GUIFrame` termuat, dan **look and feel GTK terbukti aktif** (peringatan
`Gtk-WARNING ... 'overflow' is not a valid property name` datang dari parser CSS
tema Debian: `overflow` properti GTK 4 yang dibaca lewat GTK 3 — kosmetik, bukan
bug NyamSiim, dan justru bukti D1 bekerja).

Aplikasi lalu mati dengan `java.lang.VerifyError: Bad type on operand stack …
'com/jaamsim/ui/EntityPallet' is not assignable to 'com/jaamsim/ui/OSFixJFrame'`.
**Ini bukan bug kode Fase 2, melainkan class basi:** `<javac>` Ant hanya
mengkompilasi ulang file yang *timestamp*-nya berubah, jadi `EntityPallet.class`
masih memakai signature lama `getSizePosAdapter(OSFixJFrame, …)` sementara
`FrameBox.class` yang baru sudah `extends JFrame`. `OSFixJFrame.class` juga masih
tertinggal di `build/classes` karena Ant tidak menghapus `.class` yang sumbernya
sudah dihapus.

Sudah diperbaiki permanen di `build.xml`: `ant jar` kini **selalu** mengosongkan
`build/classes` (dan `build/testclasses`) sebelum javac, sehingga campuran class
lama/baru mustahil terjadi. Build cepat tetap ada lewat `ant jar
-Dincremental=true`, dan `ant rebuild` = `clean` + `jar`.

**Yang perlu Anda jalankan sekarang:** `git pull && ant rebuild && ant run`.

Yang belum terverifikasi: Control Panel utuh secara visual pada runtime GTK
(di luar lingkungan headless/CLI); unit test `ant test` / `ant test-fast`
sudah terverifikasi lulus **195/195** (`Failures: 0, Errors: 0, Skipped: 0`).
Rincian: `docs/nyamsiim-changes.md` bagian *Status verifikasi build* dan Fase 2.

## Lisensi

Apache License 2.0 — lihat [`LICENSE`](LICENSE). Header lisensi di setiap file
source tidak diubah. NyamSiim menambahkan `src/main/java/com/jaamsim/basicsim/NyamSiimPrefs.java`
dengan atribusi ke JaamSim/Ausenco Engineering Canada Inc.

JaamSim adalah merek/karya pemiliknya masing-masing; NyamSiim adalah fork
pribadi dan tidak berafiliasi dengan proyek JaamSim.
