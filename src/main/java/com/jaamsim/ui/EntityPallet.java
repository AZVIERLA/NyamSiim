/*
 * JaamSim Discrete Event Simulation
 * Copyright (C) 2011 Ausenco Engineering Canada Inc.
 * Copyright (C) 2019-2024 JaamSim Software Inc.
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

import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JFrame;
import javax.swing.SwingUtilities;

/**
 * NyamSiim (Fase 4): shell window tipis untuk Model Builder.
 *
 * Pohon palette, drag-and-drop, tooltip, dan payload drag pindah ke
 * {@link EntityPalletPanel}. Yang tertinggal: singleton, listener keyword
 * (tutup -> ShowModelBuilder FALSE), adapter posisi/ukuran, dan penjadwal
 * update statis (GUIFrame memanggil EntityPallet.update()).
 *
 * Catatan: seperti upstream, shell ini sengaja TIDAK override dispose() -
 * myInstance tidak dinolkan saat window ditutup, sehingga instance yang sama
 * dipakai lagi saat ditampilkan kembali. Perilaku itu dipertahankan apa adanya.
 */
public class EntityPallet extends FrameBox {

	private static EntityPallet myInstance;  // only one instance allowed to be open

	private final EntityPalletPanel panel;

	private EntityPallet() {

		super( "Model Builder" );

		// Make the x button do the same as the close button
		setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
		addWindowListener(FrameBox.getCloseListener("ShowModelBuilder"));

		panel = new EntityPalletPanel();
		getContentPane().add( panel );

		addComponentListener(FrameBox.getSizePosAdapter(this, "ModelBuilderSize", "ModelBuilderPos"));
	}

	public synchronized static EntityPallet getInstance() {

		if (myInstance == null) {
			myInstance = new EntityPallet();
			myInstance.panel.updateTree();
		}

		return myInstance;
	}

	private static final RunnableUpdater updater = new RunnableUpdater();
	public static void update() {
		updater.update();
	}

	private static class RunnableUpdater implements Runnable {
		private final AtomicBoolean isScheduled = new AtomicBoolean(false);

		void update() {
			if (isScheduled.get())
				return;

			isScheduled.set(true);
			SwingUtilities.invokeLater(this);
		}

		@Override
		public void run() {
			isScheduled.set(false);
			EntityPallet.getInstance().panel.updateTree();
		}
	}
}
