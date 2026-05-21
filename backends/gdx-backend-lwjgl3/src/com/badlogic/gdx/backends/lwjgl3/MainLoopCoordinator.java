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

import com.badlogic.gdx.backends.lwjgl3.audio.Lwjgl3Audio;
import com.badlogic.gdx.utils.Array;
import org.lwjgl.glfw.GLFW;

public class MainLoopCoordinator {
	private final Lwjgl3Audio audio;
	private final GLContextManager contextManager;
	private final WindowLifecycleManager lifecycleManager;
	private final ResourceCleanupManager cleanupManager;
	private final RunnableExecutor runnableExecutor;
	private final Sync sync;
	private final Lwjgl3ApplicationConfiguration config;

	private volatile boolean running = true;

	public MainLoopCoordinator (Lwjgl3Audio audio, GLContextManager contextManager, WindowLifecycleManager lifecycleManager,
		ResourceCleanupManager cleanupManager, RunnableExecutor runnableExecutor, Sync sync,
		Lwjgl3ApplicationConfiguration config) {
		this.audio = audio;
		this.contextManager = contextManager;
		this.lifecycleManager = lifecycleManager;
		this.cleanupManager = cleanupManager;
		this.runnableExecutor = runnableExecutor;
		this.sync = sync;
		this.config = config;
	}

	public void runLoop () {
		while (running && lifecycleManager.hasWindows()) {
			audio.update();

			boolean haveWindowsRendered = processWindows();

			GLFW.glfwPollEvents();

			boolean shouldRequestRendering = runnableExecutor.executePendingRunnables();
			if (shouldRequestRendering) {
				requestRenderingForAllWindows();
			}

			processClosedWindows();

			handleFrameTiming(haveWindowsRendered, lifecycleManager.getTargetFramerate());
		}
	}

	private boolean processWindows () {
		lifecycleManager.prepareFrame();
		boolean haveWindowsRendered = false;

		for (Lwjgl3Window window : lifecycleManager.getWindows()) {
			contextManager.switchContext(window);
			haveWindowsRendered |= lifecycleManager.updateWindow(window);
			lifecycleManager.checkWindowClose(window);
		}

		return haveWindowsRendered;
	}

	private void processClosedWindows () {
		Array<Lwjgl3Window> closedWindows = lifecycleManager.getClosedWindows();
		for (Lwjgl3Window closedWindow : closedWindows) {
			boolean isLastWindow = lifecycleManager.getWindows().size == 1;
			cleanupManager.disposeWindow(closedWindow, isLastWindow);
		}
	}

	private void requestRenderingForAllWindows () {
		for (Lwjgl3Window window : lifecycleManager.getWindows()) {
			if (!window.getGraphics().isContinuousRendering()) {
				window.requestRendering();
			}
		}
	}

	private void handleFrameTiming (boolean haveWindowsRendered, int targetFramerate) {
		if (!haveWindowsRendered) {
			try {
				Thread.sleep(1000 / config.idleFPS);
			} catch (InterruptedException e) {
			}
		} else if (targetFramerate > 0) {
			sync.sync(targetFramerate);
		}
	}

	public void stop () {
		running = false;
	}

	public interface RunnableExecutor {
		boolean executePendingRunnables ();
	}
}
