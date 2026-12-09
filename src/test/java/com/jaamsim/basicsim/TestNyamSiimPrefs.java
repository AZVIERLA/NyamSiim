/*
 * NyamSiim - personal JaamSim build for Debian
 * Copyright (C) 2026 NyamSiim contributors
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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class TestNyamSiimPrefs {

	@Rule
	public TemporaryFolder tempFolder = new TemporaryFolder();

	private String origUserHome;

	@Before
	public void setUp() {
		origUserHome = System.getProperty("user.home");
		NyamSiimPrefs.resetForTesting();
	}

	@After
	public void tearDown() {
		if (origUserHome != null) {
			System.setProperty("user.home", origUserHome);
		}
		NyamSiimPrefs.resetForTesting();
	}

	@Test
	public void testParseUserDirsDocumentsHomeRelative() throws IOException {
		File home = tempFolder.newFolder("home");
		File docs = new File(home, "Dokumen");
		assertTrue(docs.mkdir());

		File userDirs = tempFolder.newFile("user-dirs.dirs");
		String content = "# Komentar\n"
				+ "XDG_DESKTOP_DIR=\"$HOME/Desktop\"\n"
				+ "XDG_DOCUMENTS_DIR=\"$HOME/Dokumen\"\n";
		Files.write(userDirs.toPath(), content.getBytes(StandardCharsets.UTF_8));

		assertEquals(docs, NyamSiimPrefs.parseUserDirsDocuments(userDirs, home));
	}

	@Test
	public void testParseUserDirsDocumentsBracedAndAbsolute() throws IOException {
		File home = tempFolder.newFolder("home2");
		File absDir = tempFolder.newFolder("custom-docs");

		File userDirsBraced = tempFolder.newFile("user-dirs-braced.dirs");
		Files.write(userDirsBraced.toPath(),
				"XDG_DOCUMENTS_DIR=\"${HOME}/MyDocs\"\n".getBytes(StandardCharsets.UTF_8));
		assertEquals(new File(home, "MyDocs"),
				NyamSiimPrefs.parseUserDirsDocuments(userDirsBraced, home));

		File userDirsAbs = tempFolder.newFile("user-dirs-abs.dirs");
		Files.write(userDirsAbs.toPath(),
				("XDG_DOCUMENTS_DIR='" + absDir.getAbsolutePath() + "'\n").getBytes(StandardCharsets.UTF_8));
		assertEquals(absDir, NyamSiimPrefs.parseUserDirsDocuments(userDirsAbs, home));
	}

	@Test
	public void testParseUserDirsDocumentsMissingOrInvalid() throws IOException {
		File home = tempFolder.newFolder("home3");
		assertNull(NyamSiimPrefs.parseUserDirsDocuments(new File(home, "missing"), home));

		File userDirs = tempFolder.newFile("empty-user-dirs.dirs");
		Files.write(userDirs.toPath(), "# XDG_DOCUMENTS_DIR=\"$HOME/Ignored\"\n".getBytes(StandardCharsets.UTF_8));
		assertNull(NyamSiimPrefs.parseUserDirsDocuments(userDirs, home));
	}

	@Test
	public void testSetAndGetFolderWithDeadDirectoryAndFallback() throws IOException {
		String xdgConfig = System.getenv("XDG_CONFIG_HOME");
		assumeTrue("Skip user.home isolation when XDG_CONFIG_HOME is set",
				xdgConfig == null || xdgConfig.isEmpty());

		File fakeHome = tempFolder.newFolder("fake-home");
		File documentsDir = new File(fakeHome, "Documents");
		assertTrue(documentsDir.mkdir());
		File modelsDir = tempFolder.newFolder("models");
		File deadDir = tempFolder.newFolder("dead");

		System.setProperty("user.home", fakeHome.getAbsolutePath());
		NyamSiimPrefs.resetForTesting();

		// Set folder valid -> tersimpan ke ~/.config/nyamsiim/preferences.properties
		NyamSiimPrefs.setFolder("model", modelsDir.getAbsolutePath());
		File prefsFile = new File(fakeHome, ".config/nyamsiim/preferences.properties");
		assertTrue(prefsFile.isFile());

		// Panggil lagi dengan nilai sama -> tidak mengubah timestamp file (skip rewrite)
		long mtimeBefore = prefsFile.lastModified();
		NyamSiimPrefs.setFolder("model", modelsDir.getAbsolutePath());
		assertEquals(mtimeBefore, prefsFile.lastModified());

		// Muat ulang dari disk dan pastikan nilainya terbaca
		NyamSiimPrefs.resetForTesting();
		assertEquals(modelsDir.getAbsolutePath(), NyamSiimPrefs.getFolder("model"));

		// Folder mati -> harus diabaikan dan jatuh ke fallback Documents
		NyamSiimPrefs.setFolder("deadKey", deadDir.getAbsolutePath());
		assertTrue(deadDir.delete());
		assertEquals(documentsDir.getAbsolutePath(), NyamSiimPrefs.getFolder("deadKey"));
	}
}
