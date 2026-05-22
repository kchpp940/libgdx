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

import com.badlogic.gdx.ApplicationAdapter;
import com.badlogic.gdx.ApplicationListener;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Graphics;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3WindowConfiguration;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.ui.ScrollPane;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.scenes.scene2d.ui.Table;
import com.badlogic.gdx.scenes.scene2d.ui.TextButton;
import com.badlogic.gdx.scenes.scene2d.utils.ChangeListener;
import com.badlogic.gdx.tests.utils.CommandLineOptions;
import com.badlogic.gdx.tests.utils.GdxTestWrapper;
import com.badlogic.gdx.tests.utils.GdxTests;
import com.badlogic.gdx.tests.utils.TestAssets;
import com.badlogic.gdx.tests.utils.TestLaunchConfig;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.utils.viewport.ScreenViewport;

/** Single entry point for the libGDX test suite on the Lwjgl3 backend.
 *
 * <p>All run-time behaviour (window size, GL mode, asset location, chooser UI) is sourced from
 * {@link TestAssets} and {@link TestLaunchConfig}.  If you want to change default behaviour,
 * change it there rather than in this thin main class.</p>
 *
 * <p>Usage:</p>
 *
 * <pre>
 * # Open the chooser:
 * ./gradlew tests:gdx-tests-lwjgl3:launchTestsLwjgl3
 *
 * # Launch a specific test directly:
 * ./gradlew tests:gdx-tests-lwjgl3:launchTestsLwjgl3 --args='SpriteBatchTest --gl30'
 * </pre> */
public class TestsLauncherMain {

	public static void main (String[] argv) {
		CommandLineOptions options = new CommandLineOptions(argv);
		TestsLauncher.runLwjgl3(options, () -> new TestChooser(options));
	}

	static class TestChooser extends ApplicationAdapter {
		private final CommandLineOptions options;
		private Stage stage;
		private Skin skin;
		private TextButton lastClickedTestButton;

		TestChooser (CommandLineOptions options) {
			this.options = options;
		}

		@Override
		public void create () {
			System.out.println("OpenGL renderer: " + Gdx.graphics.getGLVersion().getRendererString());
			System.out.println("OpenGL vendor: " + Gdx.graphics.getGLVersion().getVendorString());

			final Preferences prefs = Gdx.app.getPreferences(TestLaunchConfig.Lwjgl3.PREFERENCES_NAME);

			stage = new Stage(new ScreenViewport());
			Gdx.input.setInputProcessor(stage);
			skin = new Skin(Gdx.files.internal(TestAssets.SKIN_PATH));

			Table container = new Table();
			stage.addActor(container);
			container.setFillParent(true);

			Table table = new Table();

			ScrollPane scroll = new ScrollPane(table, skin);
			scroll.setSmoothScrolling(false);
			scroll.setFadeScrollBars(false);
			stage.setScrollFocus(scroll);

			int tableSpace = 4;
			table.pad(10).defaults().expandX().space(tableSpace);
			for (final String testName : GdxTests.getNames()) {
				final TextButton testButton = new TextButton(testName, skin);
				testButton.setDisabled(!options.isTestCompatible(testName));
				testButton.setName(testName);
				table.add(testButton).fillX();
				table.row();
				testButton.addListener(new ChangeListener() {
					@Override
					public void changed (ChangeEvent event, Actor actor) {
						ApplicationListener test = GdxTests.newTest(testName);
						Lwjgl3WindowConfiguration winConfig = new Lwjgl3WindowConfiguration();
						winConfig.setTitle(testName);
						winConfig.setWindowedMode(TestLaunchConfig.Lwjgl3.WINDOW_WIDTH,
							TestLaunchConfig.Lwjgl3.WINDOW_HEIGHT);
						winConfig.setWindowPosition(
							((Lwjgl3Graphics)Gdx.graphics).getWindow().getPositionX() + 40,
							((Lwjgl3Graphics)Gdx.graphics).getWindow().getPositionY() + 40);
						winConfig.useVsync(false);
						((Lwjgl3Application)Gdx.app).newWindow(
							new GdxTestWrapper(test, options.logGLErrors), winConfig);
						System.out.println("Started test: " + testName);
						prefs.putString(TestLaunchConfig.Lwjgl3.PREF_LAST_TEST, testName);
						prefs.flush();
						if (testButton != lastClickedTestButton) {
							testButton.setColor(Color.CYAN);
							if (lastClickedTestButton != null) {
								lastClickedTestButton.setColor(Color.WHITE);
							}
							lastClickedTestButton = testButton;
						}
					}
				});
			}

			container.add(scroll).grow();
			container.row();

			lastClickedTestButton = (TextButton)table.findActor(prefs.getString(TestLaunchConfig.Lwjgl3.PREF_LAST_TEST));
			if (lastClickedTestButton != null) {
				lastClickedTestButton.setColor(Color.CYAN);
				scroll.layout();
				float scrollY = lastClickedTestButton.getY() + scroll.getScrollHeight() / 2
					+ lastClickedTestButton.getHeight() / 2 + tableSpace * 2 + 20;
				scroll.scrollTo(0, scrollY, 0, 0, false, false);

				stage.act(1f);
				stage.act(1f);
				stage.draw();
			}
		}

		@Override
		public void render () {
			ScreenUtils.clear(0, 0, 0, 1);
			stage.act();
			stage.draw();
		}

		@Override
		public void resize (int width, int height) {
			stage.getViewport().update(width, height, true);
		}

		@Override
		public void dispose () {
			skin.dispose();
			stage.dispose();
		}
	}
}
