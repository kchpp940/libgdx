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

package com.badlogic.gdx.tests;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.DefaultRichTextParser;
import com.badlogic.gdx.graphics.g2d.DefaultRichTextParser.RichTextSegment;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.RichTextStyle;
import com.badlogic.gdx.graphics.g2d.RichTextTagHandler.IconProvider;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.tests.utils.GdxTest;
import com.badlogic.gdx.utils.Array;

/** Demonstrates the rich text capabilities of BitmapFont and GlyphLayout.
 * <p>
 * This test shows:
 * <ul>
 * <li>Local color markup using [#RRGGBBAA] or color name tags</li>
 * <li>Stroke/outline markup using [stroke color=... width=...] tags</li>
 * <li>Icon placeholders using [icon=name] tags with custom IconProvider</li>
 * <li>Extensible tag parsing with custom RichTextTagHandler implementations</li>
 * </ul>
 * <p>
 * Example markup syntax:
 * <pre>
 * "Hello [RED]world[]! This text has [stroke color=#000000 width=2]stroke[] effect."
 * "Item: [icon=gold width=16 height=16] 100 gold coins"
 * "[b]Bold text[] and [i]italic text[] mixed together"
 * </pre>
 * @author libGDX extended rich text system */
public class RichTextTest extends GdxTest {

	private SpriteBatch batch;
	private BitmapFont font;
	private Texture iconTexture;
	private TextureRegion goldIcon;
	private TextureRegion silverIcon;
	private DefaultRichTextParser parser;
	private GlyphLayout layout;

	@Override
	public void create () {
		batch = new SpriteBatch();
		font = new BitmapFont();
		font.getData().markupEnabled = true;

		iconTexture = new Texture("data/icons.png");
		goldIcon = new TextureRegion(iconTexture, 0, 0, 16, 16);
		silverIcon = new TextureRegion(iconTexture, 16, 0, 16, 16);

		parser = new DefaultRichTextParser();
		parser.setIconProvider(new IconProvider() {
			@Override
			public TextureRegion getIcon (String iconName) {
				if ("gold".equals(iconName)) return goldIcon;
				if ("silver".equals(iconName)) return silverIcon;
				return null;
			}

			@Override
			public float getDefaultIconWidth () {
				return 16;
			}

			@Override
			public float getDefaultIconHeight () {
				return 16;
			}
		});

		layout = new GlyphLayout();

		Gdx.app.log("RichTextTest", "Rich text system initialized");
	}

	@Override
	public void render () {
		Gdx.gl.glClearColor(0.2f, 0.2f, 0.2f, 1);
		Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);

		batch.begin();

		float y = 500;
		float x = 50;

		y = drawColorExample(batch, x, y);
		y = drawStrokeExample(batch, x, y);
		y = drawIconExample(batch, x, y);
		y = drawMixedExample(batch, x, y);
		y = drawChatExample(batch, x, y);
		y = drawCustomHandlerExample(batch, x, y);

		batch.end();
	}

	private float drawColorExample (SpriteBatch batch, float x, float y) {
		String text = "Color: [RED]Red[] [GREEN]Green[] [BLUE]Blue[] [#FF8800]Orange[]";
		layout.setText(font, text);
		font.draw(batch, layout, x, y);
		return y - 30;
	}

	private float drawStrokeExample (SpriteBatch batch, float x, float y) {
		String text = "Stroke: [stroke color=#000000 width=2]Text with black stroke[] normal";
		layout.setText(font, text);
		font.draw(batch, layout, x, y);
		return y - 30;
	}

	private float drawIconExample (SpriteBatch batch, float x, float y) {
		String text = "Rewards: [icon=gold width=16 height=16] x100 [icon=silver width=16 height=16] x50";
		layout.setText(font, text);
		font.draw(batch, layout, x, y);

		drawIcons(batch, layout, x, y);
		return y - 30;
	}

	private float drawMixedExample (SpriteBatch batch, float x, float y) {
		String text = "[RED]HP[] [stroke color=#000000 width=1]85/100[] [GREEN]MP[] [stroke color=#000000 width=1]50/50[]";
		layout.setText(font, text);
		font.draw(batch, layout, x, y);
		return y - 30;
	}

	private float drawChatExample (SpriteBatch batch, float x, float y) {
		String text = "[Player1]: [GREEN]Hello[] [icon=gold width=16 height=16] +100 gold";
		layout.setText(font, text);
		font.draw(batch, layout, x, y);
		return y - 30;
	}

	private float drawCustomHandlerExample (SpriteBatch batch, float x, float y) {
		parser.registerHandler("rainbow", new com.badlogic.gdx.graphics.g2d.RichTextTagHandler() {
			@Override
			public void openTag (com.badlogic.gdx.graphics.g2d.RichTextTag tag, RichTextStyle style, Object context) {
				style.color = new Color(
					com.badlogic.gdx.math.MathUtils.random(0.5f, 1f),
					com.badlogic.gdx.math.MathUtils.random(0.5f, 1f),
					com.badlogic.gdx.math.MathUtils.random(0.5f, 1f),
					1f
				);
			}

			@Override
			public void closeTag (com.badlogic.gdx.graphics.g2d.RichTextTag tag, RichTextStyle style, Object context) {
			}
		});

		Array<RichTextSegment> segments = parser.parse("Normal [rainbow]Rainbow[] Normal", Color.WHITE);
		float currentX = x;
		for (RichTextSegment segment : segments) {
			font.setColor(segment.style.color != null ? segment.style.color : Color.WHITE);
			GlyphLayout segLayout = new GlyphLayout(font, segment.text);
			font.draw(batch, segLayout, currentX, y);
			currentX += segLayout.width;
		}
		font.setColor(Color.WHITE);
		return y - 30;
	}

	private void drawIcons (SpriteBatch batch, GlyphLayout layout, float baseX, float baseY) {
		Array<Object> icons = layout.icons;
		for (int i = 0; i < icons.size; i += 2) {
			int glyphIndex = (Integer)icons.get(i);
			TextureRegion icon = (TextureRegion)icons.get(i + 1);
			float iconWidth = layout.iconWidths.get(i / 2);
			float iconHeight = layout.iconHeights.get(i / 2);
			float iconOffsetY = layout.iconOffsetYs.get(i / 2);

			float iconX = baseX + getGlyphX(layout, glyphIndex);
			float iconY = baseY + iconOffsetY;

			batch.draw(icon, iconX, iconY, iconWidth, iconHeight);
		}
	}

	private float getGlyphX (GlyphLayout layout, int glyphIndex) {
		int currentIndex = 0;
		for (int i = 0; i < layout.runs.size; i++) {
			com.badlogic.gdx.graphics.g2d.GlyphLayout.GlyphRun run = layout.runs.get(i);
			for (int j = 0; j < run.glyphs.size; j++) {
				if (currentIndex == glyphIndex) {
					return run.x + run.xAdvances.get(j);
				}
				currentIndex++;
			}
		}
		return 0;
	}

	@Override
	public void dispose () {
		batch.dispose();
		font.dispose();
		iconTexture.dispose();
	}
}