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

/** Single source of truth for test asset paths shared across <b>all</b> backends.
 *
 * <p>These constants are fully platform-agnostic — every backend (Lwjgl3, Lwjgl2, Headless,
 * Android, GWT, iOS RoboVM) references them.  Do not hard-code {@code "data"} or
 * {@code "data/uiskin.json"} anywhere in launcher or test code; use these constants
 * instead.</p>
 *
 * <p>The values here mirror the canonical file layout under
 * {@code tests/gdx-tests-android/assets/}.  If the asset directory layout changes, update
 * this class — not every launcher.</p> */
public final class TestAssets {

	/** Root of all test data, relative to the internal assets path. */
	public static final String ASSETS_ROOT = "data";

	/** Default UI skin used by the test chooser and many demos. */
	public static final String SKIN_PATH = ASSETS_ROOT + "/uiskin.json";

	/** Sub-directory for 2D test data (shaders, images, etc.). */
	public static final String G2D_ROOT = ASSETS_ROOT + "/g2d";

	/** Sub-directory for 3D test data (models, materials, shaders). */
	public static final String G3D_ROOT = ASSETS_ROOT + "/g3d";

	/** Sub-directory for map/tiled test data. */
	public static final String MAPS_ROOT = ASSETS_ROOT + "/maps";

	/** Sub-directory for GLSL shader test files. */
	public static final String SHADERS_ROOT = ASSETS_ROOT + "/shaders";

	/** Sub-directory for i18n test bundles. */
	public static final String I18N_ROOT = ASSETS_ROOT + "/i18n";

	private TestAssets () {
	}
}
