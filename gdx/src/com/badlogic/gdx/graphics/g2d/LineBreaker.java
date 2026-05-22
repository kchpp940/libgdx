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
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.Pool;

/** Applies line-wrap and truncation to the line run accumulated by {@link GlyphRunBuilder}.
 * <p>
 * Encapsulates the "width-fits / doesn't fit" loop (including iterative wrapping) and the truncation-with-ellipsis logic that
 * were previously deep inside {@code GlyphLayout.setText}. This object is purely functional — it reads / writes
 * {@link GlyphRunBuilder} state (line run, Y) and the layout's {@link IntArray colors} / {@code glyphCount} via a
 * {@link StateView}, but it has no knowledge of markup or color semantics.
 * <p>
 * Instances are stateless (no mutable internal state) — the {@link BreakResult} is reused across calls to avoid allocation. */
public class LineBreaker {
	/** Callbacks / state the breaker reads from and writes to. Keeping these behind a single interface avoids threading
	 * individual parameters through every helper method and keeps the breaker decoupled from concrete layout state. */
	public interface StateView {
		/** The shared glyph run pool (for wrapping truncate runs). */
		Pool<GlyphRun> glyphRunPool ();

		/** Total glyphs across all runs (updated on wrap / truncate). */
		int getGlyphCount ();

		void setGlyphCount (int count);

		/** The {@link GlyphLayout#colors} array. */
		IntArray getColors ();

		/** Whether markup is enabled (controls color index rewriting on wrap). */
		boolean isMarkupEnabled ();

		/** The layout's runs array (wrapped runs are appended here). */
		Array<GlyphRun> getRuns ();
	}

	private static final float epsilon = 0.0001f;

	/** Result of {@link #tryWrapOrTruncate}, reused across calls to avoid allocation. */
	public static class BreakResult {
		/** True when the layout was truncated (caller must exit the main loop). */
		public boolean truncated;
		/** True when the wrapped line run was all whitespace (caller should treat as "nothing to keep"). */
		public boolean lineEmpty;

		/** Resets both flags to false before each {@link #tryWrapOrTruncate} call. */
		void reset () {
			truncated = false;
			lineEmpty = false;
		}
	}

	private final BreakResult result = new BreakResult();

	/** Tries to wrap or truncate {@code lineRun} if its accumulated width exceeds {@code targetWidth}.
	 * <p>
	 * Iterates through the run's x-advances. When a glyph doesn't fit:
	 * <ul>
	 * <li>If truncation is enabled, truncates in place and sets {@link BreakResult#truncated}.
	 * <li>Otherwise wraps at {@link BitmapFontData#getWrapIndex}, advances {@code state.getY()}, and loops again (a wrapped
	 * line may itself need further wrapping).
	 * </ul>
	 * The {@link GlyphRunBuilder} is updated in-place so the caller can continue iterating.
	 * <p>
	 * The returned {@link BreakResult} is a reference to the breaker's internal result object; it is valid only until
	 * the next call to this method. */
	public BreakResult tryWrapOrTruncate (BitmapFontData fontData, GlyphRunBuilder runBuilder, StateView state,
		float targetWidth, String truncate) {
		result.reset();
		GlyphRun lineRun = runBuilder.getLineRun();
		float down = fontData.down;

		float runWidth = lineRun.xAdvances.first() + lineRun.xAdvances.get(1);
		for (int i = 2; i < lineRun.xAdvances.size; i++) {
			Glyph glyph = lineRun.glyphs.get(i - 1);
			float glyphWidth = GlyphRunBuilder.getGlyphWidth(glyph, fontData);
			if (runWidth + glyphWidth - epsilon <= targetWidth) {
				runWidth += lineRun.xAdvances.items[i];
				continue;
			}

			if (truncate != null) {
				truncate(fontData, state, lineRun, targetWidth, truncate);
				result.truncated = true;
				return result;
			}

			int wrapIndex = fontData.getWrapIndex(lineRun.glyphs, i);
			if ((wrapIndex == 0 && lineRun.x == 0) // Require at least one glyph per line.
				|| wrapIndex >= lineRun.glyphs.size) { // Wrap at least the glyph that didn't fit.
				wrapIndex = i - 1;
			}
			GlyphRun newLine = wrap(fontData, state, lineRun, wrapIndex);
			if (newLine == null) {
				result.lineEmpty = true;
				runBuilder.setLineRun(null);
				return result;
			}
			runBuilder.setLineRun(newLine);

			runBuilder.setY(runBuilder.getY() + down);
			newLine.x = 0;
			newLine.y = runBuilder.getY();

			runWidth = newLine.xAdvances.first() + newLine.xAdvances.get(1);
			i = 1;
		}
		return result;
	}

	/** Appends the truncation string to the end of {@code run}, trimming glyphs that don't fit. */
	private void truncate (BitmapFontData fontData, StateView state, GlyphRun run, float targetWidth, String truncate) {
		int originalGlyphCount = run.glyphs.size;

		GlyphRun truncateRun = state.glyphRunPool().obtain();
		fontData.getGlyphs(truncateRun, truncate, 0, truncate.length(), null);
		float truncateWidth = 0;
		if (truncateRun.xAdvances.size > 0) {
			GlyphRunBuilder.setLastGlyphXAdvance(fontData, truncateRun);
			float[] xAdvances = truncateRun.xAdvances.items;
			for (int i = 1, n = truncateRun.xAdvances.size; i < n; i++) // Skip first for tight bounds.
				truncateWidth += xAdvances[i];
		}
		targetWidth -= truncateWidth;

		// Determine visible glyphs.
		int count = 0;
		float width = run.x;
		float[] xAdvances = run.xAdvances.items;
		while (count < run.xAdvances.size) {
			float xAdvance = xAdvances[count];
			width += xAdvance;
			if (width > targetWidth) break;
			count++;
		}

		if (count > 1) {
			// Some run glyphs fit, append truncate glyphs.
			run.glyphs.truncate(count - 1);
			run.xAdvances.truncate(count);
			GlyphRunBuilder.setLastGlyphXAdvance(fontData, run);
			if (truncateRun.xAdvances.size > 0)
				run.xAdvances.addAll(truncateRun.xAdvances, 1, truncateRun.xAdvances.size - 1);
		} else {
			// No run glyphs fit, use only truncate glyphs.
			run.glyphs.clear();
			run.xAdvances.clear();
			run.xAdvances.addAll(truncateRun.xAdvances);
		}

		int droppedGlyphCount = originalGlyphCount - run.glyphs.size;
		if (droppedGlyphCount > 0) {
			state.setGlyphCount(state.getGlyphCount() - droppedGlyphCount);
			if (state.isMarkupEnabled()) {
				IntArray colors = state.getColors();
				while (colors.size > 2 && colors.get(colors.size - 2) >= state.getGlyphCount())
					colors.size -= 2;
			}
		}

		run.glyphs.addAll(truncateRun.glyphs);
		state.setGlyphCount(state.getGlyphCount() + truncate.length());

		state.glyphRunPool().free(truncateRun);
	}

	/** Breaks a run into two runs at the specified wrapIndex.
	 * @return the second run, or null if it would be all whitespace */
	private GlyphRun wrap (BitmapFontData fontData, StateView state, GlyphRun first, int wrapIndex) {
		first.wrapState = GlyphLayout.WrapState.wrapped;
		Array<Glyph> glyphs2 = first.glyphs;
		int glyphCount = first.glyphs.size;
		FloatArray xAdvances2 = first.xAdvances;

		// Skip whitespace before the wrap index.
		int firstEnd = wrapIndex;
		for (; firstEnd > 0; firstEnd--)
			if (!fontData.isWhitespace((char)glyphs2.get(firstEnd - 1).id)) break;

		// Skip whitespace after the wrap index.
		int secondStart = wrapIndex;
		for (; secondStart < glyphCount; secondStart++)
			if (!fontData.isWhitespace((char)glyphs2.get(secondStart).id)) break;

		GlyphRun second = null;
		if (secondStart < glyphCount) {
			second = state.glyphRunPool().obtain();
			second.wrapState = GlyphLayout.WrapState.lastWrapped;

			Array<Glyph> glyphs1 = second.glyphs;
			glyphs1.addAll(glyphs2, 0, firstEnd);
			glyphs2.removeRange(0, secondStart - 1);
			first.glyphs = glyphs1;
			second.glyphs = glyphs2;

			FloatArray xAdvances1 = second.xAdvances;
			xAdvances1.addAll(xAdvances2, 0, firstEnd + 1);
			xAdvances2.removeRange(1, secondStart);
			xAdvances2.items[0] = GlyphRunBuilder.getLineOffset(glyphs2, fontData);
			first.xAdvances = xAdvances1;
			second.xAdvances = xAdvances2;

			int firstGlyphCount = first.glyphs.size;
			int secondGlyphCount = second.glyphs.size;
			int droppedGlyphCount = glyphCount - firstGlyphCount - secondGlyphCount;
			state.setGlyphCount(state.getGlyphCount() - droppedGlyphCount);

			if (state.isMarkupEnabled() && droppedGlyphCount > 0) {
				IntArray colors = state.getColors();
				int reductionThreshold = state.getGlyphCount() - secondGlyphCount;
				for (int i = colors.size - 2; i >= 2; i -= 2) {
					int colorChangeIndex = colors.get(i);
					if (colorChangeIndex <= reductionThreshold) break;
					colors.set(i, colorChangeIndex - droppedGlyphCount);
				}
			}
		} else {
			// Second run is empty, just trim whitespace glyphs from end of first run.
			glyphs2.truncate(firstEnd);
			xAdvances2.truncate(firstEnd + 1);

			int droppedGlyphCount = secondStart - firstEnd;
			if (droppedGlyphCount > 0) {
				state.setGlyphCount(state.getGlyphCount() - droppedGlyphCount);
				if (state.isMarkupEnabled()) {
					IntArray colors = state.getColors();
					if (colors.get(colors.size - 2) > state.getGlyphCount()) {
						int lastColor = colors.peek();
						while (colors.get(colors.size - 2) > state.getGlyphCount())
							colors.size -= 2;
						colors.set(colors.size - 2, state.getGlyphCount());
						colors.set(colors.size - 1, lastColor);
					}
				}
			}
		}

		if (firstEnd == 0) {
			// If the first run is now empty, remove it.
			state.glyphRunPool().free(first);
			state.getRuns().pop();
		} else
			GlyphRunBuilder.setLastGlyphXAdvance(fontData, first);

		return second;
	}
}
