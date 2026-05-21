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

import com.badlogic.gdx.LifecycleListener;
import com.badlogic.gdx.utils.Array;

public class WindowLifecycleManager {
	private final Array<Lwjgl3Window> windows;
	private final Array<LifecycleListener> lifecycleListeners;
	private final Array<Lwjgl3Window> closedWindows = new Array<Lwjgl3Window>();
	private int targetFramerate = -2;

	public WindowLifecycleManager (Array<Lwjgl3Window> windows, Array<LifecycleListener> lifecycleListeners) {
		this.windows = windows;
		this.lifecycleListeners = lifecycleListeners;
	}

	public void prepareFrame () {
		closedWindows.clear();
		targetFramerate = -2;
	}

	public boolean updateWindow (Lwjgl3Window window) {
		if (targetFramerate == -2) {
			targetFramerate = window.getConfig().foregroundFPS;
		}
		synchronized (lifecycleListeners) {
			return window.update();
		}
	}

	public void checkWindowClose (Lwjgl3Window window) {
		if (window.shouldClose()) {
			closedWindows.add(window);
		}
	}

	public Array<Lwjgl3Window> getClosedWindows () {
		return closedWindows;
	}

	public int getTargetFramerate () {
		return targetFramerate;
	}

	public boolean hasWindows () {
		return windows.size > 0;
	}

	public void addWindow (Lwjgl3Window window) {
		windows.add(window);
	}

	public void removeWindow (Lwjgl3Window window) {
		windows.removeValue(window, false);
	}

	public Array<Lwjgl3Window> getWindows () {
		return windows;
	}
}
