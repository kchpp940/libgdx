/*******************************************************************************
 * Copyright 2024 See AUTHORS file.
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

package com.badlogic.gdx.tests.utils;

/** Centralised launch-time configuration for the libGDX test/demo suite.
 *
 * <p>This class is organised in three logical sections:</p>
 * <ul>
 *   <li><b>Platform-agnostic</b> — safe to reference from <b>any</b> backend.  Every launcher should source
 *       these.</li>
 *   <li><b>Per-backend defaults</b> — inner classes holding the canonical default values for each
 *       backend's configuration object.  Launcher classes should pull from these inner classes rather than
 *       hard-coding the same literals five times across five backends.</li>
 *   <li><b>Backend identifiers</b> — canonical backend enum used by Gradle tasks and launcher dispatch.</li>
 * </ul>
 *
 * <p>Note: Android, GWT and iOS do <b>not</b> set titles or window dimensions through their Java config
 * objects — those come from {@code AndroidManifest.xml}, {@code index.html} and {@code Info.plist.xml}
 * respectively.  The inner classes for those backends only document the shared parameters each backend
 * <i>does</i> accept through Java.</p> */
public final class TestLaunchConfig {

	// ═══════════════════════════════════════════════════════════════════════════
	// Platform-agnostic — safe to use on every backend
	// ═══════════════════════════════════════════════════════════════════════════

	/** Canonical backend identifiers, used by Gradle tasks and launcher dispatch. */
	public enum Backend {
		Lwjgl3,
		Lwjgl2,
		Headless,
		Android,
		GWT,
		IOSRoboVM
	}

	// ═══════════════════════════════════════════════════════════════════════════
	// Per-backend defaults
	// ═══════════════════════════════════════════════════════════════════════════

	/** Defaults for the Lwjgl3 backend
	 * ({@code com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration}). */
	public static final class Lwjgl3 {
		/** Default chooser window width. */
		public static final int WINDOW_WIDTH = 640;
		/** Default chooser window height. */
		public static final int WINDOW_HEIGHT = 480;
		/** Fallback title when no specific test name is given. */
		public static final String TITLE = "libGDX Tests";
		/** Preferences node for remembering the last-selected test. */
		public static final String PREFERENCES_NAME = "lwjgl3-tests";
		/** Key for the last-run test name stored in {@link #PREFERENCES_NAME}. */
		public static final String PREF_LAST_TEST = "LastTest";

		private Lwjgl3 () {
		}
	}

	/** Defaults for the legacy Lwjgl2 backend
	 * ({@code com.badlogic.gdx.backends.lwjgl.LwjglApplicationConfiguration}). */
	public static final class Lwjgl2 {
		/** Default chooser window width. */
		public static final int WINDOW_WIDTH = 640;
		/** Default chooser window height. */
		public static final int WINDOW_HEIGHT = 480;
		/** Fallback title when no specific test name is given. */
		public static final String TITLE = "libGDX Tests";

		private Lwjgl2 () {
		}
	}

	/** Defaults for the Headless backend. */
	public static final class Headless {
		private Headless () {
		}
	}

	/** Defaults for the Android backend
	 * ({@code com.badlogic.gdx.backends.android.AndroidApplicationConfiguration}).
	 *
	 * <p>Window dimensions and title come from {@code AndroidManifest.xml}; this class only documents
	 * Android-specific Java-configurable defaults.</p> */
	public static final class Android {
		/** Default value for {@code useImmersiveMode}. */
		public static final boolean USE_IMMERSIVE_MODE = true;
		/** Default value for {@code useRotationVectorSensor}. */
		public static final boolean USE_ROTATION_VECTOR_SENSOR = true;
		/** Default value for {@code useGyroscope}. */
		public static final boolean USE_GYROSCOPE = true;
		/** Default value for {@code renderUnderCutout}. */
		public static final boolean RENDER_UNDER_CUTOUT = true;

		private Android () {
		}
	}

	/** Defaults for the GWT backend
	 * ({@code com.badlogic.gdx.backends.gwt.GwtApplicationConfiguration}).
	 *
	 * <p>Window dimensions and title come from {@code index.html}.</p> */
	public static final class Gwt {
		/** Default value for {@code useGyroscope}. */
		public static final boolean USE_GYROSCOPE = true;
		/** Default vertical padding for the GWT canvas. */
		public static final int PAD_VERTICAL = 150;
		/** Name of the URL query parameter that enables WebGL2 (GL30 emulation). */
		public static final String URL_PARAM_USE_GL30 = "useGL30";

		private Gwt () {
		}
	}

	/** Defaults for the iOS RoboVM backend
	 * ({@code com.badlogic.gdx.backends.iosrobovm.IOSApplicationConfiguration}).
	 *
	 * <p>Window dimensions and title come from {@code Info.plist.xml}.</p> */
	public static final class IosRoboVM {
		/** Default value for {@code useHaptics}. */
		public static final boolean USE_HAPTICS = true;

		private IosRoboVM () {
		}
	}

	// ═══════════════════════════════════════════════════════════════════════════
	// Deprecated aliases — kept for source compatibility with code that used the
	// old flat constant names.  New code should use the per-backend inner classes.
	// ═══════════════════════════════════════════════════════════════════════════

	/** @deprecated Use {@link Lwjgl3#WINDOW_WIDTH} or {@link Lwjgl2#WINDOW_WIDTH}. */
	@Deprecated
	public static final int DEFAULT_WINDOW_WIDTH = Lwjgl3.WINDOW_WIDTH;
	/** @deprecated Use {@link Lwjgl3#WINDOW_HEIGHT} or {@link Lwjgl2#WINDOW_HEIGHT}. */
	@Deprecated
	public static final int DEFAULT_WINDOW_HEIGHT = Lwjgl3.WINDOW_HEIGHT;
	/** @deprecated Use {@link Lwjgl3#TITLE} or {@link Lwjgl2#TITLE}. */
	@Deprecated
	public static final String DEFAULT_TITLE = Lwjgl3.TITLE;
	/** @deprecated Use {@link Lwjgl3#PREFERENCES_NAME}. */
	@Deprecated
	public static final String PREFERENCES_NAME = Lwjgl3.PREFERENCES_NAME;
	/** @deprecated Use {@link Lwjgl3#PREF_LAST_TEST}. */
	@Deprecated
	public static final String PREF_LAST_TEST = Lwjgl3.PREF_LAST_TEST;

	private TestLaunchConfig () {
	}
}
