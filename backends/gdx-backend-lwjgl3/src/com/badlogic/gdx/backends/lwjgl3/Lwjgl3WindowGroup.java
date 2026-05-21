/*******************************************************************************
 * Copyright 2011 See AUTHORS file.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *   http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 ******************************************************************************/

package com.badlogic.gdx.backends.lwjgl3;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;

public class Lwjgl3WindowGroup {

	private final String name;
	private final Array<Lwjgl3Window> windows = new Array<Lwjgl3Window>();
	private Lwjgl3Window mainWindow;
	private final ObjectMap<Lwjgl3Window, Lwjgl3Window> ownerMap = new ObjectMap<Lwjgl3Window, Lwjgl3Window>();
	private boolean closeWhenMainWindowClosed = true;
	private Lwjgl3FocusPolicy focusPolicy = Lwjgl3FocusPolicy.ALLOW_CHILD_INTERACTION;
	private final Array<Lwjgl3WindowGroupListener> listeners = new Array<Lwjgl3WindowGroupListener>();

	public Lwjgl3WindowGroup (String name) {
		this.name = name;
	}

	public String getName () {
		return name;
	}

	public void addWindow (Lwjgl3Window window) {
		if (window == null) throw new IllegalArgumentException("window cannot be null.");
		if (windows.contains(window, true)) return;

		windows.add(window);
		window.setWindowGroup(this);

		if (mainWindow == null) {
			mainWindow = window;
		}

		for (Lwjgl3WindowGroupListener listener : listeners) {
			listener.windowAdded(this, window);
		}
	}

	public void addWindow (Lwjgl3Window window, Lwjgl3Window owner) {
		if (window == null) throw new IllegalArgumentException("window cannot be null.");
		if (windows.contains(window, true)) return;

		windows.add(window);
		window.setWindowGroup(this);

		if (owner != null && windows.contains(owner, true)) {
			ownerMap.put(window, owner);
		}

		if (mainWindow == null) {
			mainWindow = window;
		}

		for (Lwjgl3WindowGroupListener listener : listeners) {
			listener.windowAdded(this, window);
		}
	}

	public void removeWindow (Lwjgl3Window window) {
		if (window == null) return;
		if (!windows.contains(window, true)) return;

		windows.removeValue(window, true);
		ownerMap.remove(window);
		window.setWindowGroup(null);

		for (Lwjgl3WindowGroupListener listener : listeners) {
			listener.windowRemoved(this, window);
		}

		if (window == mainWindow) {
			mainWindow = windows.size > 0 ? windows.get(0) : null;
			if (mainWindow != null) {
				for (Lwjgl3WindowGroupListener listener : listeners) {
					listener.mainWindowChanged(this, mainWindow);
				}
			}
		}
	}

	public Lwjgl3Window getMainWindow () {
		return mainWindow;
	}

	public void setMainWindow (Lwjgl3Window window) {
		if (window == null) throw new IllegalArgumentException("window cannot be null.");
		if (!windows.contains(window, true)) throw new IllegalArgumentException("window is not in this group.");

		this.mainWindow = window;

		for (Lwjgl3WindowGroupListener listener : listeners) {
			listener.mainWindowChanged(this, mainWindow);
		}
	}

	public Array<Lwjgl3Window> getWindows () {
		return new Array<Lwjgl3Window>(windows);
	}

	public Lwjgl3Window getOwner (Lwjgl3Window window) {
		return ownerMap.get(window);
	}

	public Array<Lwjgl3Window> getOwnedWindows (Lwjgl3Window owner) {
		Array<Lwjgl3Window> owned = new Array<Lwjgl3Window>();
		for (Lwjgl3Window window : windows) {
			Lwjgl3Window winOwner = ownerMap.get(window);
			if (winOwner == owner) {
				owned.add(window);
			}
		}
		return owned;
	}

	public boolean isMainWindow (Lwjgl3Window window) {
		return window == mainWindow;
	}

	public int getSize () {
		return windows.size;
	}

	public boolean isEmpty () {
		return windows.size == 0;
	}

	public void focusMainWindow () {
		if (mainWindow != null) {
			mainWindow.focusWindow();
		}
	}

	public void bringAllToFront () {
		for (Lwjgl3Window window : windows) {
			window.focusWindow();
		}
	}

	public void minimizeAll () {
		for (Lwjgl3Window window : windows) {
			window.iconifyWindow();
		}
	}

	public void restoreAll () {
		for (Lwjgl3Window window : windows) {
			window.restoreWindow();
		}
	}

	public void closeAll () {
		for (Lwjgl3Window window : windows) {
			window.closeWindow();
		}
	}

	public void addGroupListener (Lwjgl3WindowGroupListener listener) {
		if (listener != null && !listeners.contains(listener, true)) {
			listeners.add(listener);
		}
	}

	public void removeGroupListener (Lwjgl3WindowGroupListener listener) {
		listeners.removeValue(listener, true);
	}

	public boolean isCloseWhenMainWindowClosed () {
		return closeWhenMainWindowClosed;
	}

	public void setCloseWhenMainWindowClosed (boolean closeWhenMainWindowClosed) {
		this.closeWhenMainWindowClosed = closeWhenMainWindowClosed;
	}

	public boolean isFocusMainWindowOnChildFocus () {
		return focusPolicy == Lwjgl3FocusPolicy.MAIN_WINDOW_FIRST;
	}

	/** @deprecated Use {@link #setFocusPolicy(Lwjgl3FocusPolicy)} instead. */
	@Deprecated
	public void setFocusMainWindowOnChildFocus (boolean focusMainWindowOnChildFocus) {
		this.focusPolicy = focusMainWindowOnChildFocus ? Lwjgl3FocusPolicy.MAIN_WINDOW_FIRST : Lwjgl3FocusPolicy.ALLOW_CHILD_INTERACTION;
	}

	public Lwjgl3FocusPolicy getFocusPolicy () {
		return focusPolicy;
	}

	public void setFocusPolicy (Lwjgl3FocusPolicy focusPolicy) {
		if (focusPolicy == null) throw new IllegalArgumentException("focusPolicy cannot be null.");
		this.focusPolicy = focusPolicy;
	}

	void notifyWindowFocusGained (Lwjgl3Window window) {
		for (Lwjgl3WindowGroupListener listener : listeners) {
			listener.childWindowFocused(this, mainWindow, window);
		}

		if (focusPolicy == Lwjgl3FocusPolicy.MAIN_WINDOW_FIRST && window != mainWindow && mainWindow != null) {
			mainWindow.focusWindow();
		}
	}

	boolean notifyWindowClosing (Lwjgl3Window window) {
		if (window == mainWindow && closeWhenMainWindowClosed && windows.size > 1) {
			for (Lwjgl3WindowGroupListener listener : listeners) {
				listener.mainWindowClosing(this, window);
			}
			Array<Lwjgl3Window> windowsToClose = new Array<Lwjgl3Window>(windows);
			windowsToClose.removeValue(window, true);
			for (Lwjgl3Window otherWindow : windowsToClose) {
				otherWindow.closeWindow();
			}
		}
		return false;
	}
}