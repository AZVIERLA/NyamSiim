/*
 * JaamSim Discrete Event Simulation
 * Copyright (C) 2014 Ausenco Engineering Canada Inc.
 * Copyright (C) 2019-2020 JaamSim Software Inc.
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
package com.jaamsim.ui;

/**
 * NyamSiim (Fase 4): shell window tipis untuk Log Viewer.
 *
 * Seluruh UI dan logika konten pindah ke {@link LogBoxPanel}. Yang tertinggal
 * di sini hanya urusan yang memang milik window: singleton, listener keyword
 * (tutup -> ShowLogViewer FALSE), adapter posisi/ukuran, dan judul.
 * Di Fase 5 shell ini pensiun dan panelnya hidup di tab Control Panel.
 */
public class LogBox extends FrameBox {
	private static LogBox myInstance;

	private final LogBoxPanel panel;

	private LogBox() {
		super( "Log Viewer" );
		setDefaultCloseOperation(FrameBox.DISPOSE_ON_CLOSE);
		addWindowListener(FrameBox.getCloseListener("ShowLogViewer"));

		panel = new LogBoxPanel();
		getContentPane().add( panel );

		addComponentListener(FrameBox.getSizePosAdapter(this, "LogViewerSize", "LogViewerPos"));
	}

	/**
	 * Returns the only instance of the property box
	 */
	public synchronized static LogBox getInstance() {
		if (myInstance == null) {
			myInstance = new LogBox();
		}

		return myInstance;
	}

	private synchronized static void killInstance() {
		myInstance = null;
	}

	@Override
	public void dispose() {
		panel.release();
		killInstance();
		super.dispose();
	}
}
