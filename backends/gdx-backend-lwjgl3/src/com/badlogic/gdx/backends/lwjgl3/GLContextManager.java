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

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.utils.Array;
import org.lwjgl.glfw.GLFW;

public class GLContextManager {
	private Lwjgl3Window currentWindow;
	private final Array<Lwjgl3Window> windows;

	public GLContextManager (Array<Lwjgl3Window> windows) {
		this.windows = windows;
	}

	public void switchContext (Lwjgl3Window window) {
		if (currentWindow != window) {
			makeCurrent(window);
			currentWindow = window;
		}
	}

	private void makeCurrent (Lwjgl3Window window) {
		Lwjgl3Graphics graphics = window.getGraphics();
		Lwjgl3Input input = window.getInput();

		Gdx.graphics = graphics;
		Gdx.gl32 = graphics.getGL32();
		Gdx.gl31 = Gdx.gl32 != null ? Gdx.gl32 : graphics.getGL31();
		Gdx.gl30 = Gdx.gl31 != null ? Gdx.gl31 : graphics.getGL30();
		Gdx.gl20 = Gdx.gl30 != null ? Gdx.gl30 : graphics.getGL20();
		Gdx.gl = Gdx.gl20;
		Gdx.input = input;

		GLFW.glfwMakeContextCurrent(window.getWindowHandle());
	}

	public Lwjgl3Window getCurrentWindow () {
		return currentWindow;
	}

	public void setCurrentWindow (Lwjgl3Window window) {
		this.currentWindow = window;
	}

	public void clearCurrentContext () {
		currentWindow = null;
	}
}
