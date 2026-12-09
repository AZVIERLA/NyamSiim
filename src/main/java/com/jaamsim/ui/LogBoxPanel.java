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

import java.awt.BorderLayout;
import java.util.ArrayList;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import com.jaamsim.basicsim.Log;
import com.jaamsim.basicsim.LogListener;

/**
 * NyamSiim (Fase 4): isi Log Viewer sebagai panel mandiri.
 *
 * Seluruh UI dan logika konten LogBox dulu hidup di dalam subclass FrameBox,
 * sehingga konten tidak bisa dipindah ke wadah lain (tab). Kini konten adalah
 * JPanel biasa; LogBox (window) tinggal menjadi shell tipis yang menampungnya.
 * Di Fase 5 panel yang sama akan ditaruh di JTabbedPane Control Panel.
 *
 * Panel ini tidak menyentuh API window sama sekali (tanpa setTitle, tanpa
 * listener keyword): semuanya urusan shell.
 */
public class LogBoxPanel extends JPanel {

	/**
	 * Panel yang sedang menjadi tujuan baris log baru. Hanya satu yang hidup
	 * pada satu waktu (shell membuatnya, dan melepasnya saat dispose) -
	 * padanan hasInstance() pada desain lama.
	 */
	private static LogBoxPanel target;

	private static final Listener logger = new Listener();

	static {
		Log.addListener(logger);
	}

	private final JTextArea logArea;

	public LogBoxPanel() {
		super( new BorderLayout() );

		logArea = new JTextArea();
		logArea.setEditable(false);

		add( new JScrollPane(logArea), BorderLayout.CENTER );

		target = this;
		logger.init();
	}

	/**
	 * NyamSiim: berhenti menjadi tujuan log. Dipanggil shell dari dispose();
	 * tanpa ini baris log akan terus ditulis ke panel yang sudah mati.
	 */
	void release() {
		if (target == this)
			target = null;
	}

	private static class Listener implements Runnable, LogListener {
		private AtomicBoolean isScheduled = new AtomicBoolean();
		private int lastIdx = 0;

		public void init() {
			lastIdx = 0;
			update();
		}

		@Override
		public void update() {
			if (!isScheduled.getAndSet(true))
				SwingUtilities.invokeLater(this);
		}

		@Override
		public void run() {
			isScheduled.set(false);

			LogBoxPanel t = target;
			if (t == null)
				return;

			ArrayList<String> lines = Log.getLog(lastIdx);
			lastIdx += lines.size();

			for (String line : lines)
				t.logArea.append(line + "\n");
		}
	}
}
