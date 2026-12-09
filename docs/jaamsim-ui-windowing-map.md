# Peta Arsitektur UI / Windowing JaamSim

**Sumber:** `github.com/jaamsim/jaamsim`, commit `0165d597b3503d8997f56d3ad74cb511a7cd9aac` (23 Nov 2026, "JS: update version to 2026-09", versi produk `2026-09`).
**Metode:** penelusuran statis seluruh `src/main/java` (549 file `.java`; 611 file `.java` di seluruh repo termasuk `src/test` dan `src/main/java25`). Semua nama class dan nomor baris di bawah diambil langsung dari source, bukan perkiraan. Path relatif terhadap root repo JaamSim.
**Status:** dokumen analisis. Bagian 1-12 menganalisis JaamSim upstream apa adanya.
**Bagian 13** adalah keputusan untuk NyamSiim, dan **Bagian 14** mencatat Fase 0+1 yang sudah
dikerjakan - sejak Fase 0 repo ini memuat source JaamSim yang di-vendor, jadi nomor baris untuk
`ui/GUIFrame.java` dan `basicsim/JaamSimModel.java` di dokumen ini mengacu pada **upstream**;
pergeseran baris di salinan NyamSiim dicatat di `docs/nyamsiim-changes.md`.

---

## 1. Ringkasan: ada tiga "dunia" windowing yang terpisah

JaamSim tidak punya satu model window. Ada tiga tipe top-level window yang hidup berdampingan, dengan pemilik siklus hidup yang berbeda:

| Dunia | Teknologi | Pemilik objek | Thread pembuat | Sumber kebenaran tampil/tidak |
|---|---|---|---|---|
| Control Panel | Swing `JFrame` (upstream: via `OSFixJFrame`; **NyamSiim: `JFrame` langsung**) | `GUIFrame` (singleton) | EDT | tidak ada (selalu tampil) |
| Tool windows (6+1) | Swing `JFrame` (via `FrameBox`) | masing-masing singleton | EDT | **keyword tersembunyi di `Simulation`** (`ShowInputEditor`, …) |
| View windows (N) | AWT `Frame` + JOGL `GLWindow` di `NewtCanvasAWT` | `Renderer` (`openWindows` map), dibungkus `RenderWindow` | **RenderThread** (bukan EDT) | **keyword tersembunyi di `View`** (`ShowWindow`, `WindowSize`, `WindowPosition`) |
| Dialog & transient | `JDialog`, `JOptionPane`, `JFileChooser`, `JWindow` (splash) | pemanggil (ad-hoc) | EDT | tidak ada |

Konsekuensi arsitektural yang paling penting: **visibilitas dan geometri window bukan state UI, melainkan state model.** Menutup window lewat tombol X akan mengeksekusi `KeywordCommand` (undoable) yang mengubah `Simulation`/`View`. Ini adalah keputusan desain yang dalam dan harus dipertahankan atau diubah secara sadar saat menuju single-window.

---

## 2. Inventaris class yang membuat window

### 2.1 Top-level Swing yang dipakai aplikasi

| Class | File:baris deklarasi | Parent | Catatan |
|---|---|---|---|
| `GUIFrame` | `src/main/java/com/jaamsim/ui/GUIFrame.java:166` | `OSFixJFrame` + `GUIListener` (NyamSiim: `JFrame` + `GUIListener`) | Control Panel; singleton `instance` (`:167`), ctor private `:334` |
| ~~`OSFixJFrame`~~ | ~~`src/main/java/com/jaamsim/ui/OSFixJFrame.java:27`~~ | `JFrame` | **dihapus di NyamSiim (Fase 2)**; upstream: override `setLocation` `:38`, `getLocation` `:44`, `setSize` `:50`, `getSize` `:56` untuk mengoreksi bug border OS |
| `FrameBox` | `src/main/java/com/jaamsim/ui/FrameBox.java:44` (NyamSiim `:45`) | `OSFixJFrame` (NyamSiim: `JFrame`) | base class semua tool window; registri statis `allInstances` `:46`; ctor `:63` (`setType(Type.UTILITY)` `:65`, `setAutoRequestFocus(false)` `:66`) |
| `EditBox` | `.../ui/EditBox.java:57` | `FrameBox` | "Input Editor"; sudah pakai `JTabbedPane` internal (`:84`) |
| `EntityPallet` | `.../ui/EntityPallet.java:54` | `FrameBox` | "Model Builder" + drag source |
| `ObjectSelector` | `.../ui/ObjectSelector.java:56` | `FrameBox` | "Object Selector" |
| `OutputBox` | `.../ui/OutputBox.java:45` | `FrameBox` | "Output Viewer" |
| `PropertyBox` | `.../ui/PropertyBox.java:42` | `FrameBox` | "Property Viewer"; `JTabbedPane` internal (`:45`) |
| `LogBox` | `.../ui/LogBox.java:30` | `FrameBox` | "Log Viewer" |
| `EventViewer` | `.../ui/EventViewer.java:66` | `FrameBox` + `EventTraceListener` | "Event Viewer"; `JTabbedPane` internal (`:177`) |
| `RunProgressBox` | `.../ui/RunProgressBox.java:35` | **`JFrame` langsung** (bukan `FrameBox`) | `setAlwaysOnTop(true)` `:57`, `DISPOSE_ON_CLOSE` `:58`, `setLocationRelativeTo(null)` `:131` |

Catatan: `RunProgressBox` adalah satu-satunya tool window yang **tidak** mewarisi `FrameBox`, sehingga tidak ikut registri `allInstances`, tidak punya CloseListener-ke-keyword, dan tidak menyimpan posisi.

### 2.2 Window grafis 3D (JOGL)

| Class | File:baris | Isi |
|---|---|---|
| `RenderWindow` | `src/main/java/com/jaamsim/render/RenderWindow.java:32` | `_awtFrame` (`:34`), `GLWindow.create(caps)` (`:54`), `new Frame(title)` (`:59`), `new NewtCanvasAWT(_window)` (`:60`), `_awtFrame.add(canvas)` (`:61`), `setBounds(x, y, width, height)` (`:62`), FocusListener → `_window.requestFocus()` (`:64-71`), `setIconImage` (`:74`) |
| `RenderFrame` | `src/main/java/com/jaamsim/render/RenderFrame.java:24` | `extends Frame`, ctor `:30`, `setSize` `:32`, `setVisible(true)` `:36`. **Dead code** — tidak ada referensi di seluruh `src/` selain file itu sendiri |
| `Renderer.CreateWindowMessage` | `.../render/Renderer.java:593` `createWindowImp`, instantiasi `RenderWindow` di `:597` | pembuat window sebenarnya |

Penting: `RenderWindow` membuat komponen AWT/Swing (`new Frame`, `NewtCanvasAWT`, `addFocusListener`) **di RenderThread**, bukan di EDT. Ini sudah merupakan pelanggaran threading AWT yang saat ini tidak terlihat karena window tersebut tidak pernah menyentuh container Swing lain.

`NewtCanvasAWT` hanya dipakai di satu tempat: `RenderWindow.java:60`. `GLCanvas` hanya di-import oleh `RenderFrame` (dead code) di `RenderFrame.java:21`.

### 2.3 Dialog dan transient

| Class | File:baris | Modal | Close op | Posisi |
|---|---|---|---|---|
| `AboutBox` | `.../ui/AboutBox.java:34`, ctor `:40` (`super((JDialog)null,"About",true)`) | ya | `DISPOSE_ON_CLOSE` `:44` | dipanggil `GUIFrame.java:1287-1289` + `setLocationRelativeTo(null)` |
| `ExampleBox` | `.../ui/ExampleBox.java:64`, ctor `:88` | tidak | `HIDE_ON_CLOSE` `:91` | `setLocationRelativeTo(null)` `:209` |
| `ExpressionBox` | `.../ui/ExpressionBox.java:76`, ctor `:117` | **ya** | — | `setLocationRelativeTo(null)` `:523` di `showDialog()` |
| `FindBox` | `.../ui/FindBox.java:40`, ctor `:50` | tidak | `HIDE_ON_CLOSE` `:53` | `setLocationRelativeTo(null)` `:92` |
| `GraphicBox` | `.../ui/GraphicBox.java:68`, ctor | **ya** `:86` | `DO_NOTHING_ON_CLOSE` `:89` + handler manual `:90-96` | relatif ke komponen pemicu: `gb.setLocation(pos.x + x, pos.y + y)` di `:354-365` |
| `HelpBox` | `.../ui/HelpBox.java:45`, ctor `:60` | tidak | `HIDE_ON_CLOSE` `:63` | `setLocationRelativeTo(null)` `:185` |
| `ListDialog` | `.../ui/ListDialog.java:40`, ctor `:52` | parameter | — | `setAlwaysOnTop(true)` `:139` |
| Splash | `GUIFrame.java:4263` `new JWindow()` | — | `dispose()` `:4329`, `:4366` | `setBounds` `:4265`, `setAlwaysOnTop(true)` `:4264`, `setVisible(true)` `:4271` |
| Debug video | `src/main/java/com/jaamsim/video/vp8/YUVImage.java:122` `new JFrame(title)` | — | — | `setVisible(true)` `:133` (utility debug, bukan bagian UI produk) |

Juga: 35 pemakaian `JOptionPane` di `GUIFrame.java` (mis. `showErrorDialog` `:5494`, `showErrorOptionDialog` `:5593`), 9 `new JFileChooser` (`GUIFrame.java:1038`, `:4560`, `:4693`, `:4792`; `DisplayEntityFactory.java:62`, `:93`; `ExportColladaModelHandler.java:46`; `FileEditor.java:45`; `GraphicBox.java:157`), dan dialog warna `ColourMenu.java:122` (`setAlwaysOnTop(true)`).

---

## 3. Alur pembuatan window

### 3.1 Startup (`GUIFrame.main`, `:4192`)

```
GUIFrame.main  (:4192)
 ├─ parse argumen (-h/-b/-s/-m/-sg/-og ...)
 ├─ JWindow splash = new JWindow()            :4263-4271
 ├─ simModel = getNextJaamSimModel()          :4283
 ├─ setRunManager(new RunManager(simModel))   :4286
 ├─ gui = GUIFrame.createInstance()           :4292
 │    └─ createInstance()                     :484
 │        ├─ winDefs = new WindowDefaults(...,100,0,0)   :487  (umpan balik untuk getPreferredSize)
 │        ├─ new GUIFrame()                   :488  -> ctor :334
 │        │    ├─ DO_NOTHING_ON_CLOSE         :338
 │        │    ├─ initializeMenus/ButtonBar/ToolBars :341-343
 │        │    ├─ setResizable(false); pack() :348-349
 │        │    └─ setLocation(0,0)            :352
 │        ├─ winDefs dihitung ulang dari tinggi & lokasi nyata  :490
 │        ├─ View.setDefaults(winDefs)        :491
 │        ├─ Simulation.setDefaults(winDefs)  :492
 │        └─ registerCallback(new UIUpdater)  :493
 ├─ gui.setVisible(true)                      :4296
 ├─ RenderManager.initialize(SAFE_GRAPHICS)   :4298
 │    └─ new Renderer(...) -> thread "RenderThread"        Renderer.java:202-210
 │    └─ new RenderManager(...) -> thread "RenderManagerThread"  RenderManager.java:133-142
 ├─ muat config dari command line             :4316-4334
 ├─ atau loadDefault(gui, simModel)           :4343-4345
 ├─ splashScreen.dispose()                    :4366
 ├─ gui.toFront()                             :4371-4372
 └─ FrameBox.setSelectedEntity(simulation)    :4375
```

Tool window **tidak** dibuat saat startup. Semuanya lazy: `getInstance()` masing-masing singleton (mis. `EditBox.getInstance()` `EditBox.java:91-96`, `EntityPallet.getInstance()` `:218-226`, `ObjectSelector.getInstance()` `:203-207`, `OutputBox.getInstance()` `:97-102`, `PropertyBox.getInstance()` `:62-67`, `LogBox.getInstance()` `:60-67`, `EventViewer.getInstance()` `:270-275`). Semuanya dipanggil oleh `GUIFrame.updateToolVisibilities()` (`:4028`) pada tick UI pertama — jadi praktis semua window dibuat pada tick pertama, lalu di-`setVisible` sesuai keyword.

### 3.2 Window View (`View` → `RenderManager` → `Renderer`)

```
klik menu "Views" -> KeywordCommand ShowWindow=TRUE     GUIFrame.java:1089-1101
   └─ View.restore()                                    View.java:250-262  -> gui.createWindow(this)
      └─ GUIFrame.createWindow(View)                    GUIFrame.java:4116-4121
         └─ RenderManager.createWindow(view)            RenderManager.java:268
            ├─ kalau sudah ada: focusWindow(id)          :271-276
            ├─ posSize = GUIFrame.getWindowPosSize(v)   GUIFrame.java:4130
            ├─ windowID = Renderer.getAssetID()         :280
            ├─ CameraControl control = new CameraControl(renderer, windowID, view)  :281
            └─ renderer.createWindow(...)               :283  -> addRenderMessage(CreateWindowMessage)
               └─ [RenderThread] createWindowImp(...)   Renderer.java:593
                    ├─ new RenderWindow(...)            :597  -> new Frame + new NewtCanvasAWT  RenderWindow.java:59-61
                    ├─ openWindows.put(windowID, window) :611-614
                    ├─ setAnimator(this)                :616
                    ├─ GLWindowListener + MouseHandler  :618-622
                    ├─ frame.setType(UTILITY)           :623
                    ├─ frame.setAutoRequestFocus(false) :624
                    └─ EventQueue.invokeLater -> frame.setVisible(true)  :628-634
```

Penutupan View window:

```
tombol X pada Frame  -> NEWT windowDestroyNotify   Renderer.java:1200
   └─ windowCleanup(id)                            Renderer.java:1160
        ├─ openWindows.remove(id)                  :1169  (dalam blok synchronized :1162-1170)
        ├─ frame.setVisible(false); glWindow.destroy()  :1172-1173
        └─ listener.windowClosing()                :1176
             └─ CameraControl.windowClosing()      CameraControl.java:368-373
                  └─ RenderManager.windowClosed(id) RenderManager.java:314
                       └─ KeywordCommand ShowWindow=FALSE   :316-322
```

Jalur programatik: `Renderer.closeWindow(id)` `:665` → `CloseWindowMessage` → `closeWindowImp` `:669-680` → `windowCleanup` + `glWindow.destroy()` + `frame.dispose()`.

### 3.3 Siapa yang memicu visibilitas View

`updateViewVisibilities()` `GUIFrame.java:4073-4093` (dipanggil tiap tick UI dari `updateControls` `:3390`):

```
untuk tiap View v:
    isVisible = RenderManager.isVisible(v)          RenderManager.java:2076  (cek windowToViewMap)
    if (!iconified && v.showWindow() && !isVisible) -> RenderManager.createWindow(v)
    else if (isVisible)                             -> RenderManager.closeWindow(v)
```

`showWindow()` = `View.showWindow()` `View.java:410` membaca `BooleanProvInput "ShowWindow"` (`View.java:181`).

---

## 4. Show / hide

### 4.1 Mekanisme inti: keyword model sebagai state UI

`FrameBox` menyediakan dua adapter statis yang dipasang setiap subclass di konstruktornya:

**(a) `FrameBox.getCloseListener(key)`** — `FrameBox.java:85`, class `CloseListener` `:93-106`:

```java
public void windowClosing(WindowEvent e) {
    JaamSimModel simModel = GUIFrame.getJaamSimModel();
    Simulation simulation = simModel.getSimulation();
    simModel.storeAndExecute(new KeywordCommand(simulation, kw));   // kw = ShowXxx=false
}
```

Dipasang di: `EditBox.java:79` (`ShowInputEditor`), `EntityPallet.java:70` (`ShowModelBuilder`), `ObjectSelector.java:73` (`ShowObjectSelector`), `LogBox.java:44` (`ShowLogViewer`), `OutputBox.java:56` (`ShowOutputViewer`), `PropertyBox.java:51` (`ShowPropertyViewer`), `EventViewer.java:109` (`ShowEventViewer`).

**(b) `FrameBox.getSizePosAdapter(frame, sizeKey, posKey)`** — `FrameBox.java:108`, class `SizePosAdapter` `:115-159`: pada `componentMoved` (`:127`) / `componentResized` (`:135`) menulis `XxxSize` + `XxxPos` via `KeywordCommand` (`:155-157`), dengan guard `simulation.isLockWindows()` (`:128`, `:136`). Dipasang di `EditBox.java:88`, `EntityPallet.java:92`, `EventViewer.java:260`, `LogBox.java:54`, `ObjectSelector.java:116`, `OutputBox.java:64`, `PropertyBox.java:56`.

**(c) Penerap arah sebaliknya** — `GUIFrame.updateToolVisibilities(Simulation)` `:4028-4046`:

```java
boolean iconified = isIconified() || simulation.isPresentationMode();   // :4029
setFrameVisibility(EntityPallet.getInstance(),  !iconified && simulation.isModelBuilderVisible());  // :4030
... // 6 tool windows
setFrameVisibility(RunProgressBox.getInstance(), !iconified && getShow());  // :4037-4038
if (!simulation.isEventViewerVisible()) { EventViewer.getInstance().dispose(); return; }  // :4040-4044
setFrameVisibility(EventViewer.getInstance(), !iconified);                  // :4045
```

`setFrameVisibility(JFrame, boolean)` `:4048-4054`: `setVisible(bool)` lalu `toFront()` bila true.

Perhatikan asimetri: keenam tool window di-`setVisible`, tetapi `EventViewer` di-`dispose()` saat tidak visible (`:4042`) dan dibuat ulang lewat `getInstance()`.

### 4.2 Keyword di model

`Simulation.java` (semua `setHidden(true)`, jadi tidak muncul di Input Editor):

| Keyword | Baris | Getter |
|---|---|---|
| `PresentationMode` | `:596` | `isPresentationMode()` `:1028` |
| `LockWindows` | `:601` | `isLockWindows()` `:1032` |
| `ShowModelBuilder` | `:617` | `isModelBuilderVisible()` `:1234` |
| `ShowObjectSelector` | `:622` | |
| `ShowInputEditor` | `:627` | |
| `ShowOutputViewer` | `:632` | |
| `ShowPropertyViewer` | `:637` | |
| `ShowLogViewer` | `:642` | |
| `ShowEventViewer` | `:647` | |
| `ModelBuilderPos` / `ModelBuilderSize` | `:652` / `:659` | `getModelBuilderPos()` `:1167`, dst. |
| `ControlPanelWidth` | `:750` | `setControlPanelWidth` `:1223` |

`View.java`: `WindowSize` `:166`, `WindowPosition` `:172`, `ShowWindow` `:181`, `TitleBarText` `:178`.

### 4.3 Menu & tombol yang mengubah visibilitas

- **Tools menu → "Close All Tools"** `GUIFrame.java:850-868`: menulis **tujuh** keyword `ShowXxx=false` sekaligus dalam satu `KeywordCommand` (`:856-865`) — undoable, dan inilah jalur yang dipakai user.
- **`closeAllTools()`** `:4012-4022`: jalur berbeda — `setVisible(false)` langsung, **bukan** keyword (tidak undoable, dan akan dikembalikan oleh `updateToolVisibilities` pada tick berikutnya). Hanya dipanggil dari `main` untuk mode batch/quiet (`:4348-4351`).
- **Views menu** (`initializeViewsMenu()` `:1078`, satu item per `View` `:1087-1105`) → `ShowWindow=TRUE` sebagai `KeywordCommand` (`:1100-1101`); item "Define New View" `:1108-1140` membuat `View` baru lewat `DefineViewCommand` (`:1136`); item "Reset Positions and Sizes" `:1142-1156` mengosongkan `WindowPosition`/`WindowSize` semua View kembali ke default (`KeywordIndex.formatArgs`, `:1149-1151`).
- **Help menu** → `HelpBox.showDialog(topic)` `:1305`, `ExampleBox.showDialog(topic)` `:1320`; **About** → `new AboutBox()` `:1287`.
- **Find** → `FindBox.getInstance().showDialog()` `:811`, `:2127`, `:5205`; hide di `:2130`.
- **Presentation Mode** `:1796-1816` → `KeywordCommand PresentationMode` (`:1810-1811`); efeknya: tool windows disembunyikan (`:4029`) dan View aktif dipaksa memenuhi layar (`:4136-4141`).
- **Always on top** `:1179-1190` → `GUIFrame.this.setAlwaysOnTop(...)`.
- **Window menu** `:1236-1267` → berpindah antar `RunManager` (multi-model), bukan antar window.
- **FrameBox.allowResizing(bool)** `:77` dipanggil dari `GUIFrame.allowResizing` `:4169-4173` (dipakai saat run supaya window tidak bisa di-resize).

### 4.4 Hal-hal yang mengubah ukuran Control Panel sendiri

- `componentResized` → `Simulation.setControlPanelWidth(getSize().width)` `:389-392`.
- `updateControls` memaksa tinggi: `setSize(simulation.getControlPanelWidth(), winDefs.DEFAULT_GUI_HEIGHT)` `:3395`, dan `setExtendedState(NORMAL)` bila maximized (`:3393-3394`).
- `getPreferredSize()` override `:474-478` menambah `OSFix.width`, sehingga lebar efektif = `DEFAULT_GUI_WIDTH` + border OS.

---

## 5. Posisi dan ukuran: rantai tiga lapis koreksi

Posisi window adalah hasil komposisi tiga offset berbeda, dan ketiganya harus dipertahankan konsisten:

1. **`OSFix`** (`OSFix.java:22-50`). Di Windows 10/11: `new OSFix(-7, 0, 15, 8)` (`:32`) — kompensasi drop shadow border. Di OS lain: `(0,0,0,0)` (`:35`).
2. **`OSFixJFrame`** (`:37-59`) menambah/mengurangi offset itu pada `setLocation`/`getLocation`/`setSize`/`getSize`, sehingga pemanggil bekerja dalam "koordinat logis".
3. **`GUIFrame.windowOffset`** (`:173-174`, dihitung di `componentMoved` `:395-398`) menggeser semua tool window saat Control Panel dipindah, via `getRelativeLocation` `:405` / `getGlobalLocation` `:409`.

> **Di NyamSiim rantai ini tinggal dua lapis.** Fase 2 menghapus `OSFix` dan
> `OSFixJFrame` (lapisan 1 dan 2) karena di Linux keduanya identitas —
> `FrameBox` dan `GUIFrame` kini `extends JFrame` langsung, dan aritmetika
> `fix.x/y/width/height` di `getPreferredSize`, `getWindowPosSize`, dan
> `setWindowPosSize` dibuang. Rujukan `:4144-4147` dan `:4157-4158` di bawah
> tidak ada lagi. `windowOffset` (lapisan 3) tetap utuh. Rincian:
> [`nyamsiim-changes.md`](nyamsiim-changes.md) bagian Fase 2.

Rantai penerapan posisi:

```
Simulation.getModelBuilderPos()/Size()      Simulation.java:1167 dst.
   └─ GUIFrame.updateToolPositionSizes()    :4056-4065   (dipanggil tiap tick via updateControls :3389)
        └─ setToolPositionSize(frame,pos,size)   :4067-4071
             ├─ pt = getGlobalLocation(pos)      :4068
             ├─ frame.setLocation(pt)            :4069
             └─ frame.setSize(size)              :4070
```

Untuk View:

```
GUIFrame.getWindowPosSize(View)   :4130-4150
   ├─ ret = v.getWindowPosSize()          View.java:441
   ├─ override presentation mode          :4136-4141
   ├─ + windowOffset (getGlobalLocation)  :4143
   └─ + OSFix (x,y,width,height)          :4144-4147
        -> dipakai RenderManager.createWindow :279

GUIFrame.setWindowPosSize(v,x,y,w,h)      :4152-4160
   ├─ abaikan bila presentMode / isLockWindows / isConfiguring   :4154-4156
   ├─ - OSFix, - windowOffset             :4157-4158
   └─ v.setWindowPosSize(...)             View.java:418  -> KeywordCommand WindowPosition+WindowSize
```

Penerapan arah model → window untuk View (padanan `updateToolPositionSizes`) ada di `GUIFrame.updateViewSizeLocation()` `:4095-4107`:

```
tiap tick (updateControls :3391) dan tiap Control Panel dipindah (componentMoved :400)
  └─ window = RenderManager.getOpenWindowForView(v)   RenderManager.java:2080
       └─ posSize = GUIFrame.getWindowPosSize(v)      :4102
            ├─ window.setSize(posSize[2], posSize[3]) :4103
            └─ window.setLocation(posSize[0], posSize[1]) :4104
```

Artinya geometri View **dipaksa ulang dari model setiap tick**, sama seperti tool window. Window yang tidak terdaftar di `windowToViewMap` dilewati (`:4100-4101`).

Umpan balik dari OS terjadi di `GLWindowListener`:

- `Renderer.java:1232` `updateWindowSizeAndPos()` → `listener.windowMoved(x, y, w, h)`
- `Renderer.java:1248` `componentMoved` dan `:1253` `componentResized` pada `_awtFrame` (dipasang di `:620`)
- `CameraControl.windowMoved` `:403-409` → `GUIFrame.setWindowPosSize`
- filter nilai negatif besar (minimize): `CameraControl.java:405-407`

Layout default ada di `WindowDefaults.java:19-65`: grid kolom `COL1..COL4`, `TOP_START`, `LOWER_START`, `VIEW_WIDTH/HEIGHT`, dihitung dari ukuran layar dan tinggi Control Panel. `View.setDefaults` `:264-270` dan `Simulation.setDefaults` `:1262-1306` mengisinya saat startup.

---

## 6. Alur shutdown saat ini

### 6.1 Urutan lengkap

```
X pada Control Panel
  GUIFrame.java:367  windowClosing -> close()            (DO_NOTHING_ON_CLOSE dipasang :338)
  └─ close()                                             :532-549
       ├─ RunProgressBox.setShow(false)                  :533-534
       ├─ jika isSessionEdited(): showSaveChangesDialog  :537-542   (batal -> return)
       ├─ runManagerList.remove(runManager)              :543
       ├─ runManager.close()                             :544
       ├─ jika runManagerList kosong:                    :545
       │    └─ GUIFrame.shutdown(0)                      :546
       ├─ setRunManager(runManagerList.get(0))           :547   (pindah ke model lain -> TIDAK exit)
       └─ FrameBox.setSelectedEntity(simulation)         :548

GUIFrame.shutdown(int)                                   :4425-4433
  ├─ shuttingDown.set(true)                              :4427   (flag AtomicBoolean, deklarasi :177)
  ├─ if (RenderManager.isGood()) RenderManager.inst().shutdown()   :4428-4430
  └─ System.exit(errorCode)                              :4432

RenderManager.shutdown()                                 RenderManager.java:2208-2213
  ├─ finished.set(true)                                  :2209
  └─ renderer.shutdown()                                 :2211

Renderer.shutdown()                                      Renderer.java:513-516
  ├─ shutdown.set(true)                                  :514
  └─ queueRedraw()                                       :515

[RenderThread] while (!shutdown.get())                   Renderer.java:310  -> keluar di :423
[RenderManagerThread] while (!finished ...)              RenderManager.java:345 -> keluar
[JOGL custom shutdown hook]                              Renderer.java:293-308
  ├─ shutdown()                                          :297
  └─ while (renderThread.isAlive()) { queueRedraw(); wait(50); }   :298-305
     (menahan shutdown native JOGL sampai render thread mati)

System.exit -> JVM shutdown hooks JOGL -> teardown native window
```

### 6.2 Jalur shutdown lain

| Pemicu | Baris | Kode |
|---|---|---|
| Batch mode selesai dengan error | `GUIFrame.java:4359` | `shutdown(0)` |
| `showErrorDialog` saat batch | `:5499` | `shutdown(1)` |
| `showErrorOptionDialog` saat batch | `:5598` | `shutdown(1)` |
| RenderManager mendeteksi flag | `RenderManager.java:493-496` | `if (GUIFrame.getShuttingDownFlag()) shutdown();` |
| Renderer fatal error | `Renderer.java:315-343` | loop `openWindows`: `glWindow.destroy()` + `frame.dispose()`, lalu `dummyDrawable.destroy()`, `sharedContext.destroy()`, `openWindows.clear()`, clear cache, `break` |
| Model terakhir ditutup | `GUIFrame.java:545-546` | `shutdown(0)` |

Flag global: `getShuttingDownFlag()` `:4422`, `shuttingDown` dideklarasikan `:177`, diinisialisasi `:330`.

### 6.3 Cacat/keanehan yang perlu dicatat (fakta, bukan opini)

1. **Tidak ada teardown per-window pada shutdown normal.** `mainRenderLoop` keluar di `:423` tanpa menyentuh `openWindows`. Hanya cabang fatal error (`:315-343`) yang melakukan `destroy()`/`dispose()`. Pada jalur normal, pembersihan diserahkan ke JVM exit + hook JOGL. Jadi menambah single-window yang harus membersihkan resource GL secara deterministik akan **memperbaiki**, bukan mempertahankan, perilaku ini.
2. **`System.exit()` melewati semua listener Swing.** `FrameBox` tidak punya hook `windowClosed` untuk dispose; `dispose()` `FrameBox.java:162` hanya menghapus dari `allInstances`. Tidak ada penyimpanan posisi terakhir saat exit — posisi hanya tersimpan bila user menggeser window (lewat `SizePosAdapter`).
3. **Dua flag shutdown berbeda** (`GUIFrame.shuttingDown` dan `RenderManager.finished` + `Renderer.shutdown`), dijembatani oleh polling di `RenderManager.java:493`. Ini race-prone tapi berfungsi karena semuanya berakhir di `System.exit`.
4. **`RunProgressBox` bisa `dispose()` di tengah jalan** (`GUIFrame.java:446`, `:2964`, dan `setShow(false)` `:534`; `dispose()`-nya sendiri `RunProgressBox.java:149-152` yang men-null singleton lewat `killInstance()` `:144-146`) lalu dibuat ulang oleh `getInstance()` — pola instance yang dipakai bergantian dengan dispose.
5. **JOGL hook bersifat global** (`NativeWindowFactory.addCustomShutdownHook`, `:293`). Bila aplikasi memakai dua konteks GL bersamaan, hook ini memblokir seluruh shutdown native, bukan hanya milik JaamSim.

---

## 7. Kopling yang harus dijaga oleh refactor apa pun

Daftar ini adalah "kontrak implisit" yang dipegang kode saat ini. Semua risiko di Bagian 8 dan 9 berakar dari sini.

| # | Kontrak | Bukti |
|---|---|---|
| K1 | Visibilitas tool window = keyword `ShowXxx` di `Simulation`, ditulis sebagai `KeywordCommand` (undoable) | `FrameBox.java:101-105` |
| K2 | Geometri tool window = `XxxPos`/`XxxSize` di `Simulation`, dengan guard `LockWindows` | `FrameBox.java:115-159` |
| K3 | Visibilitas View = `ShowWindow` di `View`; menutup window menulis `SHOWWINDOW FALSE` | `RenderManager.java:314-322` |
| K4 | Geometri View = `WindowPosition`/`WindowSize`, dengan guard `LockWindows` + `PresentationMode` | `GUIFrame.java:4152-4160`, `View.java:418` |
| K5 | Tool window tidak diciptakan dari nol tiap tampil: singleton, `EventViewer` dikecualikan (dispose/recreate) | `GUIFrame.java:4040-4045` |
| K6 | `FrameBox.allInstances` menjadi iterasi untuk refresh data tiap tick | `FrameBox.java:192-205`, dipanggil `GUIFrame.java:4458` |
| K7 | Window View dimiliki RenderThread; Swing hanya `getAWTFrame` untuk baca posisi/fokus | `Renderer.java:593-637`, `:549-566` |
| K8 | Urutan fokus/z-order: `toFront()` untuk tool, `setActiveWindow` untuk View aktif | `GUIFrame.java:4052-4053`, `CameraControl.java:396-400` |
| K9 | Iconify Control Panel menyembunyikan semua tool dan semua View | `GUIFrame.java:4029`, `:4079-4090` |
| K10 | `PresentationMode` menyembunyikan tool dan memaksimalkan View aktif | `GUIFrame.java:4029`, `:4136-4141` |
| K11 | Posisi absolut diturunkan dari tiga offset (`OSFix`, `windowOffset`, defaults) — **di NyamSiim tinggal dua** sejak Fase 2 | Bagian 5 |
| K12 | Video recorder & screenshot membaca geometri dari `GUIFrame.getWindowPosSize(v)` | `VideoRecorder.java:90-97`, `RenderManager.java:2162` |
| K13 | Geometri View dipaksa ulang dari model **tiap tick** lewat `Frame` AWT milik `RenderWindow` | `GUIFrame.java:4095-4107` (`setSize`/`setLocation` `:4103-4104`), dipanggil `:3391` dan `:400`; `RenderManager.java:2080` |

---

## 8. Opsi A — Satu `JFrame` dengan `JTabbedPane`: satu tab per window

**Ide:** `GUIFrame` menjadi satu-satunya top-level window. Setiap `FrameBox` dan setiap View menjadi tab. View tetap memakai `GLWindow`, tetapi di-host di `NewtCanvasAWT` milik container tab, bukan di `Frame` sendiri.

**Bentuk perubahan (tanpa kode, hanya arah):**

1. `RenderWindow.java:59-62` — hapus `new Frame(title)` + `setBounds`; ekspos `NewtCanvasAWT` (atau `GLWindow`) agar bisa ditambahkan ke container Swing.
2. `Renderer.createWindowImp` `:593` — buang `setVisible(true)` (`:628-634`) dan `setType(UTILITY)` (`:623`); window tidak lagi menampilkan dirinya sendiri.
3. `FrameBox` → menjadi panel (`JPanel`) + pembungkus tab; `getCloseListener`/`getSizePosAdapter` dipetakan ulang ke event tab (tab ditutup → `ShowXxx=false`; ukuran tab tidak lagi berarti).
4. `GUIFrame.updateToolVisibilities` `:4028` — diganti `selectTab(...)`; `updateToolPositionSizes` `:4056` menjadi no-op atau menyimpan lebar divider.
5. `PresentationMode` (`:4136-4141`) → `setExtendedState(MAXIMIZED_BOTH)` + sembunyikan tab bar.
6. Dialog (`ExpressionBox`, `GraphicBox`, `AboutBox`, `HelpBox`, `ExampleBox`, `FindBox`, `ListDialog`) tetap `JDialog` — modalitasnya masih dibutuhkan.

**Keuntungan:** konsep paling sederhana yang bisa dijelaskan ke user; satu taskbar entry; tidak perlu window manager baru; semua persistensi keyword tetap bisa dipakai (dipetakan ke tab); `EditBox`/`PropertyBox`/`EventViewer` sudah memakai `JTabbedPane` internal sehingga pola UI-nya sudah dikenal codebase.

### Risiko Opsi A

| # | Risiko | Mengapa (bukti) | Dampak | Mitigasi |
|---|---|---|---|---|
| A1 | **Pelanggaran threading AWT menjadi nyata** | `RenderWindow` membuat `Frame`/`NewtCanvasAWT` di RenderThread (`Renderer.java:597`, `RenderWindow.java:59-61`). Hari ini aman karena window itu mandiri. Menambahkan komponen GL ke `JTabbedPane` dari RenderThread = mutasi pohon Swing dari non-EDT | Crash intermiten, `IllegalStateException`, deadlock EDT↔RenderThread | Buat `NewtCanvasAWT` di EDT, serahkan ke RenderThread lewat handshake (`EventQueue.invokeAndWait`) sebelum `setAnimator`/`display` |
| A2 | **Tab close memicu tulis model** | `windowDestroyNotify` → `windowCleanup` → `CameraControl.windowClosing` → `ShowWindow=FALSE` (`Renderer.java:1200` → `:1160` → `CameraControl.java:368`) | Menutup tab diam-diam mengubah file model & masuk undo stack; memindah tab bisa memicu destroy | Pisahkan "tab disembunyikan" dari "window ditutup"; jangan `destroy()` GLWindow saat pindah tab, cukup `setVisible(false)`/`setAnimatable(false)` |
| A3 | **Kehilangan visibilitas simultan** | Saat ini 6 tool + N view tampil bersamaan (`GUIFrame.java:4028-4045`) | Workflow inti JaamSim (drag dari Model Builder ke View sambil melihat Property Viewer) jadi tidak mungkin dengan tab tunggal | Butuh split/dock tambahan, atau tab + panel samping tetap; ini menambah lingkup |
| A4 | **Pemilihan tab vs state model** | Tiap tick `updateControls` (`:3388`) memaksa `setVisible` sesuai keyword | Tab yang dipilih user akan "melompat" kembali tiap tick | Tab aktif harus state UI murni, dan `ShowXxx` hanya dipakai saat buka/tutup, bukan tiap tick |
| A5 | **Ukuran/aspek GL saat tab tidak aktif** | `RenderWindow.getViewableWidth` `:106-112` membaca ukuran `GLWindow`; `Renderer.java:1129` membaca surface scale | View 0×0 saat di-hide → kamera/aspect rusak, screenshot & video recorder salah ukuran (`VideoRecorder.java:90-97`) | Simpan ukuran logis terakhir per View; jangan render saat tidak terlihat; uji jalur screenshot |
| A6 | **`PresentationMode` & `LockWindows` jadi tidak bermakna** | Keduanya didefinisikan dalam hal window mengambang (`:4136-4141`, `:4154-4156`) | Fitur yang dipakai untuk demo/konferensi rusak | Definisikan ulang: presentation = fullscreen tab tunggal; lock = tab bar non-closable |
| A7 | **Persistensi posisi kehilangan makna** | `XxxPos`/`XxxSize` dan `WindowPosition` (`Simulation.java:652+`, `View.java:172`) menjadi mati | Keyword usang membingungkan; model lama memuat nilai yang diabaikan | Pertahankan input (kompatibilitas file `.cfg`) tapi abaikan saat tab mode; tambah migrasi/notice |
| A8 | **HiDPI/`OSFix` ganda** | `OSFixJFrame` (`:37-59`) + `WindowDefaults` mengkompensasi border window OS | Di Windows 10/11 offset 15px/8px bisa merusak layout tab | **GUGUR — Fase 2 menghapus `OSFix`/`OSFixJFrame` seluruhnya** |
| A9 | **`allowResizing`/`setResizable` per window hilang** | `FrameBox.java:77`, `GUIFrame.java:4169-4173`, `RenderManager.setResizable` `:2088` | Mekanisme "kunci UI saat run" hilang | Terapkan pada `setEnabled`/divider, bukan `setResizable` |
| A10 | **Registri `allInstances` berubah semantik** | `FrameBox.java:46`, `updateEntityValues` `:192`, dipanggil `GUIFrame.java:4458` | Refresh data tiap tick bisa terlewat untuk tab yang belum pernah dibuat (lazy `getInstance`) | Buat semua panel di awal, atau iterasi model bukan registri |

---

## 9. Opsi B — Satu `JFrame` "shell" dengan area kerja internal (dock/MDI) dan tab opsional

**Ide:** satu top-level window, tetapi isinya area kerja yang bisa menampung beberapa panel sekaligus. Dua varian realistis:

- **B1 (dock/`JSplitPane` + `CardLayout`):** panel dock kiri/kanan/bawah dengan tab di dalamnya; View utama di tengah.
- **B2 (MDI via `JDesktopPane` + `JInternalFrame`):** meniru window mengambang di dalam satu frame, sehingga user masih bisa melihat dua View bersamaan.

**Perbedaan esensial dari A:** geometri dan z-order tetap diurus oleh aplikasi (bukan OS), dan beberapa View bisa terlihat bersamaan. Ini menjaga dua use case yang hilang di A: (i) membandingkan dua View, (ii) drag-and-drop sambil memantau Output/Property.

**Bentuk perubahan:** sama seperti A untuk `RenderWindow` (`:59-62`) dan `createWindowImp` (`:623`, `:628-634`), ditambah layer baru "window manager internal" yang menggantikan peran OS window manager: menyimpan rect per panel, mengatur fokus, menyediakan menu Window yang benar-benar berisi daftar panel (saat ini `windowMenu` `:1236-1267` justru berisi daftar `RunManager`).

### Risiko Opsi B

| # | Risiko | Mengapa (bukti) | Dampak | Mitigasi |
|---|---|---|---|---|
| B1 | **Campuran heavyweight/lightweight** | `NewtCanvasAWT` adalah canvas heavyweight; `JInternalFrame`/`JSplitPane` lightweight (`RenderWindow.java:60`) | Artefak repaint, panel menutupi GL, clipping salah, flicker saat drag | Wajib `JFrame` + `JDesktopPane` dengan `setDoubleBuffered(false)`/`Mixing` handling, atau B1 (bukan MDI); uji di Windows + macOS + Linux |
| B2 | **Ukuran panel vs ukuran GL** | Sama seperti A5, plus resize kontinu saat divider digeser | Aspek kamera melompat, `getCurrentSurfaceScale` (`Renderer.java:1129`) tidak konsisten | Debounce resize, render ke ukuran panel sebenarnya, uji dengan `VideoRecorder` |
| B3 | **Menulis geometri ke model tiap drag divider** | `SizePosAdapter` (`FrameBox.java:115-159`) dan `CameraControl.windowMoved` (`:403`) menulis `KeywordCommand` per event | Ledakan undo stack & I/O tiap milidetik saat drag | Samakan dengan pola sekarang yang sudah membandingkan nilai lama (`FrameBox.java:151-153`), plus debounce/commit saat drag selesai |
| B4 | **Risiko A2 tetap ada, bahkan lebih besar** | MDI sering destroy/recreate komponen saat "minimize"/"close" internal | `ShowWindow=FALSE` tertulis tanpa niat user | Sama seperti A2, plus: `JInternalFrame` close harus eksplisit ke keyword, bukan otomatis dari komponen |
| B5 | **Kompleksitas state baru** | Sekarang state ada di 2 tempat (model keyword + OS). Opsi B menambah tempat ketiga (rect internal) | Bug sinkronisasi sulit direproduksi | Definisikan satu sumber kebenaran (model) dan satu cache UI; tulis unit test untuk mapping |
| B6 | **`PresentationMode` penuh layar** | `:4136-4141` memaksa View aktif menutupi area lain | Perlu jalur khusus "hide semua chrome" | Layanishkan sebagai mode eksklusif: satu panel, tanpa dock, `MAXIMIZED_BOTH` |
| B7 | **Aksesibilitas & keyboard** | Sekarang OS menangani Alt-Tab, snapping, multi-monitor (`WindowDefaults` `:40-65` menghitung kolom dari layar) | User kehilangan window snapping & multi-monitor | Sediakan layout preset, dan izinkan "pop out" ke window OS asli sebagai escape hatch |
| B8 | **Beban perubahan jauh lebih besar** | Menyentuh `GUIFrame` (5781 baris, 15 referensi `FrameBox.`), `RenderManager` (82KB), `Renderer` (54KB) | Regresi luas, review sulit | Bertahap: (1) panel-ifikasi `FrameBox`, (2) container dock, (3) MDI opsional; masing-masing bisa dirilis sendiri |
| B9 | **`getOpenWindowIDs`/`getAWTFrame` jadi tidak akurat** | `RenderManager.java:2050`, `:2080`, `Renderer.java:528`, `:549` dipakai untuk screenshot, popup menu (`:593`), cek bounds klik (`:1974`) | Klik kanan/picking salah window | Ganti identitas "window" menjadi "view ID" sebagai kunci, bukan ID window native |

---

## 10. Perbandingan dan rekomendasi

| Kriteria | Opsi A (tab) | Opsi B (dock/MDI) |
|---|---|---|
| Ukuran perubahan | Sedang (2 file inti + 7 subclass `FrameBox`) | Besar (semua di A + layer window manager baru) |
| Risiko teknis tertinggi | Threading EDT vs RenderThread (A1), tab-close menulis model (A2) | Heavyweight/lightweight mixing (B1), geometri per-drag (B3) |
| Kehilangan kemampuan | View bersamaan, drag sambil melihat panel lain (A3) | Snap/multi-monitor OS (B7) |
| Kesesuaian dengan desain sekarang | Tinggi — keyword model bisa dipetakan 1:1 ke tab | Sedang — butuh model state ketiga |
| Reversibilitas | Tinggi (bisa di balik feature flag) | Rendah |

**Rekomendasi:** Opsi A lebih dulu, dengan dua prasyarat yang tidak boleh ditawar:

1. **Perbaiki kepemilikan thread dulu.** Pindahkan konstruksi komponen AWT/Swing di `RenderWindow` (`:59-61`) ke EDT, dengan RenderThread hanya memegang `GLWindow`. Tanpa ini, A1 akan muncul sebagai bug acak yang sangat mahal.
2. **Pisahkan "terlihat" dari "terbuka".** Jangan biarkan `destroy()` GLWindow dipanggil saat pindah tab, karena jalur `windowCleanup` → `CameraControl.windowClosing` (`Renderer.java:1160` → `CameraControl.java:368`) menulis `ShowWindow=FALSE` ke model. Ini juga sekaligus memperbaiki keanehan di Bagian 6.3 butir 1.

Opsi B sebaiknya dipertimbangkan hanya jika hasil wawancara user menunjukkan bahwa melihat dua View bersamaan adalah kebutuhan inti. Jika ya, B1 (dock) lebih aman daripada B2 (MDI) karena MDI hampir pasti menabrak B1 (heavyweight GL di dalam `JInternalFrame`).

---

## 11. Verifikasi yang disarankan sebelum menyentuh kode (semua read-only)

1. **Telusuri pemakaian nyata tiap window** — berapa kali `RunProgressBox` vs `PropertyBox` dibuka; apakah `EventViewer` benar-benar perlu (ia satu-satunya yang di-`dispose()`).
2. **Uji jalur non-window yang bergantung pada geometri**: `VideoRecorder` (`VideoRecorder.java:90-97`), screenshot (`RenderManager.java:2162`), `graphicsDebug`/`setWindowDebugInfo` (`Renderer.java:645`).
3. **Konfirmasi `RenderFrame` benar-benar mati** — hanya muncul di file-nya sendiri.
4. **Inventaris pemakaian `getAWTFrame`/`getOpenWindowIDs`** — ini yang akan pecah bila konsep "window" dihapus: `RenderManager.java:2050`, `:2058`, `:2080`, `:2089`, `:1974`, `:593`, `Renderer.java:528`, `:549`.
5. **Cek `NativeWindowFactory.addCustomShutdownHook`** (`Renderer.java:293`) — pastikan single window tidak membuat hook terpanggil dua kali.

---

## Lampiran: peta file kunci

| File | Baris | Peran windowing |
|---|---|---|
| `ui/GUIFrame.java` | 5781 → **5821** | Control Panel: pembuat, pengatur visibilitas/posisi semua tool & View, pemilik alur shutdown. Fase 1: blok look and feel + `selectLookAndFeelClass()`. Fase 2: `extends JFrame`, 3 `OSFix.get()` dibuang |
| `ui/FrameBox.java` | 218 → **219** | Base tool window: registri, CloseListener→keyword, SizePosAdapter→keyword. Fase 2: `extends JFrame` + 3 signature `OSFixJFrame`→`JFrame` |
| ~~`ui/OSFixJFrame.java`~~ | ~~61~~ | **dihapus di Fase 2** — koreksi offset border OS, no-op di Linux |
| ~~`ui/OSFix.java`~~ | ~~59~~ | **dihapus di Fase 2** — konstanta offset per OS, no-op di Linux |
| `basicsim/NyamSiimPrefs.java` | **221** (baru) | Preferensi XDG + pilihan look and feel (Fase 1) |
| `ui/RunProgressBox.java` | 220 | Satu-satunya `JFrame` di luar `FrameBox` |
| `render/RenderWindow.java` | 190 | `Frame` + `GLWindow` + `NewtCanvasAWT` per View |
| `render/Renderer.java` | 2039 | Pemilik `openWindows`, create/close/destroy, render loop, JOGL shutdown hook |
| `controllers/RenderManager.java` | 2540 | Jembatan View↔window, `windowClosed`→keyword |
| `controllers/CameraControl.java` | 501 | `WindowInteractionListener`: `windowClosing`, `windowMoved`, `windowGainedFocus` |
| `basicsim/Simulation.java` | 1492 | Keyword `ShowXxx`, `XxxPos/Size`, `LockWindows`, `PresentationMode`, `ControlPanelWidth` |
| `basicsim/WindowDefaults.java` | 66 | Konstanta layout kolom/tinggi |
| `Graphics/View.java` | 532 | Keyword `ShowWindow`, `WindowPosition`, `WindowSize`; `createWindow`/`closeWindow` via `GUIListener` |
| `basicsim/GUIListener.java` | 35 | Kontrak `createWindow`/`closeWindow`/`allowResizing` |

---

## 12. Improve atau rebuild? (diukur, bukan dikira)

Diukur pada 2026-12-09 terhadap `master` upstream (`api.github.com/repos/jaamsim/jaamsim`).

### 12.1 Ukuran yang harus dipertaruhkan

| Ukuran | Nilai | Cara ukur |
|---|---|---|
| Seluruh source | 549 file `.java`, 125.287 baris | `find`+`cat` `src/main/java` |
| Lapisan UI (`ui`+`render`+`controllers`) | 103 file, **32.896 baris** | sama |
| `GUIFrame.java` | 5.781 baris | `wc -l` |
| …di antaranya **logika windowing inti** | **±247 baris** (`:365-402`, `:528-549`, `:4008-4180`, `:4420-4433`) | penelusuran Bagian 4–6 |
| …menu + toolbar + action | 847 baris (`:554-1400`) | sama |
| 7 tool window (`EntityPallet` 343, `EditBox` 631, `ObjectSelector` 603, `OutputBox` 334, `PropertyBox` 314, `LogBox` 112, `EventViewer` 757) | **3.094 baris** | `wc -l` |
| Drag-and-drop (`EntityPallet`, 22 rujukan `DragGesture`/`Transferable`/`DataFlavor`) | harus direproduksi bila rebuild | `grep -c` |
| Test yang menyentuh UI | **0 dari 61** file test | `grep -rl "GUIFrame\|FrameBox\|RenderWindow\|RenderManager" src/test/java` = 0 |

### 12.2 Kopling keluar dari lapisan UI (jauh lebih kecil dari dugaan)

`GUIFrame.` dirujuk 364× dan `FrameBox.` 67× di seluruh `src/main/java`, **tetapi hanya 66 rujukan yang berasal dari luar paket `ui`**: `controllers` 47, `basicsim` 13, `Graphics` 3, `render` 2, `Commands` 1.

Dari 47 rujukan `controllers`, hampir semuanya **bukan** windowing:

| Method | Jumlah | Windowing? |
|---|---|---|
| `GUIFrame.getInstance` | 19 | tidak (gerbang ke method lain) |
| `GUIFrame.updateUI` | 10 | tidak |
| `GUIFrame.getJaamSimModel` | 7 | tidak |
| `FrameBox.setSelectedEntity` | 6 | tidak (seleksi entity) |
| `invokeUndo/Redo/Copy/Paste/Open/Save/Find/Help/Exit/…` | 14 (keyboard shortcut dari View 3D) | tidak |
| `getWindowPosSize` 2, `setWindowPosSize` 1, `isIconified` 1 | **4** | **ya** |
| `getShuttingDownFlag` 1, `registerCallback` 1, `isOptionalGraphics` 1, `showLocatorPosition` 1, `invokeErrorDialog` 1 | 5 | sebagian |

Artinya: **kontrak UI ke seluruh mesin simulasi sudah sempit.** Ia bahkan sudah diabstraksikan di `basicsim/GUIListener.java:21-35` (13 method, termasuk `createWindow` `:29` / `closeWindow` `:30` / `allowResizing` `:31`), dan ada 30 tempat yang menoleransi UI bernilai `null` karena **mode headless sudah ada**: `GUIFrame.java:4290` `if (!headless)`.

### 12.3 Kecepatan upstream — faktor penentu

Repo sangat aktif: **362 commit dalam 12 bulan terakhir**, rilis hampir bulanan (`v2026-05` 2026-07-06, `v2026-06` 2026-10-13, `v2026-07` 2026-10-21, `v2026-08` 2026-10-29, `v2026-09` 2026-11-23), `pushed_at` 2026-12-09.

Churn per file dalam 12 bulan terakhir:

| File | Commit | Status |
|---|---|---|
| `ui/GUIFrame.java` | **51** | panas — file yang akan dirombak total bila rebuild |
| `controllers/RenderManager.java` | **34** | panas |
| `Graphics/View.java` | **31** | panas — keyword windowing ada di sini |
| `basicsim/Simulation.java` | 7 | sedang |
| `render/Renderer.java` | 4 | dingin |
| `ui/FrameBox.java` | 3 | dingin |
| `render/RenderWindow.java` | **0** | **beku** — pemilik `new Frame` + `NewtCanvasAWT` |
| `ui/EditBox.java` | **0** | beku |

Pola ini kebetulan sangat menguntungkan: **kode yang menyebabkan masalah windowing (`RenderWindow`, `FrameBox`, `Renderer`) justru beku/dingin, sedangkan kode yang harus ditulis ulang bila rebuild (`GUIFrame`, `RenderManager`, `View`) adalah yang paling panas di repo.**

### 12.4 Kesimpulan

> **Catatan (ditambahkan kemudian):** Bagian 12 ditulis dengan asumsi NyamSiim harus tetap sinkron dengan upstream. Asumsi itu **dibatalkan** oleh pemilik proyek — lihat **Bagian 13** untuk keputusan final. Angka-angka pengukuran di 12.1–12.3 tetap valid; yang berubah adalah bentuk pekerjaannya (pola *strangler* + disiplin merge → improve destruktif in-place).

**Improve — tetapi bukan "improve in place" pada `GUIFrame`. Pakai pola strangler: sisipkan lapisan baru di seam yang beku, biarkan file panas nyaris tak tersentuh.**

Alasan, berurutan dari yang paling menentukan:

1. **Skala masalah vs skala rombakan tidak sebanding.** Cacatnya ±247 baris logika windowing; rebuild UI berarti menulis ulang 32.896 baris, termasuk 3.094 baris tool window, 847 baris menu/toolbar, drag-and-drop, clipboard/undo, dan 9 alur `JFileChooser`.
2. **Tidak ada jaring pengaman.** 0 dari 61 test menyentuh UI. Rebuild berarti memverifikasi 32.896 baris secara manual — risiko sama, permukaan jauh lebih besar.
3. **Fork = berhenti menerima upstream.** 362 commit/tahun, dan 51 di antaranya tepat di `GUIFrame.java`. Rebuild UI mengubah konflik merge menjadi divergensi permanen, sementara nilai JaamSim yang sebenarnya (engine `input` 75 file, `ProcessFlow` 45, `ProbabilityDistributions` 23, `events`, `units`) terus bergerak.
4. **Seam-nya sudah ada dan sudah terbukti.** `GUIListener` (13 method) + mode headless (`GUIFrame.java:4290`) membuktikan mesin bisa hidup dengan UI apa pun, bahkan tanpa UI. Menambah implementasi `GUIListener` kedua adalah langkah yang sah secara arsitektur, bukan perombakan.
5. **Dua prasyarat di Bagian 10 tetap harus dikerjakan apa pun pilihannya** (EDT ownership di `RenderWindow.java:59-61`; pisahkan "terlihat" dari "terbuka"). Keduanya kecil dan berada di file beku → risiko konflik merge mendekati nol.

### 12.5 Urutan kerja yang disarankan (tetap tanpa mengubah kode sampai disetujui)

| Fase | Isi | File tersentuh | Risiko konflik upstream |
|---|---|---|---|
| 0 | Prasyarat: konstruksi AWT/Swing pindah ke EDT; pisahkan visible vs open | `render/RenderWindow.java` (beku), `render/Renderer.java:593-637` (dingin) | sangat rendah |
| 1 | Ekstrak isi tiap `FrameBox` menjadi `JPanel` yang bisa di-host dua cara (frame mandiri **atau** tab), tanpa mengubah perilaku | `ui/FrameBox.java` (dingin) + 7 subclass | rendah–sedang |
| 2 | Tambah `WindowHost`/`TabbedWindowHost` sebagai **file baru** di balik seam `GUIListener`; aktifkan lewat flag | file baru; `GUIFrame.java` hanya ±4 rujukan windowing (`:4008-4180`) | sedang (hanya blok 247 baris) |
| 3 | View masuk tab (butuh Fase 0); `updateViewVisibilities` `:4073-4093` & `updateViewSizeLocation` `:4095-4107` dipetakan ke tab | `GUIFrame.java`, `RenderManager.java` (panas) | tinggi — kerjakan paling akhir, satu rilis upstream sekali |
| 4 | Hentikan penulisan `XxxPos`/`XxxSize` (`FrameBox.java:115-159`), pertahankan input-nya untuk kompatibilitas `.cfg` | `FrameBox.java`, `Simulation.java`, `View.java` | sedang |

Disiplin agar tetap bisa merge bulanan: **jangan pernah menulis ulang `GUIFrame.java`**; tambah file baru, dan batasi edit di file panas pada blok windowing saja. *(Digantikan oleh Bagian 13.4 — kewajiban merge bulanan tidak berlaku untuk NyamSiim.)*

### 12.6 Kapan jawaban ini berbalik menjadi rebuild

Rebuild hanya masuk akal bila salah satu ini benar:

- **Target produknya bukan Swing desktop** (web/Electron/JavaFX, kolaboratif multi-user). Maka yang di-rebuild adalah *presentation* saja, dan JaamSim dipertahankan sebagai **engine headless** — jalur ini sudah didukung (`GUIFrame.java:4290`, `GUIListener` boleh `null`). Ini tetap bukan "rebuild JaamSim".
- **Tidak lagi peduli sinkronisasi upstream** dan siap menanggung 32.896 baris tanpa test.
- Kebutuhan UI melampaui model "keyword = state window" sampai fondasi `Simulation`/`View` harus diganti — di titik itu yang berubah adalah model input, bukan windowing.

---

## 13. Keputusan final untuk NyamSiim (pribadi, Debian, desktop, tanpa kewajiban sinkron upstream)

Konstrain yang dinyatakan pemilik proyek: **NyamSiim = JaamSim yang dipersonalkan untuk Debian, pemakaian pribadi, target desktop, dan tidak harus mengikuti upstream.** Bagian ini menyesuaikan kesimpulan Bagian 12 dengan konstrain itu.

### 13.1 Apa yang berubah dari Bagian 12

| Argumen Bagian 12 | Status sekarang |
|---|---|
| #1 Skala masalah ±247 baris vs 32.896 baris UI | **tetap berlaku, kini dominan** |
| #2 Tidak ada test UI (0 dari 61) | **tetap berlaku, kini dominan** |
| #3 Fork = kehilangan 362 commit/tahun upstream | **gugur** — sinkronisasi bukan tujuan |
| #4 Seam `GUIListener` + headless sudah ada | tetap berlaku, tapi tidak lagi wajib dipakai |

Konsekuensi langsung: pola *strangler* (lapisan paralel `WindowHost` + feature flag + disiplin merge bulanan) **tidak diperlukan lagi**. Overhead itu ada hanya untuk menjaga agar bisa merge dengan upstream. Tanpa kewajiban itu, bentuk kerja yang benar adalah:

> **Improve — secara destruktif dan in-place.** Fork keras, lalu pangkas dan rombak langsung, dengan syarat aplikasi tetap bisa dijalankan pada setiap langkah.

**Rebuild tetap ditolak**, dengan alasan yang justru menguat untuk proyek pribadi: satu-satunya sumber daya yang langka di proyek pribadi adalah waktu. Menulis ulang 3.094 baris tool window + 847 baris menu/toolbar + drag-and-drop + clipboard/undo, tanpa satu pun test, berarti berbulan-bulan kerja yang menghasilkan **aplikasi yang sama seperti hari ini** — bukan single-window, bukan lebih personal, hanya sama dengan risiko baru.

Satu penyesalan yang harus dicegah: karena upstream dilepas, **tag commit asal** (`0165d597b3503d8997f56d3ad74cb511a7cd9aac`, rilis `v2026-09`) sebagai `upstream-base`, dan simpan remote-nya. Ini memungkinkan cherry-pick perbaikan tertentu di kemudian hari tanpa harus merge.

### 13.2 Hadiah khusus Linux: satu dari tiga lapis offset hilang dengan sendirinya

Ini temuan paling menguntungkan untuk NyamSiim — **dan sudah dieksekusi di Fase 2**
(lihat [`nyamsiim-changes.md`](nyamsiim-changes.md)); kode di bawah menggambarkan kondisi
upstream sebelum penghapusan. `OSFix` hanya aktif di Windows:

```java
// ui/OSFix.java:26-38
switch (OS_NAME) {
    case "Windows 10": case "Windows 11":
        fix = new OSFix(-7, 0, 15, 8);   // :32
        break;
    default:
        fix = new OSFix(0, 0, 0, 0);     // :35  <- Debian masuk sini: IDENTITAS
        break;
}
```

Artinya di Debian **seluruh lapisan koreksi OS adalah no-op**: 24 rujukan `OSFix` di 4 file (`ui/OSFixJFrame.java` 7, `ui/GUIFrame.java` 7, `ui/OSFix.java` 6, `ui/FrameBox.java` 4) tidak melakukan apa pun. `isWindows()` hanya punya **satu** call site: `ui/GUIFrame.java:301`.

Dampak pada rencana single-window:

- Rantai tiga lapis di **Bagian 5** menyusut menjadi dua lapis (`windowOffset` + `WindowDefaults`).
- Risiko **A8** (HiDPI/`OSFix` ganda merusak layout tab) **hilang seluruhnya**.
- `OSFixJFrame` bisa dihapus dan `FrameBox extends JFrame` langsung; `OSFixJFrame.setLocation/getLocation/setSize/getSize` (`:37-59`) yang menimpa 4 method `JFrame` tidak perlu lagi ditaklukkan saat memindahkan tool window ke tab.

### 13.3 Personalisasi Debian yang murah (di luar windowing, tapi sepadan)

| # | Temuan | Bukti | Aksi untuk NyamSiim |
|---|---|---|---|
| D1 | Di Linux, look-and-feel jatuh ke Metal (cross-platform), bukan GTK | `ui/GUIFrame.java:301-304`: `if (OSFix.isWindows()) setLookAndFeel(getSystemLookAndFeelClassName()) else getCrossPlatformLookAndFeelClassName()` | Pakai GTK/system L&F → tampilan menyatu dengan tema Debian |
| D2 | Preferensi disimpan lewat `java.util.prefs` node `com.jaamsim.ui.GUIFrame` | `basicsim/JaamSimModel.java:1328-1339` (`setPreferenceFolder` `:1341-1344`) | Di Linux ini menulis ke `~/.java/.userPrefs/`. Pindahkan ke XDG (`$XDG_CONFIG_HOME/nyamsiim/`) |
| D3 | Fallback folder config = direktori kerja saat ini | `JaamSimModel.java:1338` `new File(".").getAbsolutePath()` | Di bawah launcher `.desktop`, cwd sering `/` atau `$HOME` → dialog Open/Save nyasar. Ganti fallback ke folder dokumen/model |
| D4 | **Layout window awal adalah DATA, bukan kode** | `src/main/resources/resources/inputs/default.cfg` (52 baris): `ShowModelBuilder` `:17`, `ShowObjectSelector` `:18`, `ShowInputEditor` `:19`, `ShowOutputViewer` `:20`, `ShowPropertyViewer` `:21`, `ShowLogViewer` `:22`, `View1 ShowWindow` `:39` | Tempat mendeklarasikan **himpunan tab default** NyamSiim — bisa diutak-atik tanpa kompilasi, dan ini titik awal eksperimen Opsi A yang paling murah |
| D5 | Palette dimuat dari resource | `src/main/resources/resources/inputs/autoload.cfg` (`Include units.inc`, `sim.inc`, `displayModels.inc`, `probabilityDistributions.inc`, `basicObjects.inc`, `processFlow.inc`, …) | Buang palette yang tidak dipakai → startup lebih cepat, memori lebih kecil |
| D6 | 93 file contoh `.cfg` ikut ter-bundle | `find src/main/resources -name '*.cfg'` = 93 | Pangkas; `ExampleBox` (`ui/ExampleBox.java:64`) tetap berfungsi dengan sisa contoh |
| D7 | Build Ant, Java 17 + multi-release 25 | `build.xml`: `release="17"` `:61` & `:87`, `release="25"` `:73`, `Main-Class com.jaamsim.ui.GUIFrame` `:117` & `:130` | Cukup JDK 17+ untuk build utama; `src/main/java25/com/jaamsim/events/EventManager.java` hanya untuk runtime Java 25 |
| D8 | Artefak Windows-only | `build.xml` target `exe` `:155-168` (`exe4jc`), `make/JS64.exe4j`, `make/JaamSim-48px.ico` | Hapus |
| D9 | Natives JOGL untuk semua OS ikut ter-bundle | `jar/`: `jogl-all-natives-{windows-amd64,macosx-universal,freebsd-amd64,linux-amd64,linux-aarch64,linux-armv6hf}.jar` + `gluegen-rt-natives-*` | Untuk Debian cukup `linux-amd64` (+ `linux-aarch64` bila pakai ARM). `build.xml:139-152` men-zip semuanya → pangkas |
| D10 | Belum ada kemasan Linux | tidak ada `.desktop`/launcher di repo | Tambahkan: `/usr/share/nyamsiim/` + script launcher + `nyamsiim.desktop`, atau `jpackage --type deb` |

D1–D3 dan D8–D10 semuanya **tidak menyentuh windowing** dan bisa dikerjakan lebih dulu sebagai "kemenangan cepat" yang membuat aplikasi terasa milik sendiri.

### 13.4 Urutan kerja NyamSiim (menggantikan tabel 12.5)

| Fase | Isi | Alasan urutan |
|---|---|---|
| **0** | Fork + tag `upstream-base` di `0165d597`; bersihkan D8/D9/D6/D5; pastikan `ant jar` jalan di Debian | Memperkecil pohon sebelum dirombak |
| **1** | Kemenangan cepat Linux: D1 (GTK L&F), D2/D3 (XDG + fallback folder) | Tidak bergantung windowing; langsung terasa |
| **2** | **Hapus `OSFix` + `OSFixJFrame`** (13.2); `FrameBox extends JFrame` — **selesai** | Menghilangkan satu lapis kompleksitas geometri *sebelum* refactor window |
| **3** | Prasyarat threading: konstruksi AWT/Swing `render/RenderWindow.java:59-61` pindah ke EDT; pisahkan "terlihat" dari "terbuka" (jangan `destroy()` saat hide) | Tanpa ini, Opsi A menghasilkan bug acak (risiko A1/A2). Boleh destruktif karena `RenderWindow` beku dan tidak ada kewajiban merge |
| **4** | `FrameBox` → panel: ekstrak isi 7 subclass (`EntityPallet` 343, `EditBox` 631, `ObjectSelector` 603, `OutputBox` 334, `PropertyBox` 314, `LogBox` 112, `EventViewer` 757 baris) menjadi `JPanel` | Kerja mekanis, satu subclass per commit, aplikasi tetap jalan |
| **5** | `JTabbedPane` di `GUIFrame`; ganti `updateToolVisibilities` `:4028-4046` dan `updateToolPositionSizes` `:4056-4065` | Sekarang tidak perlu feature flag |
| **6** | View masuk tab (butuh Fase 3); petakan `updateViewVisibilities` `:4073-4093` + `updateViewSizeLocation` `:4095-4107` | Bagian tersulit, dikerjakan setelah tool window stabil |
| **7** | Berhenti menulis `XxxPos`/`XxxSize` (`FrameBox.java:115-159`); pindahkan deklarasi tab ke `default.cfg` (D4); pertahankan input-nya agar `.cfg` lama tetap terbaca | Menyederhanakan model state |
| **8** | Opsional: buang multi-model (`runManagerList`) bila tidak dipakai → alur shutdown `:532-549` dan `Window menu` `:1236-1267` menyusut drastis | Hanya bila benar-benar satu model per sesi |

### 13.5 Satu kewajiban baru karena tidak ada upstream

Karena 0 dari 61 test menyentuh UI (12.1), dan tidak ada lagi komunitas yang akan menangkap regresi, **buat harness verifikasi sendiri lebih dulu, sebelum Fase 3.** Kabar baiknya: karena visibilitas window = keyword model (Bagian 4.1), perilaku window bisa diuji **tanpa display** — mode `-headless` sudah ada (`ui/GUIFrame.java:4290`, 30 null-guard di seluruh source). Pola uji yang paling murah: jalankan model lewat `InputAgent`, eksekusi `KeywordCommand ShowXxx`, lalu assert keadaan model — persis yang dilakukan `FrameBox.CloseListener` (`ui/FrameBox.java:101-105`) dan `RenderManager.windowClosed` (`controllers/RenderManager.java:314-322`) hari ini.

---

## 14. Fase 0-2: dikerjakan

Rincian lengkap ada di [`nyamsiim-changes.md`](nyamsiim-changes.md); bagian ini hanya
menandai apa yang sudah terjadi agar rencana di 13.4 tidak dibaca sebagai seluruhnya
masih di depan.

| Fase (13.4) | Status | Ringkasan |
|---|---|---|
| **0** fork + vendor + bersihkan non-Linux | **selesai** | `src/`, `jar/` (7 jar, natives Linux saja), `build.xml`, `LICENSE` di-vendor dari `0165d597`. `make/` (exe4j + `.ico`), target `exe`, properti `make.dir`, dan 6 jar natives Windows/macOS/FreeBSD/ARM-32 dibuang; 8 `zipfileset` terkait dihapus. Tambahan: target `run`, dan `src/main/java25` (`release="25"`) kini **dilewati otomatis** bila JDK < 25 — tanpa ini `ant jar` gagal di Debian yang JDK-nya 17/21. |
| **1** kemenangan cepat Linux | **selesai** | D1: look and feel GTK jadi default, bisa dipilih lewat `-Dnyamsiim.laf=gtk\|system\|metal\|<class>` (`GUIFrame.java` blok static + `selectLookAndFeelClass()`). D2/D3: preferensi pindah ke `$XDG_CONFIG_HOME/nyamsiim/preferences.properties` dengan fallback baca ke node `java.util.prefs` lama, dan fallback folder bukan lagi cwd (`NyamSiimPrefs.java`, baru; `JaamSimModel.getPreferenceFolder`/`setPreferenceFolder` kini mendelegasi). Ditambah launcher `nyamsiim`, `packaging/{install.sh,nyamsiim.desktop,nyamsiim.png}`, `UPSTREAM.md`, `.gitignore`. |
| **2** hapus `OSFix` + `OSFixJFrame` | **selesai** | lihat 13.2 — di Debian seluruh lapisan ini no-op, jadi pemangkasan murni. `OSFix.java` (59 baris) + `OSFixJFrame.java` (61 baris) dihapus; `FrameBox extends JFrame` (+import baru, 3 signature `OSFixJFrame`→`JFrame`); `GUIFrame extends JFrame` dan 3 `OSFix fix = OSFix.get()` dibuang. Rantai geometri tiga lapis → dua lapis, risiko **A8 gugur**. `src/main/java` 549→548 file. **Perilaku di Linux identik** — semua aritmetika yang dihapus bernilai nol. |
| **3** prasyarat threading (EDT + visible vs open) | **selesai** | Bagian 10 prasyarat 1 dan 2. Hide ≠ destroy: `RenderManager.hideWindow` + `hiddenWindows` + `Renderer.setWindowVisibility`; render loop lewati window hidden. Konstruksi AWT `RenderWindow` pindah ke EDT via `invokeLater` (bukan `invokeAndWait` — deadlock dengan `Future.get` di ExampleBox/GraphicBox), getter geometri null-safe. Rincian: `nyamsiim-changes.md` Fase 3 |
| **4** `FrameBox` → panel | **selesai (7/7)** | tujuh panel baru (`LogBoxPanel`, `PropertyBoxPanel`, `OutputBoxPanel`, `EntityPalletPanel`, `ObjectSelectorPanel`, `EditBoxPanel`, `EventViewerPanel`); pola: panel memegang seluruh konten tanpa API window, shell tipis memegang singleton/keyword/judul. Tiga pemakai luar dialihkan ke panel (`ExampleBox`, `CellEditor`, `RunManager`). Rincian dan status 7 subclass: `nyamsiim-changes.md` Fase 4 |
| **5** `JTabbedPane` di `GUIFrame` | belum | ganti `updateToolVisibilities`/`updateToolPositionSizes` |
| **6** View masuk tab | belum | bagian tersulit |
| **7** setop tulis `XxxPos`/`XxxSize`; tab dideklarasikan di `default.cfg` | belum | `default.cfg:17-22`, `:39` masih utuh sengaja |
| **8** buang multi-model | belum | opsional |

**Yang perlu diketahui sebelum Fase 3:** `ant jar` sudah dijalankan di mesin Debian
(2026-12-09). Hasilnya: **kompilasi Java lolos** — 550 file (549 upstream + `NyamSiimPrefs.java`)
terkompilasi dengan `javac release="17"`, termasuk seluruh perubahan Fase 1, dan deteksi
`skip.java25` terbukti bekerja. Satu bug sintaks Ant ditemukan: atribut `if`/`unless` pernah
dipakai pada `<echo>` dan `<javac>`, padahal Ant hanya mendukungnya pada `<target>`
(`build.xml:84: echo doesn't support the "if" attribute`); sudah diperbaiki dengan memindahkan
pemilihan bersyarat ke level target. Di sandbox (tanpa JDK/Ant/display) verifikasi yang dilakukan:
612/612 file `.java` lolos parser Java, `build.xml` well-formed + tidak ada `if`/`unless` di luar
`<target>` + semua `depends` ada + simulasi semantik Ant untuk JDK 1.8–26, `sh -n` + `dash -n`
untuk kedua script, launcher diuji gagal rapi tanpa jar, dan `diff -rq` terhadap upstream.
Yang masih belum terverifikasi: pembentukan jar, `ant run`, `ant test`, dan tampilan GTK.
Rincian: `docs/nyamsiim-changes.md` bagian *Status verifikasi build*.

Di sandbox (tanpa JDK) Fase 2 diverifikasi dengan: 610/610 file `.java` lolos parser
(612 − 2 file dihapus), `grep -rn "OSFix"` di `src/`/`build.xml`/`packaging/`/`nyamsiim`
menyisakan nol rujukan kode, tidak ada identifier `fix`/`isWindows` yatim, tidak ada
import yatim di kedua file yang diubah, `super()`/`super("…")` di `GUIFrame` dan tujuh
subclass `FrameBox` cocok dengan ctor `JFrame`, `OSFixJFrame` tidak dipakai sebagai
tipe variabel/parameter di tempat lain, dan `IntegerVector.addAt(0, i)` dikonfirmasi
sebagai no-op (`datatypes/IntegerVector.java:147-149`).

**Build kedua (2026-12-09, setelah Fase 2) — tiga kesimpulan penting untuk Fase 3+:**

1. **`ant jar` selesai dan `ant run` menjalankan aplikasi.** Look and feel GTK
   terbukti aktif (`Gtk-WARNING … 'overflow' is not a valid property name` berasal
   dari parser CSS tema Debian, bukan dari kode NyamSiim). Jadi D1 terverifikasi
   sampai tingkat "GTK benar-benar dimuat".
2. **Aplikasi mati karena class basi, bukan karena kode Fase 2:**
   `java.lang.VerifyError … 'com/jaamsim/ui/EntityPallet' is not assignable to
   'com/jaamsim/ui/OSFixJFrame'`. `<javac>` Ant hanya membandingkan timestamp
   sumber vs `.class`, jadi tujuh subclass `FrameBox` yang memanggil
   `getSizePosAdapter(this, …)` tidak ikut dikompilasi ulang ketika signature
   parameternya berubah dari `OSFixJFrame` ke `JFrame`; `OSFixJFrame.class` juga
   tetap tertinggal di `build/classes` karena Ant tidak menghapus `.class` yang
   sumbernya dihapus. `build.xml` sudah diperbaiki permanen: `compile` kini
   `depends="clean-classes,…"` dan `compile-test` `depends="clean-testclasses,jar"`,
   jadi output selalu dikosongkan sebelum javac (`-Dincremental=true` untuk build
   cepat, `ant rebuild` untuk bersih total).
3. **Ini pelajaran langsung untuk Fase 4-6.** Fase-fase itu mengubah signature dan
   superclass dalam jumlah besar (`FrameBox` → `JPanel`, `RenderWindow` → komponen
   ringan) dan menghapus file. Setiap perubahan seperti itu **wajib** diikuti build
   bersih; gejala class basi muncul sebagai `VerifyError`/`NoSuchMethodError`/
   `AbstractMethodError` saat runtime, bukan sebagai error kompilasi — jadi mudah
   disalahartikan sebagai bug refactor. `ant test` masih belum terverifikasi.

**Nomor baris di dokumen ini:** semua rujukan `file:baris` pada Bagian 1-13 mengacu pada
upstream `0165d597`. Setelah Fase 1 + Fase 2 pergeserannya tidak seragam, jadi untuk Fase 3+
pakai tabel ini (diukur langsung terhadap HEAD, bukan diperkirakan):

| Landmark di `ui/GUIFrame.java` | upstream | NyamSiim | geser |
|---|---|---|---|
| deklarasi class | `:166` | `:166` | 0 |
| `getPreferredSize()` | `:475` | `:516` | +41 |
| `createInstance()` | `:484` | `:526` | +42 |
| `close()` | `:532` | `:574` | +42 |
| `updateToolVisibilities` | `:4028` | `:4070` | +42 |
| `setFrameVisibility` | `:4048` | `:4090` | +42 |
| `updateToolPositionSizes` | `:4056` | `:4098` | +42 |
| `updateViewVisibilities` | `:4073` | `:4115` | +42 |
| `updateViewSizeLocation` | `:4095` | `:4137` | +42 |
| `createWindow(View)` | `:4117` | `:4159` | +42 |
| `getWindowPosSize(View)` | `:4130` | `:4172` | +42 |
| `setWindowPosSize(...)` | `:4152` | `:4193` | +41 |
| `allowResizing` | `:4169` | `:4209` | +40 |
| `main(String[])` | `:4192` | `:4232` | +40 |
| `shutdown(int)` | `:4425` | `:4465` | +40 |

Aturan praktisnya: sisipan Fase 1 (+40) berlaku sejak baris ~372; komentar Fase 2 menambah
+1 di `:391` dan +1 di `getPreferredSize`; pengurangan Fase 2 (−1 di `getWindowPosSize`,
−1 di `setWindowPosSize`) berlaku sejak titik masing-masing. Total `GUIFrame.java` tetap
5821 baris (4 baris kode keluar, 4 baris komentar masuk). `ui/FrameBox.java` 218 → 219
(import `javax.swing.JFrame` baru di `:30`, jadi rujukan `FrameBox` di atas baris 29 geser +1).
`basicsim/JaamSimModel.java` berkurang 7 baris di sekitar `:1328`. File lain tidak berubah.
