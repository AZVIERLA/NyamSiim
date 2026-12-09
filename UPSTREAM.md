# Provenance upstream

NyamSiim adalah fork pribadi dari [JaamSim](https://github.com/jaamsim/jaamsim).
Source di-vendor apa adanya (bukan git submodule) karena NyamSiim **tidak**
berkewajiban mengikuti upstream.

| | |
|---|---|
| Repo upstream | `https://github.com/jaamsim/jaamsim` |
| Commit dasar | `0165d597b3503d8997f56d3ad74cb511a7cd9aac` |
| Tanggal commit | 2026-11-23 |
| Rilis | `v2026-09` (`AboutBox.version = "2026-09"`, `src/main/java/com/jaamsim/ui/AboutBox.java:37`) |
| Lisensi | Apache License 2.0 (lihat `LICENSE`, dipertahankan apa adanya) |
| Tanggal vendor | 2026-12-09 |
| Isi yang di-vendor | `src/` (549 file `.java` di `src/main/java`, 1 di `src/main/java25`, 62 di `src/test`), `src/main/resources` (620 file), `build.xml`, `LICENSE`, 7 jar di `jar/` |
| Isi sekarang | `src/main/java` **548** file (−2 `ui/OSFix*.java` di Fase 2, +1 `basicsim/NyamSiimPrefs.java` di Fase 1); total `.java` di `src/` **610** |

README upstream disimpan di [`docs/jaamsim-upstream-README.md`](docs/jaamsim-upstream-README.md).

## Yang dibuang saat vendoring (Fase 0)

Semuanya artefak non-Linux; **pada Fase 0 tidak ada source Java yang dibuang**:

| Dihapus | Alasan |
|---|---|
| `make/JS64.exe4j`, `make/JaamSim-48px.ico` | konfigurasi exe4j = pembuat `.exe` Windows |
| target `exe` di `build.xml` | memanggil `exe4jc` (Windows-only) |
| properti `make.dir` di `build.xml` | hanya dipakai target `exe` |
| `jar/jogl-all-natives-windows-amd64.jar` | natives Windows |
| `jar/jogl-all-natives-macosx-universal.jar` | natives macOS |
| `jar/jogl-all-natives-freebsd-amd64.jar` | natives FreeBSD |
| `jar/jogl-all-natives-linux-armv6hf.jar` | natives ARM 32-bit |
| `jar/gluegen-rt-natives-{windows-amd64,macosx-universal,freebsd-amd64,linux-armv6hf}.jar` | idem |
| 8 baris `zipfileset` di `build.xml` yang merujuk jar di atas | fat jar tidak lagi memuat natives non-Linux |

Yang **dipertahankan**: `jar/jogl-all.jar`, `jar/gluegen-rt.jar`,
`jar/{jogl-all,gluegen-rt}-natives-linux-amd64.jar`,
`jar/{jogl-all,gluegen-rt}-natives-linux-aarch64.jar` (untuk mesin ARM 64-bit),
dan `jar/junit-platform-console-standalone-6.1.2.jar` (dipakai target `test`).

## Source Java yang dibuang setelah vendoring (Fase 2)

| Dihapus | Baris | Alasan |
|---|---|---|
| `src/main/java/com/jaamsim/ui/OSFix.java` | 59 | Koreksi border window khusus Windows 10/11 `(-7,0,15,8)`; di Linux selalu `(0,0,0,0)` = no-op |
| `src/main/java/com/jaamsim/ui/OSFixJFrame.java` | 61 | `extends JFrame` + 4 override `setLocation`/`getLocation`/`setSize`/`getSize` yang menerapkan offset itu; ikut no-op |

`src/main/java` jadi 549 → **548** file. `FrameBox` dan `GUIFrame` kini `extends JFrame`
langsung. Rincian dan verifikasi: [`docs/nyamsiim-changes.md`](docs/nyamsiim-changes.md) bagian Fase 2.

## Mengambil perbaikan tertentu dari upstream di kemudian hari

Upstream tidak di-track, jadi tidak ada remote yang tersimpan. Bila nanti ada
perbaikan upstream yang ingin diambil (cherry-pick), sambungkan lagi remote-nya:

```sh
git remote add jaamsim https://github.com/jaamsim/jaamsim
git fetch jaamsim master
git log --oneline 0165d597b3503d8997f56d3ad74cb511a7cd9aac..jaamsim/master -- src/main/java/com/jaamsim
# ambil satu commit tertentu:
git cherry-pick -n <sha>
```

Cherry-pick akan berkonflik pada file yang sudah diubah NyamSiim. Daftar
perubahan NyamSiim terhadap upstream ada di
[`docs/nyamsiim-changes.md`](docs/nyamsiim-changes.md).

Khusus `ui/OSFix.java` dan `ui/OSFixJFrame.java`: keduanya sudah **dihapus**, jadi
commit upstream yang menyentuhnya akan muncul sebagai konflik "deleted by us".
Abaikan saja selama perubahan upstream di sana hanya soal koreksi border Windows —
NyamSiim tidak memakainya. Commit upstream yang mengubah `ui/FrameBox.java` atau
`ui/GUIFrame.java` di sekitar aritmetika `OSFix` (`getPreferredSize`,
`getWindowPosSize`, `setWindowPosSize`, `getSizePosAdapter`/`SizePosAdapter`) perlu
diterjemahkan manual ke bentuk tanpa `fix.*`; `ui/FrameBox.java` di upstream juga
berubah 3 commit dalam 12 bulan terakhir, jadi ini yang paling mungkin kena.

## Status verifikasi

Sandbox tempat Fase 0 dan Fase 1 dikerjakan **tidak memiliki JDK maupun Ant**,
sehingga `ant jar` belum bisa dijalankan di sini. Yang sudah diverifikasi:

- seluruh 612 file `.java` lolos parser Java (termasuk 3 file yang diubah/dibuat), dan
  setelah Fase 2 seluruh **610** file lolos lagi (2 file `OSFix*` dihapus);
- `build.xml` lolos pemeriksaan XML well-formed;
- tidak ada lagi rujukan `make/`, `exe4j`, `windows`, `macosx`, `freebsd`, atau
  `armv6hf` di `build.xml`.

Build pertama di mesin Debian tetap wajib dilakukan sebelum memakai aplikasi
ini — lihat `README.md`.
