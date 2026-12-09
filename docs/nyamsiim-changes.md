# Perubahan NyamSiim terhadap JaamSim upstream

Basis: commit `0165d597b3503d8997f56d3ad74cb511a7cd9aac` (rilis `v2026-09`).
Lihat [`UPSTREAM.md`](../UPSTREAM.md) untuk provenance lengkap.

Dokumen ini adalah daftar lengkap dan satu-satunya. Setiap perubahan NyamSiim
terhadap upstream wajib dicatat di sini, karena tidak ada lagi remote upstream
yang bisa di-`diff` secara otomatis dan cherry-pick akan mengandalkan daftar ini.

**Status: Fase 0 dan Fase 1 selesai** (lihat
[`jaamsim-ui-windowing-map.md`](jaamsim-ui-windowing-map.md) Bagian 13.4).
Belum ada perubahan pada arsitektur windowing — itu Fase 2 dan seterusnya.

Ringkasan: **2 file Java diubah, 1 file Java baru, `build.xml` diubah, 12 file
binary/artefak dihapus, 6 file kemasan & dokumentasi ditambah.**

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
`notice-incremental`, `compile-test`, `test`, `jar` (default), `run`, `rebuild`.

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

## Fase 3 — prasyarat threading: "terlihat" ≠ "terbuka" + konstruksi AWT di EDT

Dua prasyarat Opsi A dari bagian 10 dokumen peta, dikerjakan sekarang (bukan saat
tab sudah ada) karena keduanya mengubah perilaku yang paling sulit di-debug
setelah refactor: kepemilikan thread dan arti "hide".

### Bagian 3.1 — hide tidak lagi berarti destroy

Sebelum Fase 3, `ShowWindow = FALSE` (menu Views, minimize Control Panel, atau
tick `updateViewVisibilities`) menjalankan jalur yang sama dengan menutup window:
`RenderManager.closeWindow` → `Renderer.closeViewWindow` → `windowCleanup` →
`GLWindow.destroy()` + callback `windowClosing` → `RenderManager.windowClosed`.
Akibatnya context GL dibongkar dan dibangun ulang tiap kali View disembunyikan,
dan jalur hide nyaris menulis keyword ke model (dicegat guard `v.showWindow()`).

| File:situs | Perubahan |
|---|---|
| `render/RenderWindow.java:43` | field baru `volatile boolean _frameVisible` + `isFrameVisible()`/`setFrameVisible()` (`:116`) |
| `render/Renderer.java:401-406` | render loop melewati window yang `!isFrameVisible()` — hidden tetap open tapi tidak makan GPU |
| `render/Renderer.java:695-722` | API baru `setWindowVisibility(int, boolean)` + `SetWindowVisibilityMessage` (`:1527`) + dispatch di `handleMessage` (`:963`) |
| `controllers/RenderManager.java:172` | bookkeeping baru `HashSet<Integer> hiddenWindows` |
| `controllers/RenderManager.java:313-327` | `hideWindow(View)` — pengganti `closeWindow` untuk jalur hide |
| `controllers/RenderManager.java:2086-2095` | `focusWindow` kini mengangkat kembali window hidden (unhide + focus) |
| `controllers/RenderManager.java:2110-2119` | `isVisible(View)` = punya window hidup **dan** tidak hidden |
| `controllers/RenderManager.java:346-351` | `windowClosed` membersihkan entri hidden |
| `ui/GUIFrame.java:4128-4135` | cabang hide di `updateViewVisibilities` memanggil `hideWindow`, bukan `closeWindow` |

Perilaku baru: hide = `setVisible(false)` + lepas dari render loop; context GL,
`CameraControl`, dan posisi window tetap utuh; muncul lagi murah lewat
`createWindow` → cabang "sudah ada" → `focusWindow` → unhide. Tutup sungguhan
(tombol X, `View` di-kill, shutdown, ganti model) tetap lewat `closeWindow` →
`windowCleanup` → destroy + callback → keyword `ShowWindow=FALSE` tertulis,
persis seperti upstream. Minimize Control Panel kini tidak lagi membongkar semua
context GL tiap kali.

### Bagian 3.2 — konstruksi AWT/Swing pindah ke EDT

`RenderWindow` dulu dibuat di RenderThread (`Renderer.createWindowImp`), sehingga
`new Frame(...)`, `new NewtCanvasAWT(...)`, `add`, `setBounds`, `addFocusListener`,
`setType`, `setAutoRequestFocus`, dan `setVisible` semua lahir di luar EDT
(risiko A1: bug acak akibat race dengan event EDT).

| File:situs | Perubahan |
|---|---|
| `render/RenderWindow.java:67-100` | ctor: seluruh konstruksi AWT pindah ke `EventQueue.invokeLater`; `GLWindow.create` + listener NEWT tetap di thread pemanggil |
| `render/RenderWindow.java:130-140` | `runOnEDTAfterInit(Runnable)` — antrian EDT yang otomatis batal bila window sudah di-teardown |
| `render/RenderWindow.java:142-145` | `markDestroyed()` — pembatalan runnable EDT yang belum jalan |
| `render/RenderWindow.java:35,37` | `_awtFrame` dan `_destroyed` jadi `volatile` |
| `render/RenderWindow.java:170-192` | getter geometri null-safe (kembalikan 0 bila frame belum lahir) |
| `render/Renderer.java:633-652` | `createWindowImp`: listener AWT + `setType` + `setAutoRequestFocus` + `setVisible(true)` pindah ke `runOnEDTAfterInit` |
| `render/Renderer.java:1239-1249`, `:733-742`, `:317-329` | `windowCleanup`/`closeWindowImp`/cleanup fatal: `setVisible(false)` dan `dispose()` lewat EDT dengan guard null |
| `controllers/RenderManager.java:2000-2003`, `:2132-2135` | guard null pada hit-test drag dan `setResizable` |

**Kenapa `invokeLater`, bukan `invokeAndWait`:** EDT bisa sedang memblokir
RenderThread lewat `Future.get()` pada hasil render offscreen
(`ui/ExampleBox.java:472`, `ui/GraphicBox.java:135`). Bila RenderThread balik
memblokir EDT dengan `invokeAndWait`, pasangan itu deadlock sempurna. Dengan
`invokeLater` tidak ada blok baru; konsekuensinya `getAWTFrameRef()` boleh null
selama beberapa milidetik setelah `createWindow`, dan itu ditanggung oleh guard
null di atas plus sifat "sembuh sendiri" pemanggilnya (`updateViewSizeLocation`
`GUIFrame.java:4144-4146` melewati frame null dan mencoba lagi tick berikutnya;
`setResizable` idempoten per tick).

Urutan tetap deterministik: message queue RenderThread FIFO dan antrian EDT FIFO,
jadi runnable konstruksi selalu mendahului runnable attach/setVisible milik
`createWindowImp`, dan keduanya mendahului `setVisible(false)`/`dispose` teardown
bila pesan hide/close menyusul.

### Verifikasi Fase 3 (sandbox, tanpa JDK)

| Pemeriksaan | Hasil |
|---|---|
| Parse seluruh `.java` | **610/610 lolos** |
| Analisis urutan thread manual (FIFO message queue + FIFO EDT) untuk skenario create→hide, create→close, hide→close, hide→show, shutdown saat hidden | tidak ada kebocoran frame, tidak ada runnable teardown yang mendahului konstruksi |
| Audit deadlock: semua jalur EDT→RenderThread yang memblokir (`Future.get` di ExampleBox/GraphicBox) vs jalur RenderThread→EDT | **nol** `invokeAndWait` baru dari RenderThread; yang lama (`RenderManager:353`, `:570`) berasal dari thread lain, tidak diubah |
| Audit call site `getAWTFrameRef()`/`getAWTFrame()` | semua yang bisa mencapai frame-null kini guard atau sudah null-safe sebelumnya |

**Belum dikompilasi dan belum dijalankan.** Checklist uji di Debian ada di bagian
*Status verifikasi build* bawah.

---

## Fase 4 — ekstrak isi tool window menjadi `JPanel` (selesai 7/7)

Tujuan: konten ketujuh tool window harus bisa hidup tanpa `JFrame`, supaya Fase 5
bisa menaruhnya di `JTabbedPane` Control Panel. Pola ekstraksinya seragam:

| Bagian | Pindah ke `XxxPanel extends JPanel` | Tertinggal di shell `Xxx extends FrameBox` |
|---|---|---|
| Konstruksi UI (tabel/tree/textarea, scroll, popup, aksi keyboard) | ya | — |
| Logika konten (`setEntity`, `updateValues`, `reset`, model tabel, listener konten) | ya | override tipis yang mendelegasi ke panel |
| Judul window (`setTitle`) | **tidak** — panel dilarang menyentuh API window | shell menyetel judul dari state panel (mis. `getCurrentEntity()`) |
| Singleton `getInstance()`/`killInstance()` | sementara tetap di shell | ya (Fase 5 memindah pemilik instance ke host tab) |
| Listener keyword (`getCloseListener("ShowXxx")`) dan adapter posisi/ukuran (`getSizePosAdapter`) | — | ya (urusan window; baru pensiun di Fase 7) |
| Tipe bersarang publik yang di-import kelas lain | ikut panel bila murni konten | tetap di shell bila melekat pada window |

Aturan tambahan yang dipakai saat ekstraksi:
- Panel tidak memanggil `setTitle`/`setVisible`/`toFront` apa pun; semua jalur
  window tetap lewat shell sehingga `GUIFrame.updateToolVisibilities` dan
  `updateToolPositionSizes` tidak perlu diubah sama sekali di Fase 4.
- Listener statis yang menulis ke konten (mis. `LogListener`) pindah ke panel
  dengan rujukan target statis + method `release()` yang dipanggil shell dari
  `dispose()`, agar semantics "instance mati = tidak menulis lagi" bertahan.
- Satu subclass = satu commit, aplikasi wajib tetap jalan di tiap commit.
- **Panel mewarisi `JPanel`, bukan `FrameBox`**, sehingga anggota static/protected
  `FrameBox` (`colRenderer`, `boldFont`, `TABLE_SELECT`, `fitTableToLastColumn`)
  harus diakses terkualifikasi `FrameBox.x`. Nama sederhana dulu resolusi hanya
  karena kelas konten bersarang di dalam subclass `FrameBox` (ruang lingkup
  pewarisan); akses paket tidak membuat nama sederhana terlihat. Ini error
  kompilasi pertama Fase 4 (`PropertyBoxPanel.java:223: cannot find symbol
  colRenderer`, build Debian setelah commit pilot) - sudah diperbaiki dan jadi
  aturan tetap untuk ekstraksi berikutnya (`OutputBox` 3 pemakaian, `EditBox` 2,
  `EventViewer` 7 - ketiganya sudah ditulis terkualifikasi sejak awal).

### Status per subclass

| Subclass | Baris asli | Panel | Commit | Catatan khusus |
|---|---|---|---|---|
| `LogBox` | 113 | `LogBoxPanel` | Fase 4.1 | `LogListener` statis kini menargetkan panel; `release()` saat dispose |
| `PropertyBox` | 315 | `PropertyBoxPanel` | Fase 4.2 | judul dibaca shell dari `getCurrentEntity()`; `format()`/tabel/model ikut panel |
| `OutputBox` | 335 | `OutputBoxPanel` | Fase 4.3 | inner class non-statis + menu konteks (Copy/Find) ikut panel; judul dari entitas terpilih |
| `EntityPallet` | 343 | `EntityPalletPanel` | Fase 4.4 | `static update()` + `RunnableUpdater` tetap di shell dan mendelegasi ke `panel.updateTree()`; tipe publik `TransferableObjectType` + `OBJECT_TYPE_FLAVOR` pindah ke panel, import `RenderManager:104` diperbarui |
| `ObjectSelector` | 603 | `ObjectSelectorPanel` | Fase 4.5 | `currentEntity` dari static shell jadi field instance panel; static `getNodeFor_In` ikut panel (2 panggilan `ExampleBox:383/388` diperbarui); `allowUpdate()` tetap static di shell -> `panel.allowUpdate()`; shell juga pegang `resetScrollbars()` saat `setVisible(true)` dan `stopTreeEditing()` dari `WindowFocusListener` |
| `EditBox` | 631 | `EditBoxPanel` | Fase 4.6 | `EditTable` ikut panel sebagai inner class non-statis (sah karena build `release="17"`), import `CellEditor:56` -> `EditBoxPanel.EditTable`; `ROW_HEIGHT`/`VALUE_COLUMN`/`NONE`/`REQD` pindah ke panel dan di shell ditinggalkan alias delegasi agar `EditBoxColumnRenderer` tak berubah; formatter + helper refleksi statis di shell mendelegasi |
| `EventViewer` | 757 | `EventViewerPanel` | Fase 4.7 | panel yang `implements EventTraceListener` (state trace = konten); shell menambah `getTraceListener()` dan `RunManager:107` diperbarui; `release()` (pause + lepas listener) dipanggil dari `dispose()`; `reset()`/`updateValues`/`setDirty` didelegasi |

### Verifikasi Fase 4 (sandbox, tanpa JDK)

| Pemeriksaan | Hasil |
|---|---|
| Parse seluruh `.java` | lolos semua (7 panel baru, 7 shell ditulis ulang) |
| Signature & permukaan eksternal | 7/7: pemanggil luar hanya memakai `getInstance()`/`hasInstance()` + operasi window; tiga rujukan konten dialihkan ke panel (`ExampleBox` -> `ObjectSelectorPanel.getNodeFor_In`, `CellEditor` -> `EditBoxPanel.EditTable`, `RunManager` -> `EventViewer.getTraceListener()`) |
| Kelengkapan metode (`EventViewer`, terberat) | 40/40 signature lama utuh di panel+shell; 11 metode trace == isi `EventTraceListener`; yang baru hanya konstruktor panel, `getTraceListener()`, `release()` |
| Build Debian setelah commit pilot | satu error `cannot find symbol colRenderer` di `PropertyBoxPanel` (lihat aturan terkualifikasi di atas); sesudah perbaikan, wajib `ant rebuild` ulang |
| Permukaan eksternal tiap subclass yang sudah diekstrak | tidak berubah: pemanggil luar hanya memakai `getInstance()` + operasi window + static helper yang tetap ada |
| Sapu karakter non-Indonesia/asing di source dan dokumen | bersih |

**Belum dikompilasi.** Setelah `git pull`, jalankan `ant rebuild && ant run`
(lima ekstraksi terakhir mengubah signature dan superclass, jadi build inkremental
tidak boleh dipakai), lalu uji:

1. Log Viewer, Property Viewer, dan Output Viewer terbuka dari menu; klik kanan
   di Output Viewer -> Copy/Find masih jalan.
2. Pilih sebuah entitas di View: Property Viewer menampilkan tab properti, judul
   mengikuti nama entitas, dan nilainya ter-refresh saat simulasi berjalan.
3. Drag entitas dari Model Builder ke View dan drag tipe dari palette Model
   Builder (jalur `EntityPalletPanel.TransferableObjectType` di `RenderManager`).
4. Object Selector: pohon instance tampil, klik entitas menyeleksi di View,
   rename (F2/double-click) dan hapus lewat menu konteks kanan, Ctrl+C/V/Z/Y,
   F1 (Help), F4.
5. Input Editor: tab kategori lengkap, edit keyword teks/warna/file/list/
   expression, Enter pindah baris, nilai yang gagal bisa di-retry, tooltip
   keyword tampil.
6. Event Viewer: buka lalu Run; Next Event / Next Time jalan, warna status
   (hijau/cyan/coral/kuning) tampil, Hide Conditional Evaluation menyaring, tab
   Execution Time Profile terisi; tutup window lalu mulai run lagi (trace
   listener harus lepas bersih).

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

Build ketiga (2026-12-09, setelah Fase 2 + perbaikan `build.xml`) menampilkan
aplikasi **utuh**: Control Panel + menu + toolbar, Model Builder, Object Selector,
Input Editor, Output Viewer, dan View 3D yang merender grid + sumbu — semua sesuai
`default.cfg:17-20,39`. Jadi terverifikasi: pembentukan jar, `ant run`, look and
feel GTK aktif sampai UI lengkap, dan pipeline JOGL/NEWT sehat di bawah GTK L&F
(tidak ada artefak pada kanvas 3D). Dua `Gtk-WARNING` `'overflow' is not a valid
property name` tetap ada dan tetap kosmetik (parser CSS tema Debian).

### Checklist uji Fase 3 di Debian

Fase 3 mengubah threading dan arti hide/show View, jadi yang perlu dicoba:

1. `ant rebuild && ant run` — window View1 muncul normal (tidak kedip/hilang).
2. Menu **Views**: matikan lalu nyalakan lagi centang View1 beberapa kali — harus
   muncul/hilang mulus tanpa exception di log dan tanpa window ganda.
3. Minimize (iconify) Control Panel lalu kembalikan — View harus kembali utuh,
   dan log tidak berisi `View window created` baru untuk View yang sama
   (bukti hide tidak lagi membongkar context GL).
4. Tutup View1 lewat tombol X — harus tertulis `ShowWindow FALSE` (perilaku lama
   tetap), lalu nyalakan lagi dari menu Views.
5. Drag entitas dari Model Builder ke View, dan screenshot/preview palette
   (ExampleBox lewat menu File) — dua jalur yang berinteraksi dengan EDT.
6. `ant test`.

Bila ada gejala aneh, catat apakah muncul saat show/hide (Bagian 3.1) atau saat
window pertama lahir (Bagian 3.2) — itu memisahkan dua paruh Fase 3.
