# Perubahan NyamSiim terhadap JaamSim upstream

Basis: commit `0165d597b3503d8997f56d3ad74cb511a7cd9aac` (rilis `v2026-09`).
Lihat [`UPSTREAM.md`](../UPSTREAM.md) untuk provenance lengkap.

Dokumen ini adalah daftar lengkap dan satu-satunya. Setiap perubahan NyamSiim
terhadap upstream wajib dicatat di sini, karena tidak ada lagi remote upstream
yang bisa di-`diff` secara otomatis dan cherry-pick akan mengandalkan daftar ini.

**Status: Fase 0 dan Fase 1 selesai** (lihat
[`jaamsim-ui-windowing-map.md`](jaamsim-ui-windowing-map.md) Bagian 13.4).
Belum ada perubahan pada arsitektur windowing — itu Fase 2 dan seterusnya.

Ringkasan: **3 file Java diubah (`GUIFrame`, `JaamSimModel`, `NyamSiimPrefs`),
1 file Java baru (`NyamSiimPrefs`), 2 file test diubah/ditambah (`AllTests`,
`TestNyamSiimPrefs`), `build.xml` diubah, 12 file binary/artefak dihapus,
6+ file kemasan & dokumentasi ditambah.**

---

## Fase 0 — fork, vendor, dan bersihkan artefak non-Linux

### F0.1 Source di-vendor apa adanya

`src/` disalin utuh dari upstream (549 file `.java` di `src/main/java`, 1 di
`src/main/java25`, 62 di `src/test`, 620 file resource). Tidak ada source Java
yang dibuang. `LICENSE` (Apache 2.0) dipertahankan; header lisensi di setiap
file tidak disentuh.

### F0.2 `jar/` — hanya natives Linux

Dipertahankan (7 file):

| File | Ukuran | Fungsi |
|---|---|---|
| `jogl-all.jar` | 3,8 MB | JOGL 2 (OpenGL binding) |
| `gluegen-rt.jar` | 0,4 MB | runtime GlueGen |
| `jogl-all-natives-linux-amd64.jar` | 0,3 MB | natives x86-64 |
| `gluegen-rt-natives-linux-amd64.jar` | <0,1 MB | natives x86-64 |
| `jogl-all-natives-linux-aarch64.jar` | 0,3 MB | natives ARM 64-bit |
| `gluegen-rt-natives-linux-aarch64.jar` | <0,1 MB | natives ARM 64-bit |
| `junit-platform-console-standalone-6.1.2.jar` | 2,9 MB | dipakai target `test` |

Dihapus (6 file): semua natives `windows-amd64`, `macosx-universal`,
`freebsd-amd64`, dan `linux-armv6hf` (ARM 32-bit).

### F0.3 `make/` dihapus seluruhnya

`make/JS64.exe4j` (konfigurasi exe4j, pembuat `.exe` Windows) dan
`make/JaamSim-48px.ico` tidak dipakai lagi.

### F0.4 `build.xml` — 171 → 156 → 182 → 219 baris

| Perubahan | Detail |
|---|---|
| `<project name>` | `jaamsim` → `nyamsiim` |
| `exe_prefix` | `JaamSim` → `NyamSiim`, sehingga artefak menjadi `build/jars/NyamSiim2026-09.jar` dan `NyamSiim2026-09-bare.jar` |
| properti `make.dir` | dihapus (hanya dipakai target `exe`) |
| 8 baris `zipfileset` | dihapus (merujuk natives non-Linux yang sudah dibuang) |
| target `exe` (15 baris) | dihapus (memanggil `exe4jc`, Windows-only) |
| target `run` | **baru** — menjalankan hasil build langsung: `ant run` |
| kompilasi `src/main/java25` | **baru** — target `compile` dipecah jadi `compile-main` + `compile-java25` (`unless="skip.java25"`) + `notice-java25-skipped` (`if="skip.java25"`), dengan `compile` `depends` pada ketiganya. Properti `skip.java25` diset oleh `<condition>`/`<matches>` terhadap `${ant.java.version}`. Tanpa ini `ant jar` **gagal** di Debian karena `release="25"` menuntut JDK 25+ sedangkan JDK Debian umumnya 17/21 |
| `ver.major` / `ver.minor` | **tidak diubah** (`2026` / `09`) — sengaja, agar versi tetap menunjukkan basis upstream |
| `Main-Class`, `release="17"`, `release="25"`, multi-release manifest | **tidak diubah** |

| target `rebuild` | **baru** — `clean` + `jar`; wajib setelah pull yang mengubah signature/superclass atau menghapus file sumber |
| `clean-classes`, `clean-testclasses`, `notice-incremental` | **baru** — lihat *Build kedua* di bawah: `compile-main`/`compile-test` kini **selalu** mengosongkan output lebih dulu (default aman), kecuali `-Dincremental=true` |

Target yang tersedia sekarang: `clean`, `compile`, `compile-main`,
`compile-java25`, `notice-java25-skipped`, `clean-classes`, `clean-testclasses`,
`notice-incremental`, `compile-test`, `compile-test-fast`, `test`,
`test-fast`, `jar` (default), `run`, `rebuild`.

### F0.5 File baru non-source

`.gitignore`, `UPSTREAM.md`, `README.md` (mengganti README satu baris),
`nyamsiim` (launcher), `packaging/nyamsiim.desktop`, `packaging/install.sh`,
`packaging/nyamsiim.png` (salinan `resources/images/icon-128.png`),
`docs/jaamsim-upstream-README.md` (README upstream, dipertahankan untuk
atribusi), `docs/nyamsiim-changes.md` (file ini).

---

## Fase 1 — penyesuaian desktop Linux

### F1.1 (D1) Look and feel native di Debian

**File:** `src/main/java/com/jaamsim/ui/GUIFrame.java`
**Baris:** konstanta `:306-307`, blok static `:309-336`, method baru
`selectLookAndFeelClass()` `:354-372`. File bertambah 5781 → 5821 baris.

Perilaku upstream (`GUIFrame.java:299-316` pada basis commit):

```java
if (OSFix.isWindows())
    UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
else
    UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
```

Jadi di Linux JaamSim selalu memakai **Metal** (cross-platform), bukan GTK.

Perilaku NyamSiim: look and feel dipilih lewat system property `nyamsiim.laf`,
default `gtk`:

| Nilai `-Dnyamsiim.laf=` | Class yang dipakai |
|---|---|
| `gtk` (default) | `com.sun.java.swing.plaf.gtk.GTKLookAndFeel` |
| `system` | `UIManager.getSystemLookAndFeelClassName()` |
| `metal` | `UIManager.getCrossPlatformLookAndFeelClassName()` (= perilaku upstream) |
| nama class lengkap | class itu |

Bila class yang diminta tidak tersedia, jatuh ke Metal dan mencatat
`Look and feel '<class>' is not available, using Metal instead` ke log.

Dua perubahan perilaku lain yang disengaja:

1. **Penyesuaian font HiDPI dipindah ke `try` sendiri.** Sebelumnya satu `try`
   membungkus pemilihan L&F *dan* penyesuaian `TextArea.font`, sehingga
   kegagalan L&F membuat penyesuaian font terlewat. Sekarang kegagalan L&F
   tidak mempengaruhi blok font (`:325-336`).
2. L&F yang aktif dicatat ke log (`:313`) supaya mudah didiagnosis.

**Escape hatch:** bila GTK menimbulkan masalah tampilan (misalnya artefak pada
canvas 3D heavyweight), jalankan dengan `-Dnyamsiim.laf=metal` untuk kembali
persis ke perilaku upstream. Launcher `nyamsiim` meneruskan
`NYAMSIM_JAVA_OPTS`, jadi cukup:

```sh
NYAMSIM_JAVA_OPTS="-Dnyamsiim.laf=metal" nyamsiim
```

**Catatan risiko:** perubahan ini **sudah lolos kompilasi** di mesin Debian
(bagian *Status verifikasi build*) tetapi **belum diuji secara visual**. Alasan
pemeriksaan `OSFix.isWindows()` ada di upstream mungkin justru pengalaman buruk
dengan GTK L&F; perhatikan FIXME HiDPI tepat di bawahnya. Karena itu default bisa
dikembalikan dengan satu flag tanpa mengubah kode. (Pemeriksaan itu sendiri sudah
hilang bersama `OSFix` di Fase 2.)

### F1.2 (D2/D3) Preferensi XDG + fallback folder yang waras

**File baru:** `src/main/java/com/jaamsim/basicsim/NyamSiimPrefs.java` (221 baris)
**File diubah:** `src/main/java/com/jaamsim/basicsim/JaamSimModel.java`
(1955 → 1948 baris): `getPreferenceFolder` `:1331-1333`,
`setPreferenceFolder` `:1335-1337`, komentar `:1327-1330`, dan
`import java.util.prefs.Preferences;` (dulu `:31`) dihapus karena tidak dipakai
lagi di file itu.

Masalah pada upstream:

| # | Perilaku upstream | Bukti | Akibat di Debian |
|---|---|---|---|
| D2 | Preferensi lewat `java.util.prefs` node `com.jaamsim.ui.GUIFrame` | `JaamSimModel.java:1329`, `:1342` | Di Linux menulis ke `~/.java/.userPrefs/` (XML tersembunyi), di luar konvensi XDG, sulit di-backup/diedit |
| D3 | Fallback terakhir `new File(".").getAbsolutePath()` | `JaamSimModel.java:1338` | Saat diluncurkan dari `.desktop`, cwd sering `/` atau `$HOME` → dialog Open/Save nyasar |

Solusi NyamSiim:

- Preferensi disimpan sebagai file properties di **`$XDG_CONFIG_HOME/nyamsiim/preferences.properties`**
  (default `~/.config/nyamsiim/preferences.properties`).
- Nilai lama di node `java.util.prefs` **tetap dibaca sebagai fallback satu
  arah**, jadi preferensi yang sudah ada tidak hilang setelah upgrade. Nilai
  baru hanya ditulis ke file XDG.
- Fallback terakhir = **`$XDG_DOCUMENTS_DIR`**, lalu `~/Documents` bila ada,
  lalu `$HOME` — bukan direktori kerja.
- Nilai yang tersimpan tetapi foldernya sudah tidak ada dianggap tidak berlaku
  (`isUsableDirectory`), sehingga tidak ada dialog yang membuka path mati.

Signature `JaamSimModel.getPreferenceFolder(String)` dan
`setPreferenceFolder(String,String)` **tidak berubah**, jadi 12 call site tidak
disentuh sama sekali: `JaamSimModel.java:1324`,
`ui/GUIFrame.java:5254` (`getConfigFolder`) dan `:5258`,
`ui/DisplayEntityFactory.java:62`, `:80`, `:93`, `:112`,
`ui/GraphicBox.java:157`, `:181`.

**Catatan risiko:** class baru ini **sudah lolos kompilasi** dengan
`javac release="17"` di mesin Debian (bagian *Status verifikasi build*); perilakunya
saat runtime belum diuji.
Karena ditulis di sandbox tanpa JDK, API-nya sengaja dibatasi pada yang sudah
terbukti ada di codebase (`java.io.File`, `FileInputStream`/`FileOutputStream`
dengan try-with-resources seperti di `GLTF/GLTFReader.java:837` dan
`controllers/VideoRecorder.java:158`, `java.util.prefs.Preferences`, dan
`Log.format`/`Log.logLine` dari paket yang sama).

---

## Fase 2 — hapus lapisan koreksi OS (`OSFix` + `OSFixJFrame`)

Di Linux `OSFix` selalu bernilai `(0,0,0,0)` — cabang `case "Windows 10"` /
`case "Windows 11"` di `ui/OSFix.java:28-37` (penomoran upstream) tidak pernah
kena — sehingga seluruh lapisan ini no-op di Debian. Menghapusnya **sebelum**
refactor windowing berarti rantai geometri tiga lapis (Bagian 5 dokumen peta)
menyusut jadi dua lapis, dan risiko A8 (HiDPI/`OSFix` ganda merusak layout tab)
hilang seluruhnya.

Setelah Fase 1, `OSFix.isWindows()` sudah tidak punya call site (satu-satunya,
`GUIFrame.java:301` upstream, diganti pemilihan look and feel `-Dnyamsiim.laf`),
jadi penghapusan ini tidak menyisakan satu pun cabang platform.

### File dihapus

| File | Baris | Isi |
|---|---|---|
| `src/main/java/com/jaamsim/ui/OSFix.java` | 59 | konstanta offset per OS (`x`, `y`, `width`, `height`), `isWindows()`, `get()` |
| `src/main/java/com/jaamsim/ui/OSFixJFrame.java` | 61 | `extends JFrame` + 4 override `synchronized`: `setLocation(int,int)`, `getLocation()`, `setSize(int,int)`, `getSize()` |

`src/main/java` menyusut 549 → **548** file (−2 dihapus, +1 `NyamSiimPrefs.java`
dari Fase 1). Total `.java` di `src/` sekarang **610**.

### `ui/FrameBox.java` — 218 → 219 baris

| Situs | Sebelum | Sesudah |
|---|---|---|
| import | — | `import javax.swing.JFrame;` **baru** (`:30`, urutan alfabetis sebelum `JTable`) |
| `:44` → `:45` | `public class FrameBox extends OSFixJFrame {` | `public class FrameBox extends JFrame {` |
| `:108` → `:109` | `getSizePosAdapter(OSFixJFrame frame, …)` | `getSizePosAdapter(JFrame frame, …)` |
| `:116` → `:117` | `final OSFixJFrame tool;` | `final JFrame tool;` |
| `:120` → `:121` | `SizePosAdapter(OSFixJFrame frame, …)` | `SizePosAdapter(JFrame frame, …)` |

Ketujuh subclass (`EditBox`, `EntityPallet`, `EventViewer`, `LogBox`,
`ObjectSelector`, `OutputBox`, `PropertyBox`) memanggil `super("…")` dengan satu
`String`, yang cocok dengan `JFrame(String)` — **tidak ada satu pun subclass yang
perlu diubah**. Pemanggil `getSizePosAdapter(this, …)` juga tetap valid karena
`FrameBox` kini `JFrame`. `setType(Type.UTILITY)` dan `setAutoRequestFocus(false)`
di ctor tetap sah: `Type` diwarisi lewat `JFrame → Frame → Window`.

### `ui/GUIFrame.java` — tetap 5821 baris (4 baris kode dihapus, 4 baris komentar ditambah)

| Situs (baris NyamSiim) | Sebelum | Sesudah |
|---|---|---|
| `:166` | `extends OSFixJFrame implements GUIListener` | `extends JFrame implements GUIListener` (import `javax.swing.JFrame` sudah ada di `:79`) |
| `:391-392` | komentar `// Adjust the window location for the correction in OSFix` | komentar yang menjelaskan `setLocation(0, 0)` sebagai titik acuan `windowOffset` |
| `:516-519` `getPreferredSize()` | `new Dimension(winDefs.DEFAULT_GUI_WIDTH + fix.width, super.getPreferredSize().height)` | `new Dimension(winDefs.DEFAULT_GUI_WIDTH, super.getPreferredSize().height)` |
| `:531` `createInstance()` | `instance.getLocation();  // use the OSFixJFrame method` | komentar di ujung baris dibuang |
| `:4172-4190` `getWindowPosSize(View)` | `ret.set(0, pt.x + fix.x)`, `ret.set(1, pt.y + fix.y)`, `ret.addAt(fix.width, 2)`, `ret.addAt(fix.height, 3)` | `ret.set(0, pt.x)`, `ret.set(1, pt.y)`; dua `addAt` dihapus |
| `:4193-4200` `setWindowPosSize(…)` | `getRelativeLocation(x - fix.x, y - fix.y)` → `v.setWindowPosSize(pt.x, pt.y, width - fix.width, height - fix.height)` | `getRelativeLocation(x, y)` → `v.setWindowPosSize(pt.x, pt.y, width, height)` |

`IntegerVector.addAt(value, index)` = `set(index, get(index) + value)`
(`datatypes/IntegerVector.java:147-149`), jadi dengan `value = 0` kedua baris
`addAt` itu memang no-op — penghapusannya tidak mengubah nilai apa pun di Linux.

### Perbedaan perilaku

| Platform | Efek |
|---|---|
| **Linux/Debian** | **Tidak ada perubahan.** Semua aritmetika yang dihapus adalah identitas, jadi posisi dan ukuran Control Panel, tool window, maupun View identik dengan sebelumnya. |
| Windows 10/11 | Window meleset sebesar koreksi drop-shadow `(-7, 0, +15, +8)` px. **Diterima secara sadar** — NyamSiim hanya menargetkan Debian (Bagian 13.1 dokumen peta). |
| Semua platform | 4 override `synchronized` di `OSFixJFrame` hilang; `setLocation`/`getLocation`/`setSize`/`getSize` kini memakai implementasi `java.awt.Component` biasa. Pemanggilnya kode Swing yang semestinya berjalan di EDT, jadi tidak ada perubahan yang diharapkan — tetapi ini satu-satunya perbedaan semantik non-geometri dari Fase 2, dan relevan untuk Fase 3 (kepemilikan thread). |

Yang **tidak** tersentuh: `windowOffset` + `getRelativeLocation`/`getGlobalLocation`
(lapisan 2) dan `WindowDefaults` (lapisan 3) tetap ada; `RenderWindow` masih
memakai `java.awt.Frame` biasa (memang tidak pernah lewat `OSFixJFrame`); seluruh
arsitektur windowing lain tidak berubah.

### Verifikasi Fase 2 (sandbox, tanpa JDK)

| Pemeriksaan | Hasil |
|---|---|
| Parse seluruh `.java` | **610/610 lolos** (612 − 2 file dihapus) |
| `grep -rn "OSFix"` di `src/`, `build.xml`, `packaging/`, `nyamsiim` | hanya 2 komentar penjelas; **nol rujukan kode** |
| Identifier `fix` / `isWindows` yatim di file yang diubah | tidak ada |
| Import yatim di `GUIFrame.java` dan `FrameBox.java` (skrip pemindai import vs pemakaian) | tidak ada |
| Kompatibilitas ctor: `super()` di `GUIFrame`, `super("…")` di 7 subclass | cocok dengan `JFrame()` / `JFrame(String)` |
| `OSFixJFrame` sebagai tipe variabel/parameter di tempat lain | tidak ada |
| `OSFixJFrame` punya method yang tidak ada di `JFrame`? | tidak — hanya 4 override |

**Belum dikompilasi.** Jalankan `ant jar` di Debian; perubahan Fase 2 murni
mekanis (tipe superclass + penghapusan aritmetika nol) sehingga risiko
kompilasinya rendah, tetapi tetap wajib diverifikasi.

---

## Yang **tidak** diubah (penting untuk cherry-pick)

- Nama paket tetap `com.jaamsim.*` dan `Main-Class` tetap
  `com.jaamsim.ui.GUIFrame`. Branding NyamSiim hanya di level artefak build.
- **Perubahan windowing sejauh ini hanya penghapusan `OSFix`/`OSFixJFrame`**
  (Fase 2). `RenderWindow`, `Renderer`, `RenderManager`, dan `CameraControl`
  masih identik dengan upstream; `FrameBox` hanya berubah tipe superclass dan
  tipe parameternya. Mekanisme keyword (`ShowXxx`, `XxxPos`/`XxxSize`,
  `ShowWindow`, `WindowPosition`/`WindowSize`) belum disentuh sama sekali —
  itu Fase 3+.
- `src/main/resources/resources/inputs/default.cfg` (yang menyetel
  `ShowModelBuilder` `:17`, `ShowObjectSelector` `:18`, `ShowInputEditor` `:19`,
  `ShowOutputViewer` `:20`, `ShowPropertyViewer` `:21`, `ShowLogViewer` `:22`,
  `View1 ShowWindow` `:39`) **tidak diubah** — ini titik kustomisasi termurah
  untuk Fase 7 dan sengaja dibiarkan utuh sekarang.
- `autoload.cfg` dan 93 file contoh `.cfg` **tidak dipangkas** (item D5/D6).
  Pemangkasan palette berisiko merusak `default.cfg` dan contoh yang
  me-`Include`-nya, dan butuh keputusan tentang palette apa yang benar-benar
  dipakai. Ditunda.
- `src/test` dipertahankan utuh (62 file).

---

## Status verifikasi build

`ant jar` sudah dijalankan di mesin Debian — hasilnya di bagian *Build pertama di mesin Debian* di bawah:
kompilasi Java lolos, satu bug sintaks Ant ditemukan dan diperbaiki.

Sandbox tempat Fase 0+1 ditulis tidak memiliki JDK, Ant, maupun display, jadi
semua pemeriksaan berikut dilakukan **sebelum** build nyata itu dan tetap
dicatat apa adanya:

| Pemeriksaan | Hasil (kondisi setelah Fase 1, sebelum Fase 2) |
|---|---|
| Parse seluruh file `.java` (612 file: 549 main + 1 java25 + 62 test) dengan parser Java | **612/612 lolos** |
| 25 file acak yang tidak disentuh, sebagai kontrol bahwa parser-nya valid untuk codebase ini | 25/25 lolos |
| `build.xml` well-formed (XML parser) | lolos |
| Sisa rujukan `make`, `exe4j`, `windows`, `macosx`, `freebsd`, `armv6hf` di `build.xml` | **nol** |
| `diff -rq` source terhadap upstream | hanya `JaamSimModel.java`, `GUIFrame.java` berbeda + `NyamSiimPrefs.java` baru |
| `import java.util.prefs.Preferences` masih dipakai di `JaamSimModel.java`? | tidak (import dihapus) |
| `OSFix` masih dipakai di `GUIFrame.java`? | ya, 6 rujukan — tidak ada import yatim. *(Fase 2 menghapus semuanya; lihat bagian Fase 2.)* |

### Build pertama di mesin Debian (2026-12-09)

`ant jar` dijalankan pada commit `79ecd8f` dengan JDK Debian. Hasilnya satu
kegagalan, dan kegagalan itu **bukan** di kode Java:

```
compile:
    [mkdir] Created dir: .../build/classes
    [javac] Compiling 550 source files to .../build/classes
    [mkdir] Created dir: .../build/classes-25

BUILD FAILED
build.xml:84: echo doesn't support the "if" attribute
```

Dua kesimpulan dari log itu:

1. **Kompilasi Java LOLOS.** `[javac] Compiling 550 source files` (= 549 file
   upstream + `NyamSiimPrefs.java` baru) selesai tanpa error, dan target
   berikutnya (`[mkdir] classes-25`, `build.xml:81`) sempat berjalan sebelum
   build gagal di baris 84. Jadi perubahan Fase 1 — blok look and feel di
   `GUIFrame.java`, `selectLookAndFeelClass()`, `NyamSiimPrefs.java`, delegasi
   `JaamSimModel.getPreferenceFolder`/`setPreferenceFolder`, dan penghapusan
   `import java.util.prefs.Preferences` — **terverifikasi terkompilasi dengan
   `javac release="17"` di JDK Debian asli.** Deteksi `skip.java25` juga
   terbukti bekerja (JDK yang dipakai < 25).
2. **Bug sintaks Ant buatan NyamSiim.** Atribut `if`/`unless` dipakai pada task
   biasa (`<echo if=...>` baris 83-84 dan `<javac unless=...>` baris 86-95).
   Ant hanya mendukung `if`/`unless` pada elemen `<target>`; bentuk generik
   untuk task membutuhkan namespace `ant:if`/`ant:unless` (Ant 1.9.1+). Build
   mati di `<echo>` sehingga `<javac>` yang juga salah itu belum sempat
   tercapai — memperbaiki `<echo>` saja akan memindahkan kegagalan ke baris
   berikutnya.

**Perbaikan (commit sesudah `fc0b105`):** pemilihan bersyarat dipindah ke level
target, yang didukung semua versi Ant:

| Sebelum | Sesudah |
|---|---|
| `<target name="compile">` berisi javac 17, mkdir, `<echo if>`, `<javac unless>` | `<target name="compile" depends="compile-main,compile-java25,notice-java25-skipped"/>` (kosong) |
| — | `compile-main`: javac `release="17"` + `mkdir ${class25.dir}` tanpa syarat (dipakai `zipfileset` di target `jar`) |
| `<echo if="skip.java25">` di dalam `compile` | `notice-java25-skipped`: `<target ... if="skip.java25">` |
| `<javac unless="skip.java25">` di dalam `compile` | `compile-java25`: `<target ... unless="skip.java25">` |

Verifikasi perbaikan di sandbox (Ant tetap tidak tersedia di sini):

| Pemeriksaan | Hasil |
|---|---|
| `build.xml` well-formed | lolos |
| Skrip pemindai atribut `if`/`unless` di seluruh `build.xml` | **0** di luar `<target>` (2 di `<target>`, aman) |
| Semua nama target yang dirujuk `depends` ada; `default="jar"` ada | lolos |
| Simulasi semantik Ant (depends + if/unless + satu-target-sekali) untuk `${ant.java.version}` = 1.8, 11, 17, 21, 24, 25, 26 | `compile-java25` hanya jalan pada 25/26; `notice-java25-skipped` hanya pada ≤24 |

### Build kedua di mesin Debian (2026-12-09): `ant jar && ant run` setelah Fase 2

Bug Ant di atas sudah diperbaiki, jadi kali ini **`ant jar` selesai dan `ant run`
benar-benar menjalankan aplikasi**. Yang tersisa di log:

```
run:
    [java] (java:33020): Gtk-WARNING **: Theme parsing error: gtk.css:73:10:
                          'overflow' is not a valid property name
    [java] Exception in thread "AWT-EventQueue-0" java.lang.VerifyError: Bad type on operand stack
    [java]   Location: com/jaamsim/ui/EntityPallet.<init>()V @191: invokestatic
    [java]   Reason:   Type 'com/jaamsim/ui/EntityPallet' (current frame, stack[1])
    [java]             is not assignable to 'com/jaamsim/ui/OSFixJFrame'
    [java]   Current Frame:
    [java]     locals: { 'com/jaamsim/ui/EntityPallet', 'java/awt/dnd/DragSource' }
    [java]     stack:  { 'EntityPallet', 'EntityPallet', 'String', 'String' }
```

Tiga hal bisa dipastikan dari log itu:

1. **Pembentukan jar dan `ant run` TERVERIFIKASI.** JVM fork, kelas utama
   `com.jaamsim.ui.GUIFrame` termuat, dan look and feel GTK benar-benar dipakai —
   `Gtk-WARNING` itu berasal dari parser CSS tema Debian (`overflow` adalah
   properti GTK 4, sedangkan Java memakainya lewat GTK 3). **Kosmetik, bukan
   kesalahan NyamSiim**, dan justru bukti D1 bekerja: GTK aktif, bukan Metal.
2. **Kegagalannya bukan bug kode Fase 2, melainkan class basi.** `<javac>` Ant
   hanya membandingkan timestamp *file sumber* vs `.class`. Fase 2 mengubah
   `FrameBox.java` dan `GUIFrame.java` saja, jadi `EntityPallet.class` (dan enam
   subclass `FrameBox` lain) **tidak dikompilasi ulang** — isinya masih bytecode
   lama yang memanggil `FrameBox.getSizePosAdapter(OSFixJFrame, String, String)`
   dengan `this` sebagai argumen pertama (`EntityPallet.java:66` →
   `getSizePosAdapter(this, "ModelBuilderSize", "ModelBuilderPos")`).
   `FrameBox.class` yang baru sudah `extends JFrame`, sehingga verifier menolak:
   `EntityPallet` bukan lagi `OSFixJFrame`. `OSFixJFrame.class` sendiri masih
   tertinggal di `build/classes` karena Ant **tidak menghapus** `.class` yang
   sumbernya sudah dihapus — itulah sebabnya verifier bisa memuat tipe itu dan
   memberi `VerifyError`, bukan `NoClassDefFoundError`.
   Bukti pendukung: `locals`/`stack` di frame itu persis `this, DragSource` +
   `this, String, String`, yaitu call site `EntityPallet` sendiri.
3. **`ant test` masih belum terverifikasi.**

**Perbaikan permanen di `build.xml`** (bukan sekadar menyuruh `ant clean`):
`compile` kini `depends="clean-classes,notice-incremental,compile-main,…"` dan
`compile-test` `depends="clean-testclasses,jar"`, sehingga output **selalu**
dikosongkan sebelum javac — default aman, mustahil menghasilkan campuran class
lama/baru. Build cepat tetap tersedia lewat `ant jar -Dincremental=true` (mencetak
peringatan lewat `notice-incremental`), dan `ant rebuild` = `clean` + `jar`.
Kedua target baru memakai `if`/`unless` di level `<target>`, jadi tidak
mengulangi bug `build.xml:84`.

Verifikasi sandbox: `build.xml` well-formed, **0** `if`/`unless` di luar
`<target>`, semua `depends` ada, dan simulasi semantik Ant untuk 5 skenario
(`jar` JDK 17, `jar` JDK 25, `jar -Dincremental=true`, `rebuild`, `test`)
menunjukkan urutan eksekusi yang benar — `clean-classes` selalu jalan sebelum
`compile-main`, dan dilewati hanya bila `incremental` diset.

Yang **masih** belum terverifikasi: tampilan GTK sampai Control Panel utuh
secara visual di sesi desktop.

---

## Quick wins — desktop Debian, `NyamSiimPrefs`, build/test (branch `quick-wins`)

1. **`NyamSiimPrefs.java`:**
   - Menambahkan pembacaan `XDG_DOCUMENTS_DIR` dari `$XDG_CONFIG_HOME/user-dirs.dirs`
     (`parseUserDirsDocuments`) ketika env var `XDG_DOCUMENTS_DIR` tidak diset,
     sebelum fallback ke `~/Documents` dan `$HOME`.
   - `setFolder()` kini melewati penulisan disk bila nilai tidak berubah; `store()`
     menulis lewat temp file + `Files.move` (`ATOMIC_MOVE` dengan fallback
     `REPLACE_EXISTING`).
   - Menambahkan `resetForTesting()` (package-private) untuk isolasi unit test.
2. **Launcher & kemasan Debian (`nyamsiim`, `packaging/`):**
   - `nyamsiim`: resolve symlink via `readlink -f`, pilih JAR versi terbaru di
     `find_jar()`, dan sertakan `-Dsun.java2d.uiScale.enabled=true` sebelum
     `${NYAMSIM_JAVA_OPTS:-}` (tetap bisa ditimpa lewat env var).
   - `packaging/nyamsiim.desktop`: tambah `StartupWMClass=com-jaamsim-ui-GUIFrame`.
   - `packaging/install.sh`: hapus `NyamSiim*.jar` versi lama di `$SHARE` saat
     install ulang dan tulis `Exec=$BIN/nyamsiim %f` ke `.desktop` terpasang.
3. **Build & Test (`build.xml`, `AllTests.java`, `TestNyamSiimPrefs.java`):**
   - Menambahkan `fork="true" haltonfailure="true" haltonerror="true"` pada
     `<junit>` di `test` dan menambahkan target `compile-test-fast` / `test-fast`
     tanpa repacking fat JAR 18 MB.
   - Menambahkan `TestNyamSiimPrefs` (4 test) serta 8 kelas test JUnit 4 upstream
     yang sebelumnya tidak terdaftar di `AllTests.java` (`TestJSON`,
     `TestEventListener`, `TestBinomialDistribution`,
     `TestDiscreteUniformDistribution`, `TestDistributionFunctions`,
     `TestGeometricDistribution`, `TestNegativeBinomialDistribution`,
     `TestPoissonDistribution`).
   - Terverifikasi dengan `ant test-fast -Dincremental=true`: **195/195 test
     lulus** (`Failures: 0, Errors: 0, Skipped: 0`).
