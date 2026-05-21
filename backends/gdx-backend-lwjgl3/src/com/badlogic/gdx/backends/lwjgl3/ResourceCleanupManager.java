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
import com.badlogic.gdx.backends.lwjgl3.audio.Lwjgl3Audio;
import com.badlogic.gdx.utils.Array;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.system.Callback;

public class ResourceCleanupManager {
	private final Array<LifecycleListener> lifecycleListeners;
	private final Array<Lwjgl3Window> windows;
	private final Lwjgl3Audio audio;
	private GLFWErrorCallback errorCallback;
	private Callback glDebugCallback;

	public ResourceCleanupManager (Array<LifecycleListener> lifecycleListeners, Array<Lwjgl3Window> windows, Lwjgl3Audio audio) {
		this.lifecycleListeners = lifecycleListeners;
		this.windows = windows;
		this.audio = audio;
	}

	public void setErrorCallback (GLFWErrorCallback errorCallback) {
		this.errorCallback = errorCallback;
	}

	public void setGlDebugCallback (Callback glDebugCallback) {
		this.glDebugCallback = glDebugCallback;
	}

	public void disposeWindow (Lwjgl3Window window, boolean isLastWindow) {
		if (isLastWindow) {
			notifyLifecycleListenersForShutdown();
		}
		window.dispose();
		windows.removeValue(window, false);
	}

	private void notifyLifecycleListenersForShutdown () {
		for (int i = lifecycleListeners.size - 1; i >= 0; i--) {
			LifecycleListener l = lifecycleListeners.get(i);
			l.pause();
			l.dispose();
		}
		lifecycleListeners.clear();
	}

	public void cleanupAllWindows () {
		synchronized (lifecycleListeners) {
			for (LifecycleListener lifecycleListener : lifecycleListeners) {
				lifecycleListener.pause();
				lifecycleListener.dispose();
			}
		}
		for (Lwjgl3Window window : windows) {
			window.dispose();
		}
		windows.clear();
	}

	public void cleanupGlobalResources () {
		Lwjgl3Cursor.disposeSystemCursors();
		audio.dispose();
		if (errorCallback != null) {
			errorCallback.free();
			errorCallback = null;
		}
		if (glDebugCallback != null) {
			glDebugCallback.free();
			glDebugCallback = null;
		}
		GLFW.glfwTerminate();
	}
}
