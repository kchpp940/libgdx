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

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont.BitmapFontData;
import com.badlogic.gdx.graphics.g2d.BitmapFont.Glyph;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.DefaultPool;
import com.badlogic.gdx.utils.FloatArray;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.Justify;
import com.badlogic.gdx.utils.Null;
import com.badlogic.gdx.utils.Pool;
import com.badlogic.gdx.utils.Pool.Poolable;

/** Stores {@link GlyphRun runs} of glyphs for a piece of text. The text may contain newlines and color markup tags.
 * <p>
 * Where wrapping occurs is determined by {@link BitmapFontData#getWrapIndex(Array, int)}. Additionally, when
 * {@link BitmapFontData#markupEnabled} is true wrapping can occur at color start or end tags.
 * <p>
 * When wrapping occurs, whitespace is removed before and after the wrap position. Whitespace is determined by
 * {@link BitmapFontData#isWhitespace(char)}.
 * <p>
 * Glyphs positions are determined by {@link BitmapFontData#getGlyphs(GlyphRun, CharSequence, int, int, Glyph)}.
 * <p>
 * This class is not thread safe, even if synchronized externally, and must only be used from the game thread.
 * <p>
 * Internally {@code GlyphLayout} orchestrates four collaborators, each owning one stage of the layout pipeline:
 * <ol>
 * <li>{@link ColorRunState} — tracks the color stack (markup push/pop) and the pending/committed color latch.
 * <li>{@link GlyphRunBuilder} — collects glyphs from {@link BitmapFontData} and merges runs into the current line.
 * <li>{@link LineBreaker} — applies wrap or truncate when the line width exceeds {@code targetWidth}.
 * <li>{@link TextAligner} — computes run widths, justifies, and horizontally aligns the final runs.
 * </ol>
 * The public API (runs, colors, glyphCount, width, height) is unchanged.
 * @author Nathan Sweet
 * @author davebaol
 * @author Alexander Dorokhov
 * @author Thomas Creutzenberg */
public class GlyphLayout implements Poolable, LineBreaker.StateView {
	static private final Pool<GlyphRun> glyphRunPool = new DefaultPool<>(GlyphRun::new);
	static private final IntArray colorStack = new IntArray(4);

	/** Each run has the glyphs for a line of text.
	 * <p>
	 * Runs are pooled, so references should not be kept past the next call to
	 * {@link #setText(BitmapFont, CharSequence, int, int, Color, float, int, boolean, String)} or {@link #reset()}. */
	public final Array<GlyphRun> runs = new Array(1);

	/** Determines the colors of the glpyhs in the {@link #runs}. Entries are pairs where the first is the glyph index (across all
	 * runs) where the color starts and the second is the color encoded as ABGR8888.
	 * <p>
	 * For example: <code>[0, WHITE, 4, GREEN, 5, WHITE]</code><br>
	 * Glpyhs 0 to 3 are WHITE, 4 is GREEN and 5 to the end are WHITE.
	 * <p>
	 * The array is empty if there are no runs, otherwise it has at least two entries: <code>[0, startColor]</code> */
	public final IntArray colors = new IntArray(2);

	/** Number of glyphs across all {@link #runs}. */
	public int glyphCount;

	public float width, height;

	// Collaborators — one instance per layout, reused across calls to setText.
	private final ColorRunState colorState = new ColorRunState(colorStack);
	private final GlyphRunBuilder runBuilder = new GlyphRunBuilder(glyphRunPool, runs);
	private final LineBreaker lineBreaker = new LineBreaker();
	private final TextAligner aligner = new TextAligner();

	// Scratch: single-element array passed to GlyphRunBuilder.collectGlyphs so it can increment glyphCount.
	private final int[] glyphCountHolder = new int[1];

	private boolean markupEnabled;

	/** Creates an empty GlyphLayout. */
	public GlyphLayout () {
	}

	/** @see #setText(BitmapFont, CharSequence) */
	public GlyphLayout (BitmapFont font, CharSequence str) {
		setText(font, str);
	}

	/** @see #setText(BitmapFont, CharSequence) */
	public GlyphLayout (BitmapFont font, CharSequence str, Color color, float targetWidth, int halign, boolean wrap) {
		setText(font, str, color, targetWidth, halign, wrap);
	}

	/** @see #setText(BitmapFont, CharSequence) */
	public GlyphLayout (BitmapFont font, CharSequence str, int start, int end, Color color, float targetWidth, int halign,
		boolean wrap, String truncate) {
		setText(font, str, start, end, color, targetWidth, halign, wrap, truncate);
	}

	/** Calls {@link #setText(BitmapFont, CharSequence, int, int, Color, float, int, boolean, String) setText} with the whole
	 * string, the font's current color, and no alignment or wrapping. */
	public void setText (BitmapFont font, CharSequence str) {
		setText(font, str, 0, str.length(), font.getColor(), 0, Align.left, false, null);
	}

	/** Calls {@link #setText(BitmapFont, CharSequence, int, int, Color, float, int, boolean, String) setText} with the whole
	 * string and no truncation. */
	public void setText (BitmapFont font, CharSequence str, Color color, float targetWidth, int halign, boolean wrap) {
		setText(font, str, 0, str.length(), color, targetWidth, halign, wrap, null);
	}

	/** @param color The default color to use for the text (the BitmapFont {@link BitmapFont#getColor() color} is not used). If
	 *           {@link BitmapFontData#markupEnabled} is true, color markup tags in the specified string may change the color for
	 *           portions of the text.
	 * @param halign Horizontal alignment of the text, see {@link Align}.
	 * @param targetWidth The width used for alignment, line wrapping, and truncation. May be zero if those features are not used.
	 * @param truncate If not null and the width of the glyphs exceed targetWidth, the glyphs are truncated and the glyphs for the
	 *           specified truncate string are placed at the end. Empty string can be used to truncate without adding glyphs.
	 *           Truncate should not be used with text that contains multiple lines. Wrap is ignored if truncate is not null. */
	public void setText (BitmapFont font, CharSequence str, int start, int end, Color color, float targetWidth, int halign,
		boolean wrap, @Null String truncate) {
		setText(font, str, start, end, color, targetWidth, halign, wrap, Justify.None, truncate);
	}

	/** @param color The default color to use for the text (the BitmapFont {@link BitmapFont#getColor() color} is not used). If
	 *           {@link BitmapFontData#markupEnabled} is true, color markup tags in the specified string may change the color for
	 *           portions of the text.
	 * @param halign Horizontal alignment of the text, see {@link Align}.
	 * @param targetWidth The width used for alignment, line wrapping, and truncation. May be zero if those features are not used.
	 * @param justify Justification of the text, see {@link Justify}.
	 * @param truncate If not null and the width of the glyphs exceed targetWidth, the glyphs are truncated and the glyphs for the
	 *           specified truncate string are placed at the end. Empty string can be used to truncate without adding glyphs.
	 *           Truncate should not be used with text that contains multiple lines. Wrap is ignored if truncate is not null. */
	public void setText (BitmapFont font, CharSequence str, int start, int end, Color color, float targetWidth, int halign,
		boolean wrap, Justify justify, @Null String truncate) {

		// Phase 0: Setup — reset all collaborator state via reset(), then initialise with the new parameters.
		reset();

		BitmapFontData fontData = font.data;
		if (start == end) { // Empty string.
			height = fontData.capHeight;
			return;
		}

		if (wrap) targetWidth = Math.max(targetWidth, fontData.spaceXadvance * 3);
		boolean wrapOrTruncate = wrap || truncate != null;
		markupEnabled = fontData.markupEnabled;

		colorState.begin(color.toIntBits());
		colors.add(0, colorState.getNextColor());

		float down = fontData.down;
		boolean isLastRun = false;
		int runStart = start;

		// Phase 1: Scan source text — delimit runs on '\n', '[', or end-of-string.
		while (true) {
			int runEnd;
			boolean newline = false;
			if (start == end) {
				if (runStart == end) break;
				runEnd = end;
				isLastRun = true;
			} else {
				switch (str.charAt(start++)) {
				case '\n':
					runEnd = start - 1;
					newline = true;
					break;
				case '[':
					if (markupEnabled) {
						int length = colorState.parseColorMarkup(str, start, end);
						if (length >= 0) {
							runEnd = start - 1;
							start += length + 1;
							if (start == end)
								isLastRun = true;
							else
								colorState.setNextColor(colorState.peekStack());
							break;
						}
						if (length == ColorRunState.TAG_ESCAPE) start++;
					}
					// Fall through.
				default:
					continue;
				}
			}

			// Phase 2: Build the run — collect glyphs, commit color, merge, finalise line end.
			if (processRun(fontData, str, runStart, runEnd, newline, isLastRun, targetWidth, truncate, wrapOrTruncate)) break;

			// Phase 3: Advance to next line on newline.
			if (newline) {
				runBuilder.setLineRun(null);
				runBuilder.setLastGlyph(null);
				runBuilder.setY(runBuilder.getY() + (runEnd == runStart ? down * fontData.blankLineScale : down));
			}

			runStart = start;
		}

		// Phase 4: Finalize — compute heights, widths, justification and alignment.
		height = fontData.capHeight + Math.abs(runBuilder.getY());
		width = aligner.calculateWidthsAndJustify(fontData, runs, targetWidth, justify);
		aligner.alignRuns(runs, targetWidth, halign);
	}

	/** Orchestrates the collaborators for a single run:
	 * <ol>
	 * <li>{@link GlyphRunBuilder#collectGlyphs} — fill a GlyphRun via font data
	 * <li>{@link ColorRunState#commit} — record any pending color change
	 * <li>{@link GlyphRunBuilder#mergeRunIntoLine} — append the new run onto the current line
	 * <li>{@link GlyphRunBuilder#finalizeLineEnd} — update lastGlyph for inter-run kerning
	 * <li>{@link LineBreaker#tryWrapOrTruncate} — wrap or truncate if width exceeds targetWidth
	 * </ol>
	 * @return true if truncation was applied (caller should exit the main loop) */
	private boolean processRun (BitmapFontData fontData, CharSequence str, int runStart, int runEnd, boolean newline,
		boolean isLastRun, float targetWidth, String truncate, boolean wrapOrTruncate) {

		// Step 1: collect glyphs via the builder (increments glyphCount through the holder).
		glyphCountHolder[0] = glyphCount;
		GlyphRun run = runBuilder.collectGlyphs(fontData, str, runStart, runEnd, glyphCountHolder);
		glyphCount = glyphCountHolder[0];

		// Step 2: commit any pending color change into the colors array.
		colorState.commit(colors, glyphCount);

		// Step 3: merge the collected run into the current line (the builder frees empty runs).
		if (!runBuilder.mergeRunIntoLine(run)) return false;

		// Step 4: finalise the line end (last glyph kerning).
		runBuilder.finalizeLineEnd(fontData, newline || isLastRun);

		// Step 5: wrap or truncate if the line exceeds targetWidth.
		if (wrapOrTruncate && runBuilder.getLineRun() != null && runBuilder.getLineRun().glyphs.size > 0
			&& (newline || isLastRun)) {
			LineBreaker.BreakResult result = lineBreaker.tryWrapOrTruncate(fontData, runBuilder, this, targetWidth, truncate);
			if (result.truncated) return true;
			if (result.lineEmpty) return false;
		}

		return false;
	}

	// ----- LineBreaker.StateView implementation -----

	@Override
	public Pool<GlyphRun> glyphRunPool () {
		return glyphRunPool;
	}

	@Override
	public int getGlyphCount () {
		return glyphCount;
	}

	@Override
	public void setGlyphCount (int count) {
		glyphCount = count;
	}

	@Override
	public IntArray getColors () {
		return colors;
	}

	@Override
	public boolean isMarkupEnabled () {
		return markupEnabled;
	}

	@Override
	public Array<GlyphRun> getRuns () {
		return runs;
	}

	// ----- Poolable / state reset -----

	public void reset () {
		glyphRunPool.freeAll(runs);
		runs.clear();
		colors.clear();
		glyphCount = 0;
		width = 0;
		height = 0;
		markupEnabled = false;
		// Reset all collaborator state to prevent cross-layout contamination.
		colorState.reset();
		runBuilder.begin();
	}

	public String toString () {
		if (runs.size == 0) return "";
		StringBuilder buffer = new StringBuilder(128);
		buffer.append(width);
		buffer.append('x');
		buffer.append(height);
		buffer.append('\n');
		for (int i = 0, n = runs.size; i < n; i++) {
			buffer.append(runs.get(i).toString());
			buffer.append('\n');
		}
		buffer.setLength(buffer.length() - 1);
		return buffer.toString();
	}

	public enum WrapState {
		notWrapped, wrapped, lastWrapped
	}

	/** Stores glyphs and positions for a line of text.
	 * @author Nathan Sweet */
	static public class GlyphRun implements Poolable {
		public Array<Glyph> glyphs = new Array();

		/** Contains glyphs.size+1 entries:<br>
		 * The first entry is the X offset relative to the drawing position.<br>
		 * Subsequent entries are the X advance relative to previous glyph position.<br>
		 * The last entry is the width of the last glyph. */
		public FloatArray xAdvances = new FloatArray();

		public float x, y, width;

		public WrapState wrapState;

		void appendRun (GlyphRun run) {
			glyphs.addAll(run.glyphs);
			// Remove the width of the last glyph. The first xadvance of the appended run has kerning for the last glyph of this run.
			if (xAdvances.notEmpty()) xAdvances.size--;
			xAdvances.addAll(run.xAdvances);
		}

		public void reset () {
			glyphs.clear();
			xAdvances.clear();
			wrapState = WrapState.notWrapped;
		}

		public String toString () {
			StringBuilder buffer = new StringBuilder(glyphs.size + 32);
			Array<Glyph> glyphs = this.glyphs;
			for (int i = 0, n = glyphs.size; i < n; i++) {
				Glyph g = glyphs.get(i);
				buffer.append((char)g.id);
			}
			buffer.append(", ");
			buffer.append(x);
			buffer.append(", ");
			buffer.append(y);
			buffer.append(", ");
			buffer.append(width);
			buffer.append(", ");
			buffer.append(wrapState);
			return buffer.toString();
		}
	}
}
