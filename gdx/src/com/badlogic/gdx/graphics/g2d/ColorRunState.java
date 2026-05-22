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
import com.badlogic.gdx.graphics.Colors;
import com.badlogic.gdx.utils.IntArray;

/** Tracks inline color state during text layout.
 * <p>
 * Owns two concerns that were previously spread across {@link GlyphLayout} as static / local state:
 * <ol>
 * <li>A stack (push / pop) used while scanning markup tags such as {@code [RED]...[]}.
 * <li>A "next-color → current-color" latch that defers recording a color change into the layout's {@link GlyphLayout#colors
 * colors} array until the next run of glyphs is actually collected.
 * </ol>
 * Keeping these concerns in one object means the rest of the pipeline (glyph collection, line breaking, alignment) never needs
 * to know about markup or the color stack.
 * <p>
 * Lifecycle: {@link #begin(int)} initialises the state for a new layout. {@link #reset()} is the normal cleanup path (called from
 * {@link GlyphLayout#reset()}); if the caller needs to discard state mid-layout (e.g. due to a thrown exception) it can also invoke
 * {@link #reset()} directly. */
public class ColorRunState {
	/** Tag parse result: not a tag. */
	public static final int TAG_NONE = -1;
	/** Tag parse result: a {@code [[} escape. */
	public static final int TAG_ESCAPE = -2;

	private final IntArray stack;

	/** The color currently active (last value committed to {@link GlyphLayout#colors}). */
	private int currentColor;
	/** Pending color that will become {@link #currentColor} on the next {@link #commit(IntArray, int)}. */
	private int nextColor;

	public ColorRunState (IntArray stack) {
		this.stack = stack;
	}

	/** Resets the state with the given default color. Called at the start of every {@link GlyphLayout#setText} call via
	 * {@link GlyphLayout#reset()}. */
	public void begin (int startColor) {
		stack.clear();
		stack.add(startColor);
		currentColor = startColor;
		nextColor = startColor;
	}

	/** Returns the color currently on top of the stack (used after parsing a markup tag). */
	public int peekStack () {
		return stack.peek();
	}

	/** Reads the pending next color (set by the scanning phase). */
	public int getNextColor () {
		return nextColor;
	}

	/** Called by the scanning phase when a markup tag sets a new pending color (typically from {@link #peekStack()}). */
	public void setNextColor (int nextColor) {
		this.nextColor = nextColor;
	}

	/** Commits the pending color into {@code colors} at the given glyph count, coalescing consecutive color changes into a
	 * single entry. Matches the original {@code GlyphLayout.commitColorChange} behaviour exactly. */
	public void commit (IntArray colors, int glyphCount) {
		if (nextColor == currentColor) return;
		if (colors.get(colors.size - 2) == glyphCount) {
			// Consecutive color changes, or after an empty run, or at the beginning of the string.
			colors.set(colors.size - 1, nextColor);
		} else {
			colors.add(glyphCount);
			colors.add(nextColor);
		}
		currentColor = nextColor;
	}

	/** Parses a color markup tag starting at {@code str.charAt(start)} (the character immediately after the opening
	 * {@code '['}).
	 * @return &ge; 0: length of the tag contents (the stack has been updated); {@link #TAG_NONE}: not a tag;
	 *         {@link #TAG_ESCAPE}: a {@code [[} escape */
	public int parseColorMarkup (CharSequence str, int start, int end) {
		if (start == end) return TAG_NONE; // String ended with "[".
		switch (str.charAt(start)) {
		case '#':
			int color = 0;
			for (int i = start + 1; i < end; i++) {
				char ch = str.charAt(i);
				if (ch == ']') {
					if (i < start + 2 || i > start + 9) break; // Illegal number of hex digits.
					if (i - start < 8) color = color << (9 - (i - start) << 2) | 0xff; // RRGGBB or fewer chars.
					stack.add(Integer.reverseBytes(color));
					return i - start;
				}
				color = (color << 4) + ch;
				if (ch >= '0' && ch <= '9')
					color -= '0';
				else if (ch >= 'A' && ch <= 'F')
					color -= 'A' - 10;
				else if (ch >= 'a' && ch <= 'f')
					color -= 'a' - 10;
				else
					break; // Unexpected character in hex color.
			}
			return TAG_NONE;
		case '[': // "[[" is an escaped left square bracket.
			return TAG_ESCAPE;
		case ']': // "[]" is a "pop" color tag.
			if (stack.size > 1) stack.pop();
			return 0;
		}
		// Parse named color.
		for (int i = start + 1; i < end; i++) {
			char ch = str.charAt(i);
			if (ch != ']') continue;
			Color color = Colors.get(str.subSequence(start, i).toString());
			if (color == null) return TAG_NONE; // Unknown color name.
			stack.add(color.toIntBits());
			return i - start;
		}
		return TAG_NONE; // Unclosed color tag.
	}

	/** Clears the color stack. Normally called at the end of every layout; also safe to call on error paths. */
	public void reset () {
		stack.clear();
	}
}
