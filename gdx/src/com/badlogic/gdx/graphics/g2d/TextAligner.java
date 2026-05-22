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

package com.badlogic.gdx.graphics.g2d;

import com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData;
import com.badlogic.gdx.graphics.g2d.BitmapFont.Glyph;
import com.badlogic.gdx.graphics.g2d.GlyphLayout.GlyphRun;
import com.badlogic.gdx.graphics.g2d.GlyphLayout.WrapState;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Justify;

/** Computes run widths, applies justification, and horizontally aligns the runs produced by
 * {@link GlyphRunBuilder} / {@link LineBreaker}.
 * <p>
 * Isolates the final post-layout phase from the rest of the pipeline. After the main loop produces the final run list, this object:
 * <ol>
 * <li>Computes per-run {@code width} by accumulating x-advances (accounting for glyphs that extend past subsequent glyphs).
 * <li>Applies justification when requested.
 * <li>Horizontally aligns the runs within {@code targetWidth}.
 * </ol> */
public class TextAligner {

	/** Computes {@code run.width} for every run and the layout {@code width}, applying justification when requested. */
	public float calculateWidthsAndJustify (BitmapFontData fontData, Array<GlyphRun> runs, float targetWidth, Justify justify) {
		float width = 0;
		Object[] runsItems = runs.items;
		for (int i = 0, n = runs.size; i < n; i++) {
			GlyphRun run = (GlyphRun)runsItems[i];
			float[] xAdvances = run.xAdvances.items;
			float runWidth = run.x + xAdvances[0], max = 0; // run.x is needed to ensure floats are rounded same as above.
			Object[] glyphs = run.glyphs.items;
			int gaps = 0;
			for (int ii = 0, nn = run.glyphs.size;;) {
				Glyph glyph = (Glyph)glyphs[ii];
				float glyphWidth = GlyphRunBuilder.getGlyphWidth(glyph, fontData);
				max = Math.max(max, runWidth + glyphWidth); // A glyph can extend past the right edge of subsequent glyphs.
				ii++;
				runWidth += xAdvances[ii];
				if (ii >= nn) break;
				if (justify.matchChar(glyph.id)) gaps++;
			}
			run.width = Math.max(runWidth, max) - run.x;
			justifyRun(run, targetWidth, gaps, justify);
			width = Math.max(width, run.x + run.width);
		}
		return width;
	}

	private void justifyRun (GlyphRun run, float targetWidth, int gaps, Justify justify) {
		if (gaps == 0 || !shouldJustify(justify, run.wrapState)) return;

		float pad = targetWidth - run.width;
		if (pad <= 0.0f) return;
		pad /= gaps;

		float[] xAdvances = run.xAdvances.items;
		Object[] glyphs = run.glyphs.items;
		for (int i = 0, n = run.glyphs.size - 1; i < n;) {
			Glyph glyph = (Glyph)glyphs[i];
			i++;
			if (justify.matchChar(glyph.id)) xAdvances[i] += pad;
		}
		run.width = targetWidth;
	}

	private static boolean shouldJustify (Justify justify, WrapState wrapState) {
		switch (justify) {
		case WrappedLinesBySpace:
		case WrappedLinesByGlyph:
			if (wrapState == WrapState.lastWrapped) return true;
			// Fall through.
		case ParagraphBySpace:
		case ParagraphByGlyph:
			return wrapState == WrapState.wrapped;
		case AllLinesBySpace:
		case AllLinesByGlyph:
			return true;
		}
		return false;
	}

	/** Aligns runs to center or right of {@code targetWidth}. Requires {@code run.width} to have been set first. */
	public void alignRuns (Array<GlyphRun> runs, float targetWidth, int halign) {
		if ((halign & Align.left) != 0) return;
		boolean center = (halign & Align.center) != 0;
		Object[] runsItems = runs.items;
		for (int i = 0, n = runs.size; i < n; i++) {
			GlyphRun run = (GlyphRun)runsItems[i];
			run.x += center ? 0.5f * (targetWidth - run.width) : targetWidth - run.width;
		}
	}
}
