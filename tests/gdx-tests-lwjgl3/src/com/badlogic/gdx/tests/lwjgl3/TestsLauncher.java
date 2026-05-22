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

package com.badlogic.gdx.tests.lwjgl3;

import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.tests.utils.CommandLineOptions;
import com.badlogic.gdx.tests.utils.GdxTestWrapper;
import com.badlogic.gdx.tests.utils.GdxTests;
import com.badlogic.gdx.tests.utils.TestAssets;
import com.badlogic.gdx.tests.utils.TestLaunchConfig;
import com.badlogic.gdx.utils.Os;
import com.badlogic.gdx.utils.SharedLibraryLoader;

/** Lwjgl3 backend launcher for the libGDX test/demo suite.
 *
 * <p>This class provides Lwjgl3-specific GL mode selection and entry points, while sourcing all
 * shared configuration (window size, asset paths, preferences keys) from {@link TestAssets} and
 * {@link TestLaunchConfig.Lwjgl3}.  It is the authoritative place for Lwjgl3 GL version switching;
 * do not duplicate the if/else chain in individual launcher classes.</p> */
public final class TestsLauncher {

	private TestsLauncher () {
	}

	/** Applies GL mode (GL20 / GL30 / GL31 / GL32 / ANGLE) and shader preamble to the given
	 * {@link Lwjgl3ApplicationConfiguration} based on the parsed command line options. */
	public static void applyGLConfig (Lwjgl3ApplicationConfiguration config, CommandLineOptions options) {
		if (options.gl30 || options.gl31 || options.gl32) {
			ShaderProgram.prependVertexCode = "#version 140\n#define varying out\n#define attribute in\n";
			ShaderProgram.prependFragmentCode = "#version 140\n#define varying in\n#define texture2D texture\n#define gl_FragColor fragColor\nout vec4 fragColor;\n";
		}

		if (options.gl32) {
			config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL32, 4, 6);
		} else if (options.gl31) {
			config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL31, 4, 5);
		} else if (options.gl30) {
			if (SharedLibraryLoader.os == Os.MacOsX) {
				config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 3, 2);
			} else {
				config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.GL30, 4, 3);
			}
		} else if (options.angle) {
			config.setOpenGLEmulation(Lwjgl3ApplicationConfiguration.GLEmulation.ANGLE_GLES20, 0, 0);
			if (SharedLibraryLoader.os == Os.MacOsX) {
				config.useVsync(false);
				config.setForegroundFPS(60);
			}
		}
	}

	/** Creates a default {@link Lwjgl3ApplicationConfiguration} configured with the shared
	 * constants (window size from {@link TestLaunchConfig.Lwjgl3}, GL mode). Callers may override
	 * individual fields afterwards. */
	public static Lwjgl3ApplicationConfiguration defaultLwjgl3Config (CommandLineOptions options) {
		Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
		config.setWindowedMode(TestLaunchConfig.Lwjgl3.WINDOW_WIDTH,
			TestLaunchConfig.Lwjgl3.WINDOW_HEIGHT);
		config.setTitle(TestLaunchConfig.Lwjgl3.TITLE);
		applyGLConfig(config, options);
		return config;
	}

	/** Entry point for the Lwjgl3 backend.
	 * <ul>
	 *   <li>If {@link CommandLineOptions#startupTestName} is set and resolves to a valid test,
	 *       launches that test directly.</li>
	 *   <li>Otherwise falls back to the test chooser provided by {@code chooserSupplier}.</li>
	 * </ul> */
	public static void runLwjgl3 (CommandLineOptions options,
		java.util.function.Supplier<ApplicationListener> chooserSupplier) {
		Lwjgl3ApplicationConfiguration config = defaultLwjgl3Config(options);
		if (options.startupTestName != null) {
			ApplicationListener test = GdxTests.newTest(options.startupTestName);
			if (test != null) {
				new Lwjgl3Application(new GdxTestWrapper(test, options.logGLErrors), config);
				return;
			}
		}
		new Lwjgl3Application(chooserSupplier.get(), config);
	}
}
