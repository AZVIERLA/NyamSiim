/*
 * JaamSim Discrete Event Simulation
 * Copyright (C) 2009-2011 Ausenco Engineering Canada Inc.
 * Copyright (C) 2017-2020 JaamSim Software Inc.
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

import com.jaamsim.events.EventManager;
import com.jaamsim.events.EventTraceListener;

/**
 * Class to display, and control the execution of events in the EventManager
 * <p>
 * NyamSiim (Fase 4): shell window tipis. Isi Event Viewer - tab Future Events /
 * Conditional Events / Execution Time Profile, tombol kendali, dan SELURUH state
 * trace - pindah ke {@link EventViewerPanel}, yang kini memegang peran
 * EventTraceListener. RunManager mengambil listener itu lewat
 * {@link #getTraceListener()} (dulu instance window ini sendiri).
 * <p>
 * Yang tertinggal di sini: singleton, listener keyword (tutup -&gt;
 * ShowEventViewer FALSE), pack(), setVisible(true), adapter posisi/ukuran, dan
 * pelepasan trace listener saat dispose.
 */
public class EventViewer extends FrameBox {
	private static EventViewer myInstance;

	private final EventViewerPanel panel;

	public EventViewer( EventManager em ) {
		super("Event Viewer");
		setDefaultCloseOperation( FrameBox.DISPOSE_ON_CLOSE );
		addWindowListener(FrameBox.getCloseListener("ShowEventViewer"));

		panel = new EventViewerPanel(em);
		getContentPane().add(panel);

		pack();

		addComponentListener(FrameBox.getSizePosAdapter(this, "EventViewerSize", "EventViewerPos"));

		// Display the viewer
		setVisible(true);
		panel.setDirty(true);
	}

	/**
	 * Returns the only instance of the EventViewer
	 */
	public synchronized static EventViewer getInstance() {
		if (myInstance == null)
			myInstance = new EventViewer(GUIFrame.getJaamSimModel().getEventManager());

		return myInstance;
	}

	public static boolean hasInstance() {
		return myInstance != null;
	}

	/**
	 * NyamSiim (Fase 4): trace listener kini milik panel isi, bukan window.
	 * Dipakai RunManager saat memulai run dengan Event Viewer terbuka.
	 */
	public EventTraceListener getTraceListener() {
		return panel;
	}

	private synchronized static void killInstance() {
		myInstance = null;
	}

	@Override
	public void reset() {
		super.reset();
		panel.reset();
	}

	@Override
	public void updateValues(double simTime) {
		panel.updateValues(simTime);
	}

	@Override
	public void dispose() {
		super.dispose();
		killInstance();
		panel.release();
	}
}
