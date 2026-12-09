/*
 * JaamSim Discrete Event Simulation
 * Copyright (C) 2005-2013 Ausenco Engineering Canada Inc.
 * Copyright (C) 2016-2025 JaamSim Software Inc.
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
import com.jaamsim.input.Input;

/**
 * Class to display information about model objects. <br>
 * displays the results of getInfo for an object
 *
 * NyamSiim (Fase 4): shell window tipis. Isi Input Editor - tab kategori,
 * tabel edit, helper format, dan kelas bersarang publik EditTable - pindah ke
 * {@link EditBoxPanel}. Konstanta NONE/REQD/ROW_HEIGHT/VALUE_COLUMN kini milik
 * panel; yang di sini hanya alias yang mendelegasi supaya pemakai lama
 * (EditBoxColumnRenderer, CellEditor) tetap terkompilasi tanpa perubahan.
 */
public class EditBox extends FrameBox {

	/** Alias untuk EditBoxPanel.ROW_HEIGHT (NyamSiim Fase 4). */
	public static final int ROW_HEIGHT = EditBoxPanel.ROW_HEIGHT;
	/** Alias untuk EditBoxPanel.VALUE_COLUMN (NyamSiim Fase 4). */
	public static final int VALUE_COLUMN = EditBoxPanel.VALUE_COLUMN;
	/** Alias untuk EditBoxPanel.NONE (NyamSiim Fase 4). */
	public static final String NONE = EditBoxPanel.NONE;
	/** Alias untuk EditBoxPanel.REQD (NyamSiim Fase 4). */
	public static final String REQD = EditBoxPanel.REQD;

	private static EditBox myInstance;  // only one instance allowed to be open

	private final EditBoxPanel panel;

	private EditBox() {
		super( "Input Editor" );
		setDefaultCloseOperation(FrameBox.DISPOSE_ON_CLOSE);
		addWindowListener(FrameBox.getCloseListener("ShowInputEditor"));

		panel = new EditBoxPanel();
		getContentPane().add(panel);

		// Save changes to the editor's size and position
		addComponentListener(FrameBox.getSizePosAdapter(this, "InputEditorSize", "InputEditorPos"));
	}

	public synchronized static EditBox getInstance() {
		if (myInstance == null)
			myInstance = new EditBox();

		return myInstance;
	}

	@Override
	public void setEntity(Entity entity) {
		panel.setEntity(entity);
		// Reset the title in case the entity's name has changed
		Entity cur = panel.getCurrentEntity();
		setTitle(cur == null ? "Input Editor" : "Input Editor - " + cur.getName());
	}

	@Override
	public void updateValues(double simTime) {
		panel.updateValues(simTime);
	}

	public void setLastKeyword(String keyword) {
		panel.setLastKeyword(keyword);
	}

	public Entity getCurrentEntity() {
		return panel.getCurrentEntity();
	}

	public void setTab(int tab) {
		panel.setTab(tab);
	}

	public static final String scanClassForInputDesc(Class<?> curClass, Object obj, Input<?> in) {
		return EditBoxPanel.scanClassForInputDesc(curClass, obj, in);
	}

	public static final String getInputDesc(Entity ent, Input<?> in) {
		return EditBoxPanel.getInputDesc(ent, in);
	}

	public static String formatEditorText(String str) {
		return EditBoxPanel.formatEditorText(str);
	}

	public static String formatErrorText(String str) {
		return EditBoxPanel.formatErrorText(str);
	}

	public static String formatLockedText(String str) {
		return EditBoxPanel.formatLockedText(str);
	}

	public static String formatInheritedText(String str) {
		return EditBoxPanel.formatInheritedText(str);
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
