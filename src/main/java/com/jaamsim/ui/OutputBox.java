/*
 * JaamSim Discrete Event Simulation
 * Copyright (C) 2013 Ausenco Engineering Canada Inc.
 * Copyright (C) 2019-2025 JaamSim Software Inc.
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

import com.jaamsim.basicsim.Entity;

/**
 * NyamSiim (Fase 4): shell window tipis untuk Output Viewer.
 *
 * Seluruh konten (tabel output, aksi copy/find, menu konteks, model) pindah ke
 * {@link OutputBoxPanel}. Yang tertinggal: singleton, listener keyword
 * (tutup -> ShowOutputViewer FALSE), adapter posisi/ukuran, dan judul.
 */
public class OutputBox extends FrameBox {
	private static OutputBox myInstance;

	private final OutputBoxPanel panel;

	private OutputBox() {
		super( "Output Viewer" );
		setDefaultCloseOperation(FrameBox.DISPOSE_ON_CLOSE);
		addWindowListener(FrameBox.getCloseListener("ShowOutputViewer"));

		panel = new OutputBoxPanel();
		getContentPane().add( panel );

		addComponentListener(FrameBox.getSizePosAdapter(this, "OutputViewerSize", "OutputViewerPos"));
	}

	/**
	 * Returns the only instance of the property box
	 */
	public synchronized static OutputBox getInstance() {
		if (myInstance == null)
			myInstance = new OutputBox();

		return myInstance;
	}

	@Override
	public void setEntity( Entity entity ) {
		panel.setEntity(entity);
		Entity cur = panel.getCurrentEntity();
		setTitle(cur == null ? "Output Viewer" : "Output Viewer - " + cur.getName());
	}

	@Override
	public void updateValues(double simTime) {
		panel.updateValues(simTime);
	}

	private synchronized static void killInstance() {
		myInstance = null;
	}

	@Override
	public void dispose() {
		killInstance();
		super.dispose();
	}
}
