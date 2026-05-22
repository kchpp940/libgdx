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
import com.badlogic.gdx.utils.Pool;

/** Collects glyphs for a slice of source text and merges the resulting {@link GlyphRun} into the layout's run list.
 * <p>
 * Isolates three concerns that were previously inlined inside {@code GlyphLayout.setText}:
 * <ol>
 * <li>Obtaining a pooled {@code GlyphRun} and populating it via {@link BitmapFontData#getGlyphs}.
 * <li>Tracking the "last glyph of the previous run" for inter-run kerning.
 * <li>Merging the collected run into the current line's run (or starting a new line run if needed).
 * </ol>
 * Line-break decisions (wrap / truncate) are delegated to {@link LineBreaker}; this builder does not mutate runs beyond
 * appending. */
public class GlyphRunBuilder {
	private final Pool<GlyphRun> pool;
	/** Shared reference to the layout's {@link GlyphLayout#runs} array. */
	private final Array<GlyphRun> runs;

	/** Y coordinate for new runs (advanced by {@link LineBreaker} on wrap). */
	private float y;
	/** The run currently being accumulated for the active line. */
	private GlyphRun lineRun;
	/** Last glyph of the previous run, used for kerning at the boundary between runs. */
	private Glyph lastGlyph;

	public GlyphRunBuilder (Pool<GlyphRun> pool, Array<GlyphRun> runs) {
		this.pool = pool;
		this.runs = runs;
	}

	/** Called at the start of a layout. */
	public void begin () {
		y = 0;
		lineRun = null;
		lastGlyph = null;
	}

	public float getY () {
		return y;
	}

	public void setY (float y) {
		this.y = y;
	}

	public GlyphRun getLineRun () {
		return lineRun;
	}

	public void setLineRun (GlyphRun lineRun) {
		this.lineRun = lineRun;
	}

	public Glyph getLastGlyph () {
		return lastGlyph;
	}

	public void setLastGlyph (Glyph lastGlyph) {
		this.lastGlyph = lastGlyph;
	}

	/** Collects glyphs for [{@code runStart}, {@code runEnd}) and returns the (possibly empty) run. The caller passes the
	 * current total {@code glyphCount} so it can be incremented by the number of glyphs collected. */
	public GlyphRun collectGlyphs (BitmapFontData fontData, CharSequence str, int runStart, int runEnd, int[] glyphCountHolder) {
		GlyphRun run = pool.obtain();
		run.x = 0;
		run.y = y;
		fontData.getGlyphs(run, str, runStart, runEnd, lastGlyph);
		glyphCountHolder[0] += run.glyphs.size;
		return run;
	}

	/** Merges {@code run} into {@link #lineRun}. If the collected run is empty it is freed; otherwise it is either stored as
	 * the first run of the line or appended via {@link GlyphRun#appendRun(GlyphRun)}.
	 * @return true if there is now a line run to process (either the collected run or a pre-existing one) */
	public boolean mergeRunIntoLine (GlyphRun run) {
		if (run.glyphs.size == 0) {
			pool.free(run);
			return lineRun != null;
		}
		if (lineRun == null) {
			lineRun = run;
			runs.add(lineRun);
		} else {
			lineRun.appendRun(run);
			pool.free(run);
		}
		return true;
	}

	/** Updates {@link #lastGlyph} for inter-run kerning. When the line ends, the last glyph's x-advance is replaced by its
	 * visual width. */
	public void finalizeLineEnd (BitmapFontData fontData, boolean lineHasEnded) {
		if (lineHasEnded) {
			setLastGlyphXAdvance(fontData, lineRun);
			lastGlyph = null;
		} else {
			lastGlyph = lineRun.glyphs.peek();
		}
	}

	/** Returns the distance from the glyph's drawing position to its right edge, in pixels. */
	public static float getGlyphWidth (Glyph glyph, BitmapFontData fontData) {
		return (glyph.fixedWidth ? glyph.xadvance : glyph.width + glyph.xoffset) * fontData.scaleX - fontData.padRight;
	}

	/** Returns an X offset for the first glyph so when drawn, none of it is left of the line's drawing position. */
	public static float getLineOffset (Array<Glyph> glyphs, BitmapFontData fontData) {
		Glyph first = glyphs.first();
		return (first.fixedWidth ? 0 : -first.xoffset * fontData.scaleX) - fontData.padLeft;
	}

	/** Sets the x-advance of the last glyph to use its visual width instead of x-advance. */
	public static void setLastGlyphXAdvance (BitmapFontData fontData, GlyphRun run) {
		Glyph last = run.glyphs.peek();
		if (!last.fixedWidth) run.xAdvances.items[run.xAdvances.size - 1] = getGlyphWidth(last, fontData);
	}
}
