/*
 * JaamSim Discrete Event Simulation
 * Copyright (C) 2011 Ausenco Engineering Canada Inc.
 * Copyright (C) 2018-2026 JaamSim Software Inc.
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

import java.awt.event.WindowEvent;
import java.awt.event.WindowFocusListener;

import javax.swing.JFrame;

import com.jaamsim.basicsim.Entity;

/**
 * NyamSiim (Fase 4): shell window tipis untuk Object Selector.
 *
 * Pohon instance dan seluruh listener konten pindah ke {@link ObjectSelectorPanel}
 * (termasuk static getNodeFor_In yang kini milik panel; ExampleBox diperbarui).
 * Yang tertinggal: singleton, listener keyword (tutup -> ShowObjectSelector
 * FALSE), adapter posisi/ukuran, reset scrollbar saat setVisible(true), dan
 * WindowFocusListener yang menyudahi edit sel - semuanya urusan window.
 */
public class ObjectSelector extends FrameBox {
	private static ObjectSelector myInstance;

	private final ObjectSelectorPanel panel;

	private ObjectSelector() {
		super( "Object Selector" );
		setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		addWindowListener(FrameBox.getCloseListener("ShowObjectSelector"));
		addWindowFocusListener(new MyFocusListener());

		panel = new ObjectSelectorPanel();
		getContentPane().add(panel);

		addComponentListener(FrameBox.getSizePosAdapter(this, "ObjectSelectorSize", "ObjectSelectorPos"));
	}

	@Override
	public void setVisible(boolean bool) {
		if (bool && !isVisible()) {
			panel.resetScrollbars();
		}
		super.setVisible(bool);
	}

	@Override
	public void setEntity(Entity ent) {
		panel.setEntity(ent);
	}

	@Override
	public void updateValues(double simTime) {
		panel.updateValues(simTime);
	}

	public static void allowUpdate() {
		if (myInstance == null)
			return;
		myInstance.panel.allowUpdate();
	}

	/**
	 * Returns the only instance of the Object Selector
	 */
	public static synchronized ObjectSelector getInstance() {
		if (myInstance == null)
			myInstance = new ObjectSelector();
		return myInstance;
	}

	private synchronized static void killInstance() {
		myInstance = null;
	}

	@Override
	public void dispose() {
		killInstance();
		super.dispose();
	}

	private class MyFocusListener implements WindowFocusListener {
		@Override
		public void windowGainedFocus(WindowEvent arg0) {}

		@Override
		public void windowLostFocus(WindowEvent e) {
			// Complete any editing that has started
			panel.stopTreeEditing();
		}
	}
}
