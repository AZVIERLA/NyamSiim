/*
 * JaamSim Discrete Event Simulation
 * Copyright (C) 2012 Ausenco Engineering Canada Inc.
 * Copyright (C) 2018 JaamSim Software Inc.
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
package com.jaamsim.render;

import java.awt.EventQueue;
import java.awt.Frame;
import java.awt.Image;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.util.ArrayList;

import com.jogamp.newt.awt.NewtCanvasAWT;
import com.jogamp.newt.opengl.GLWindow;
import com.jogamp.opengl.GLCapabilitiesImmutable;
import com.jogamp.opengl.GLContext;
import com.jogamp.opengl.GLEventListener;

public class RenderWindow {

	private volatile Frame _awtFrame; // lahir di EDT (Fase 3b), dibaca thread lain
	private final GLWindow _window;
	private volatile boolean _destroyed = false;

	// NyamSiim (Fase 3): apakah window sedang DIPANDANG. Berbeda dengan "open":
	// sebuah View bisa tetap open (GLWindow hidup, context utuh) sambil hidden,
	// sehingga pindah tab / minimize tidak lagi membongkar context GL.
	// Ditulis hanya seiring setVisible() (dari RenderThread atau EDT),
	// dibaca oleh render loop.
	private volatile boolean _frameVisible = false;
	private int _windowID;
	private int _viewID;
	private String _name;

	private final WindowInteractionListener _appListener;

	// These two members are almost certainly a bad idea and are just around to debug the picking
	private String _debugString = "";
	private ArrayList<Long> _debugIDs = new ArrayList<>();

	private ArrayList<Integer> _VAOs = new ArrayList<>();

	RenderWindow(int x, int y, int width, int height, String title, String name,
	             GLContext sharedContext,
	             GLCapabilitiesImmutable caps,
	             GLEventListener glListener, Image icon, int windowID, int viewID,
	             WindowInteractionListener appListener) {

		_window = GLWindow.create(caps);

		_window.addGLEventListener(glListener);
		_window.setSharedContext(sharedContext);

		// NyamSiim (Fase 3b): seluruh konstruksi AWT/Swing harus terjadi di EDT.
		// Sebelumnya ctor ini dipanggil RenderThread lewat createWindowImp, jadi
		// Frame + NewtCanvasAWT lahir di luar EDT (risiko A1). invokeAndWait TIDAK
		// boleh dipakai di sini: EDT bisa sedang memblokir RenderThread lewat
		// Future.get() (ExampleBox:472, GraphicBox:135) -> deadlock. Maka pakai
		// invokeLater: selama beberapa milidetik getAWTFrameRef() boleh null, dan
		// semua call site sudah null-safe / sembuh sendiri pada tick berikutnya.
		final String theTitle = title;
		final Image theIcon = icon;
		final int bx = x, by = y, bw = width, bh = height;
		EventQueue.invokeLater(new Runnable() {
			@Override
			public void run() {
				if (_destroyed)
					return;
				_awtFrame = new Frame(theTitle);
				NewtCanvasAWT canvas = new NewtCanvasAWT(_window);
				_awtFrame.add(canvas);
				_awtFrame.setBounds(bx, by, bw, bh);

				_awtFrame.addFocusListener(new FocusListener() {
					@Override
					public void focusGained(FocusEvent e) {
						_window.requestFocus();
					}
					@Override
					public void focusLost(FocusEvent e) {}
				});

				if (theIcon != null) {
					_awtFrame.setIconImage(theIcon);
				}
			}
		});

		_appListener = appListener;

		_windowID = windowID;
		_viewID = viewID;

		_name = name;

	}

	public GLWindow getGLWindowRef() {
		return _window;
	}

	/** NyamSiim (Fase 3): true bila frame AWT sedang setVisible(true). */
	public boolean isFrameVisible() {
		return _frameVisible;
	}

	/** NyamSiim (Fase 3): hanya boleh dipanggil seiring setVisible() pada frame. */
	public void setFrameVisible(boolean visible) {
		_frameVisible = visible;
	}

	/**
	 * NyamSiim (Fase 3b): jalankan r di EDT sesudah frame AWT siap. Urutan
	 * invokeLater di EDT FIFO, jadi ini selalu berjalan setelah runnable
	 * konstruksi dari ctor. Dibatalkan otomatis bila window sudah di-teardown.
	 */
	void runOnEDTAfterInit(Runnable r) {
		EventQueue.invokeLater(new Runnable() {
			@Override
			public void run() {
				if (_destroyed || _awtFrame == null)
					return;
				r.run();
			}
		});
	}

	/** NyamSiim (Fase 3b): tandai teardown; runnable EDT yang belum jalan dibatalkan. */
	void markDestroyed() {
		_destroyed = true;
	}

	public Frame getAWTFrameRef() {
		return _awtFrame;
	}

	public String getName() {
		return _name;
	}

	public int getWindowID() {
		return _windowID;
	}

	public int getViewID() {
		return _viewID;
	}

	public synchronized int getViewableWidth() {
		return _window.getWidth();
	}

	public synchronized int getViewableHeight() {
		return _window.getHeight();
	}

	// NyamSiim (Fase 3b): frame lahir di EDT, jadi boleh null sesaat setelah
	// createWindow - kembalikan 0 dan biarkan pemanggil sembuh tick berikutnya.
	public synchronized int getWindowWidth() {
		return _awtFrame == null ? 0 : _awtFrame.getBounds().width;
	}

	public synchronized int getWindowHeight() {
		return _awtFrame == null ? 0 : _awtFrame.getBounds().height;
	}

	public synchronized int getViewableX() {
		return _awtFrame == null ? 0 : _awtFrame.getBounds().x + _awtFrame.getInsets().left;
	}
	public synchronized int getViewableY() {
		return _awtFrame == null ? 0 : _awtFrame.getBounds().y + _awtFrame.getInsets().top;
	}

	public synchronized int getWindowX() {
		return _awtFrame == null ? 0 : _awtFrame.getBounds().x;
	}
	public synchronized int getWindowY() {
		return _awtFrame == null ? 0 : _awtFrame.getBounds().y;
	}

	// DEBUG (maybe)
	// TODO Review this mouse position caching....

	private boolean _mouseIn;
	private int _mouseX;
	private int _mouseY;

	public synchronized boolean isMouseInWindow() {
		return _mouseIn;
	}
	public synchronized void setMouseIn(boolean isIn) {
		_mouseIn = isIn;
	}

	public synchronized int getMouseX() {
		return _mouseX;
	}
	public synchronized void setMouseX(int x) {
		_mouseX = x;
	}

	public synchronized int getMouseY() {
		return _mouseY;
	}
	public synchronized void setMouseY(int y) {
		_mouseY = y;
	}

	// Hacky
	public synchronized void setDebugString(String s) {
		_debugString = s;
	}
	public synchronized String getDebugString() {
		return _debugString;
	}

	public synchronized void setDebugIDs(ArrayList<Long> ids) {
		_debugIDs = ids;
	}
	public synchronized ArrayList<Long> getDebugIDs() {
		return _debugIDs;
	}

	public WindowInteractionListener getWindowListener() {
		return _appListener;
	}

	public void addVAO(int vao) {
		_VAOs.add(vao);
	}

	public ArrayList<Integer> getVAOs() {
		return _VAOs;
	}
}
