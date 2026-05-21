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
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWDropCallback;
import org.lwjgl.glfw.GLFWWindowCloseCallback;
import org.lwjgl.glfw.GLFWWindowFocusCallback;
import org.lwjgl.glfw.GLFWWindowIconifyCallback;
import org.lwjgl.glfw.GLFWWindowMaximizeCallback;
import org.lwjgl.glfw.GLFWWindowRefreshCallback;

public class WindowEventDispatcher {
	private final Lwjgl3Window window;
	private final Lwjgl3ApplicationConfiguration config;
	private final Array<LifecycleListener> lifecycleListeners;
	private Lwjgl3WindowListener windowListener;
	private long windowHandle;

	private boolean iconified = false;
	private boolean focused = false;

	private GLFWWindowFocusCallback focusCallback;
	private GLFWWindowIconifyCallback iconifyCallback;
	private GLFWWindowMaximizeCallback maximizeCallback;
	private GLFWWindowCloseCallback closeCallback;
	private GLFWDropCallback dropCallback;
	private GLFWWindowRefreshCallback refreshCallback;

	public WindowEventDispatcher (Lwjgl3Window window, Lwjgl3ApplicationConfiguration config,
		Array<LifecycleListener> lifecycleListeners) {
		this.window = window;
		this.config = config;
		this.lifecycleListeners = lifecycleListeners;
		this.windowListener = config.windowListener;
	}

	public void registerCallbacks (long windowHandle) {
		this.windowHandle = windowHandle;
		focusCallback = createFocusCallback();
		iconifyCallback = createIconifyCallback();
		maximizeCallback = createMaximizeCallback();
		closeCallback = createCloseCallback();
		dropCallback = createDropCallback();
		refreshCallback = createRefreshCallback();

		GLFW.glfwSetWindowFocusCallback(windowHandle, focusCallback);
		GLFW.glfwSetWindowIconifyCallback(windowHandle, iconifyCallback);
		GLFW.glfwSetWindowMaximizeCallback(windowHandle, maximizeCallback);
		GLFW.glfwSetWindowCloseCallback(windowHandle, closeCallback);
		GLFW.glfwSetDropCallback(windowHandle, dropCallback);
		GLFW.glfwSetWindowRefreshCallback(windowHandle, refreshCallback);

		if (windowListener != null) {
			windowListener.created(window);
		}
	}

	public void setWindowListener (Lwjgl3WindowListener listener) {
		this.windowListener = listener;
	}

	public Lwjgl3WindowListener getWindowListener () {
		return windowListener;
	}

	public boolean isFocused () {
		return focused;
	}

	public boolean isIconified () {
		return iconified;
	}

	private GLFWWindowFocusCallback createFocusCallback () {
		return new GLFWWindowFocusCallback() {
			@Override
			public void invoke (long windowHandle, final boolean focused) {
				window.postRunnable(new Runnable() {
					@Override
					public void run () {
						handleFocusChange(focused);
					}
				});
			}
		};
	}

	private void handleFocusChange (boolean focused) {
		if (focused) {
			if (config.pauseWhenLostFocus) {
				synchronized (lifecycleListeners) {
					for (LifecycleListener lifecycleListener : lifecycleListeners) {
						lifecycleListener.resume();
					}
				}
				window.getListener().resume();
			}
			if (windowListener != null) {
				windowListener.focusGained();
			}
		} else {
			if (windowListener != null) {
				windowListener.focusLost();
			}
			if (config.pauseWhenLostFocus) {
				synchronized (lifecycleListeners) {
					for (LifecycleListener lifecycleListener : lifecycleListeners) {
						lifecycleListener.pause();
					}
				}
				window.getListener().pause();
			}
		}
		this.focused = focused;
	}

	private GLFWWindowIconifyCallback createIconifyCallback () {
		return new GLFWWindowIconifyCallback() {
			@Override
			public void invoke (long windowHandle, final boolean iconified) {
				window.postRunnable(new Runnable() {
					@Override
					public void run () {
						handleIconifyChange(iconified);
					}
				});
			}
		};
	}

	private void handleIconifyChange (boolean iconified) {
		if (windowListener != null) {
			windowListener.iconified(iconified);
		}
		this.iconified = iconified;
		if (iconified) {
			if (config.pauseWhenMinimized) {
				synchronized (lifecycleListeners) {
					for (LifecycleListener lifecycleListener : lifecycleListeners) {
						lifecycleListener.pause();
					}
				}
				window.getListener().pause();
			}
		} else {
			if (config.pauseWhenMinimized) {
				synchronized (lifecycleListeners) {
					for (LifecycleListener lifecycleListener : lifecycleListeners) {
						lifecycleListener.resume();
					}
				}
				window.getListener().resume();
			}
		}
	}

	private GLFWWindowMaximizeCallback createMaximizeCallback () {
		return new GLFWWindowMaximizeCallback() {
			@Override
			public void invoke (long windowHandle, final boolean maximized) {
				window.postRunnable(new Runnable() {
					@Override
					public void run () {
						if (windowListener != null) {
							windowListener.maximized(maximized);
						}
					}
				});
			}
		};
	}

	private GLFWWindowCloseCallback createCloseCallback () {
		return new GLFWWindowCloseCallback() {
			@Override
			public void invoke (final long windowHandle) {
				window.postRunnable(new Runnable() {
					@Override
					public void run () {
						if (windowListener != null) {
							if (!windowListener.closeRequested()) {
								GLFW.glfwSetWindowShouldClose(windowHandle, false);
							}
						}
					}
				});
			}
		};
	}

	private GLFWDropCallback createDropCallback () {
		return new GLFWDropCallback() {
			@Override
			public void invoke (final long windowHandle, final int count, final long names) {
				final String[] files = new String[count];
				for (int i = 0; i < count; i++) {
					files[i] = GLFWDropCallback.getName(names, i);
				}
				window.postRunnable(new Runnable() {
					@Override
					public void run () {
						if (windowListener != null) {
							windowListener.filesDropped(files);
						}
					}
				});
			}
		};
	}

	private GLFWWindowRefreshCallback createRefreshCallback () {
		return new GLFWWindowRefreshCallback() {
			@Override
			public void invoke (long windowHandle) {
				window.postRunnable(new Runnable() {
					@Override
					public void run () {
						if (windowListener != null) {
							windowListener.refreshRequested();
						}
					}
				});
			}
		};
	}

	public void dispose () {
		if (focusCallback != null) {
			GLFW.glfwSetWindowFocusCallback(windowHandle, null);
			focusCallback.free();
		}
		if (iconifyCallback != null) {
			GLFW.glfwSetWindowIconifyCallback(windowHandle, null);
			iconifyCallback.free();
		}
		if (maximizeCallback != null) {
			GLFW.glfwSetWindowMaximizeCallback(windowHandle, null);
			maximizeCallback.free();
		}
		if (closeCallback != null) {
			GLFW.glfwSetWindowCloseCallback(windowHandle, null);
			closeCallback.free();
		}
		if (dropCallback != null) {
			GLFW.glfwSetDropCallback(windowHandle, null);
			dropCallback.free();
		}
		if (refreshCallback != null) {
			GLFW.glfwSetWindowRefreshCallback(windowHandle, null);
			refreshCallback.free();
		}
	}
}
