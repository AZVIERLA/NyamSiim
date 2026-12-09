/*
 * JaamSim Discrete Event Simulation
 * Copyright (C) 2004-2013 Ausenco Engineering Canada Inc.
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

import com.jaamsim.basicsim.Entity;

/**
 * NyamSiim (Fase 4): shell window tipis untuk Property Viewer.
 *
 * Seluruh konten (tab refleksi field, tabel, model) pindah ke
 * {@link PropertyBoxPanel}. Yang tertinggal: singleton, listener keyword
 * (tutup -> ShowPropertyViewer FALSE), adapter posisi/ukuran, dan judul -
 * judul dibaca dari panel lewat getCurrentEntity().
 */
public class PropertyBox extends FrameBox {
	private static PropertyBox myInstance;  // only one instance allowed to be open

	private final PropertyBoxPanel panel;

	private PropertyBox() {
		super("Property Viewer");
		setDefaultCloseOperation(FrameBox.DISPOSE_ON_CLOSE);
		addWindowListener(FrameBox.getCloseListener("ShowPropertyViewer"));

		panel = new PropertyBoxPanel();
		getContentPane().add(panel);

		addComponentListener(FrameBox.getSizePosAdapter(this, "PropertyViewerSize", "PropertyViewerPos"));
	}

	/**
	 * Returns the only instance of the property box
	 */
	public synchronized static PropertyBox getInstance() {
		if (myInstance == null)
			myInstance = new PropertyBox();

		return myInstance;
	}

	@Override
	public void setEntity(Entity entity) {
		panel.setEntity(entity);
		Entity cur = panel.getCurrentEntity();
		setTitle(cur == null ? "Property Viewer" : "Property Viewer - " + cur.getName());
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
