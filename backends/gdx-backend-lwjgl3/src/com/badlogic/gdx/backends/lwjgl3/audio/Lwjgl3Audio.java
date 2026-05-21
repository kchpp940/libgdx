
package com.badlogic.gdx.backends.lwjgl3.audio;

import com.badlogic.gdx.Audio;

public interface Lwjgl3Audio extends Audio {

	void update ();

	/** Sets the current window context so that subsequently created {@link com.badlogic.gdx.audio.Sound} /
	 * {@link com.badlogic.gdx.audio.Music} instances and their OpenAL sources are attributed to the window
	 * identified by {@code windowHandle}. Pass {@code -1} to clear the context. */
	void setCurrentWindowContext (long windowHandle);

	/** Clears the current window context set by {@link #setCurrentWindowContext(long)}. */
	void clearCurrentWindowContext ();

	/** Stops and releases all {@link com.badlogic.gdx.audio.Music} instances and all active OpenAL sources whose
	 * ownership was attributed to the window identified by {@code windowHandle}.
	 *
	 * Called by the application when a window is closed, so that resources created by that window's
	 * {@link com.badlogic.gdx.ApplicationListener} are cleaned up without affecting any other window. */
	void disposeWindow (long windowHandle);
}
