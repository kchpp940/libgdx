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

public class InputStateManager {
	private final Lwjgl3Input input;
	private final WindowEventDispatcher eventDispatcher;
	private long windowHandle;

	public InputStateManager (Lwjgl3Input input, WindowEventDispatcher eventDispatcher, long windowHandle) {
		this.input = input;
		this.eventDispatcher = eventDispatcher;
		this.windowHandle = windowHandle;
		initializeInput();
	}

	private void initializeInput () {
		input.windowHandleChanged(windowHandle);
	}

	public void windowHandleChanged (long windowHandle) {
		this.windowHandle = windowHandle;
		input.windowHandleChanged(windowHandle);
	}

	public void update () {
		if (!eventDispatcher.isIconified()) {
			input.update();
		}
	}

	public void prepareNextFrame () {
		if (!eventDispatcher.isIconified()) {
			input.prepareNext();
		}
	}

	public void resetPollingStates () {
		input.resetPollingStates();
	}

	public void dispose () {
		input.dispose();
	}

	public Lwjgl3Input getInput () {
		return input;
	}
}
