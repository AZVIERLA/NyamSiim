/*
 * NyamSiim - personal JaamSim build for Debian
 * Copyright (C) 2026 NyamSiim contributors
 *
 * Derived from JaamSim Discrete Event Simulation
 * Copyright (C) 2014 Ausenco Engineering Canada Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package com.jaamsim.basicsim;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import java.util.prefs.Preferences;

/**
 * NyamSiim (D2/D3): penyimpanan preferensi folder untuk desktop Linux.
 *
 * JaamSim upstream menyimpan "folder terakhir yang dipakai" lewat
 * java.util.prefs (di Linux itu berakhir di ~/.java/.userPrefs/, di luar
 * konvensi XDG), dan bila belum ada nilai sama sekali ia jatuh ke
 * new File(".").getAbsolutePath() - yaitu direktori kerja saat proses
 * dijalankan. Ketika aplikasi diluncurkan dari sebuah .desktop entry,
 * direktori kerja itu biasanya "/" atau "$HOME", sehingga dialog Open/Save
 * terbuka di tempat yang tidak berguna.
 *
 * Class ini mengganti keduanya:
 *   - preferensi disimpan sebagai file properties di folder konfigurasi XDG
 *     ($XDG_CONFIG_HOME/nyamsiim, default ~/.config/nyamsiim);
 *   - nilai lama di node java.util.prefs tetap dibaca sebagai fallback, jadi
 *     preferensi yang sudah ada tidak hilang setelah upgrade;
 *   - fallback terakhir adalah folder dokumen XDG ($XDG_DOCUMENTS_DIR, lalu
 *     ~/Documents, lalu $HOME) - bukan direktori kerja.
 *
 * Hanya dua method JaamSimModel yang didelegasikan ke sini
 * (getPreferenceFolder/setPreferenceFolder), sehingga 12 call site yang ada
 * tidak perlu diubah.
 */
public class NyamSiimPrefs {

	/** Nama folder aplikasi di bawah XDG_CONFIG_HOME. */
	private static final String APP_DIR_NAME = "nyamsiim";

	/** Nama file tempat pasangan key -> path disimpan. */
	private static final String PREFS_FILE_NAME = "preferences.properties";

	/**
	 * Node java.util.prefs yang dipakai JaamSim upstream. Dibaca sebagai
	 * fallback satu arah agar preferensi lama tetap terpakai.
	 */
	private static final String LEGACY_PREFS_NODE = "com.jaamsim.ui.GUIFrame";

	/**
	 * Key yang dipakai JaamSim untuk folder config umum (lihat
	 * GUIFrame.getConfigFolder()).
	 */
	private static final String DEFAULT_KEY = "";

	private static final Properties props = new Properties();
	private static boolean loaded = false;

	private NyamSiimPrefs() {
		// class utility - jangan diinstansiasi
	}

	/**
	 * Mengembalikan folder yang tersimpan untuk key yang diberikan.
	 * Urutan pencarian: file XDG -> node java.util.prefs lama -> key default
	 * ("") di kedua tempat itu -> folder dokumen XDG.
	 */
	public static synchronized String getFolder(String key) {
		ensureLoaded();

		String folder = props.getProperty(key);
		if (folder != null && isUsableDirectory(folder))
			return folder;

		folder = readLegacy(key);
		if (folder != null && isUsableDirectory(folder))
			return folder;

		if (!DEFAULT_KEY.equals(key)) {
			folder = props.getProperty(DEFAULT_KEY);
			if (folder != null && isUsableDirectory(folder))
				return folder;

			folder = readLegacy(DEFAULT_KEY);
			if (folder != null && isUsableDirectory(folder))
				return folder;
		}

		return getDefaultModelFolder().getAbsolutePath();
	}

	/**
	 * Menyimpan folder untuk key yang diberikan ke file preferensi XDG.
	 */
	public static synchronized void setFolder(String key, String path) {
		ensureLoaded();

		if (path == null || path.equals(props.getProperty(key)))
			return;

		props.setProperty(key, path);
		store();
	}

	/**
	 * Menghapus cache in-memory; hanya dipakai oleh unit test.
	 */
	static synchronized void resetForTesting() {
		props.clear();
		loaded = false;
	}

	/**
	 * Folder konfigurasi NyamSiim: $XDG_CONFIG_HOME/nyamsiim, atau
	 * ~/.config/nyamsiim bila variabel itu tidak diset.
	 */
	public static File getConfigFolder() {
		File base = xdgFolder("XDG_CONFIG_HOME", ".config");
		return new File(base, APP_DIR_NAME);
	}

	/**
	 * Folder tempat model dicari secara default: $XDG_DOCUMENTS_DIR, lalu
	 * entri XDG_DOCUMENTS_DIR di user-dirs.dirs, lalu ~/Documents bila ada,
	 * lalu $HOME.
	 */
	public static File getDefaultModelFolder() {
		String env = System.getenv("XDG_DOCUMENTS_DIR");
		if (env != null && !env.isEmpty()) {
			File dir = new File(env);
			if (dir.isDirectory())
				return dir;
		}

		File home = getUserHome();
		File userDirsFile = new File(xdgFolder("XDG_CONFIG_HOME", ".config"), "user-dirs.dirs");
		File configuredDocs = parseUserDirsDocuments(userDirsFile, home);
		if (configuredDocs != null && configuredDocs.isDirectory())
			return configuredDocs;

		File documents = new File(home, "Documents");
		if (documents.isDirectory())
			return documents;

		return home;
	}

	/**
	 * Membaca nilai XDG_DOCUMENTS_DIR dari file ~/.config/user-dirs.dirs
	 * (mengikuti xdg-user-dirs di Debian).
	 */
	static File parseUserDirsDocuments(File userDirsFile, File home) {
		if (userDirsFile == null || !userDirsFile.isFile())
			return null;

		try (BufferedReader reader = new BufferedReader(
				new InputStreamReader(new FileInputStream(userDirsFile), StandardCharsets.UTF_8))) {
			String line;
			while ((line = reader.readLine()) != null) {
				String trimmed = line.trim();
				if (trimmed.isEmpty() || trimmed.startsWith("#"))
					continue;
				if (!trimmed.startsWith("XDG_DOCUMENTS_DIR="))
					continue;

				String raw = trimmed.substring("XDG_DOCUMENTS_DIR=".length()).trim();
				if (raw.length() >= 2 && ((raw.startsWith("\"") && raw.endsWith("\""))
						|| (raw.startsWith("'") && raw.endsWith("'")))) {
					raw = raw.substring(1, raw.length() - 1);
				}
				if (raw.equals("$HOME"))
					return home;
				if (raw.startsWith("$HOME/"))
					return new File(home, raw.substring("$HOME/".length()));
				if (raw.startsWith("${HOME}/"))
					return new File(home, raw.substring("${HOME}/".length()));
				if (!raw.isEmpty())
					return new File(raw);
			}
		}
		catch (IOException e) {
			return null;
		}
		return null;
	}

	private static File xdgFolder(String envName, String fallbackUnderHome) {
		String env = System.getenv(envName);
		if (env != null && !env.isEmpty()) {
			File dir = new File(env);
			if (dir.isAbsolute())
				return dir;
		}
		return new File(getUserHome(), fallbackUnderHome);
	}

	private static File getUserHome() {
		return new File(System.getProperty("user.home", "."));
	}

	private static boolean isUsableDirectory(String path) {
		return new File(path).isDirectory();
	}

	private static String readLegacy(String key) {
		try {
			Preferences prefs = Preferences.userRoot().node(LEGACY_PREFS_NODE);
			return prefs.get(key, null);
		}
		catch (Exception e) {
			// java.util.prefs bisa gagal (mis. tanpa home yang dapat ditulis);
			// anggap saja tidak ada nilai lama.
			return null;
		}
	}

	private static File getPrefsFile() {
		return new File(getConfigFolder(), PREFS_FILE_NAME);
	}

	/**
	 * Memuat file preferensi sekali per proses. Sengaja tidak melempar
	 * exception: kegagalan membaca hanya berarti kita mulai dari keadaan
	 * kosong.
	 */
	private static void ensureLoaded() {
		if (loaded)
			return;
		loaded = true;

		File file = getPrefsFile();
		if (!file.isFile())
			return;

		try (FileInputStream in = new FileInputStream(file)) {
			props.load(in);
		}
		catch (IOException e) {
			Log.format("NyamSiim: unable to read preferences from %s%n", file.getPath());
		}
	}

	private static void store() {
		File folder = getConfigFolder();
		if (!folder.isDirectory() && !folder.mkdirs()) {
			Log.format("NyamSiim: unable to create configuration folder %s%n", folder.getPath());
			return;
		}

		File file = getPrefsFile();
		File tempFile = null;
		try {
			tempFile = File.createTempFile("preferences-", ".tmp", folder);
			try (FileOutputStream out = new FileOutputStream(tempFile)) {
				props.store(out, "NyamSiim preferences - last used folders");
			}
			try {
				Files.move(tempFile.toPath(), file.toPath(),
						StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			}
			catch (AtomicMoveNotSupportedException e) {
				Files.move(tempFile.toPath(), file.toPath(),
						StandardCopyOption.REPLACE_EXISTING);
			}
			tempFile = null;
		}
		catch (IOException e) {
			Log.format("NyamSiim: unable to write preferences to %s%n", file.getPath());
		}
		finally {
			if (tempFile != null && tempFile.exists()) {
				tempFile.delete();
			}
		}
	}
}
