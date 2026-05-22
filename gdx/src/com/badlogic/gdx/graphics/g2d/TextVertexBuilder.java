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
import com.badlogic.gdx.graphics.g2d.BitmapFont.Glyph;
import com.badlogic.gdx.graphics.g2d.GlyphLayout.GlyphRun;
import com.badlogic.gdx.utils.IntArray;
import com.badlogic.gdx.utils.NumberUtils;

/** Iterates the glyphs of a {@link GlyphLayout} and invokes a callback for each glyph with its effective color and drawing
 * position.
 * <p>
 * BitmapFontCache previously duplicated this traversal in {@code addToCache} and {@code tint}, each re-implementing the same
 * per-page bookkeeping (glyph index tracking, color-lookup by glyph count, etc.). {@code TextVertexBuilder} centralises that
 * traversal so that vertex generation, colouring and any future per-glyph operations (e.g. per-glyph effects) are expressed as
 * a single, trivial callback, decoupling the layout traversal from the vertex-cache representation.
 * <p>
 * Usage:
 *
 * <pre>
 * TextVertexBuilder builder = new TextVertexBuilder(layout);
 * builder.traverse(null, new GlyphVisitor() {
 *     public void accept (Glyph glyph, float x, float y, float colorFloatBits, int page, int glyphIndex) { ... }
 * });
 * </pre>
 */
public class TextVertexBuilder {
	/** Callback invoked for every glyph in the layout. */
	public interface GlyphVisitor {
		/** @param glyphIndex the index of this glyph across all runs (0..layout.glyphCount-1); useful for bookkeeping such as
		 *           {@code pageGlyphIndices} in {@link BitmapFontCache} */
		void accept (Glyph glyph, float x, float y, float colorFloatBits, int page, int glyphIndex);
	}

	private static final Color scratchColor = new Color(1, 1, 1, 1);

	private final GlyphLayout layout;

	public TextVertexBuilder (GlyphLayout layout) {
		this.layout = layout;
	}

	/** Iterates the layout and invokes {@code visitor} once per glyph.
	 * @param tint if non-null, each layout color is multiplied by this tint before being passed to the visitor (used by
	 *           {@link BitmapFontCache#tint(Color)}) */
	public void traverse (Color tint, GlyphVisitor visitor) {
		IntArray colors = layout.colors;
		int colorsIndex = 0;
		int nextColorGlyphIndex = 0;
		float lastColorFloatBits = 0;
		int glyphIndex = 0;
		boolean applyTint = tint != null && tint.toFloatBits() != Color.WHITE_FLOAT_BITS;

		for (int i = 0, n = layout.runs.size; i < n; i++) {
			GlyphRun run = layout.runs.get(i);
			Object[] glyphs = run.glyphs.items;
			float[] xAdvances = run.xAdvances.items;
			float gx = run.x, gy = run.y;
			for (int ii = 0, nn = run.glyphs.size; ii < nn; ii++) {
				if (glyphIndex == nextColorGlyphIndex) {
					int abgr = colors.get(++colorsIndex);
					if (applyTint) {
						Color.abgr8888ToColor(scratchColor, abgr);
						lastColorFloatBits = scratchColor.mul(tint).toFloatBits();
					} else {
						lastColorFloatBits = NumberUtils.intToFloatColor(abgr);
					}
					nextColorGlyphIndex = ++colorsIndex < colors.size ? colors.get(colorsIndex) : -1;
				}
				gx += xAdvances[ii];
				Glyph glyph = (Glyph)glyphs[ii];
				visitor.accept(glyph, gx, gy, lastColorFloatBits, glyph.page, glyphIndex);
				glyphIndex++;
			}
		}
	}

	/** Convenience: counts the glyphs per page for the associated layout (used by {@link BitmapFontCache#requireGlyphs}). */
	public int[] countPerPage (int pageCount) {
		int[] counts = new int[pageCount];
		for (int i = 0, n = layout.runs.size; i < n; i++) {
			GlyphRun run = layout.runs.get(i);
			Object[] glyphs = run.glyphs.items;
			for (int ii = 0, nn = run.glyphs.size; ii < nn; ii++)
				counts[((Glyph)glyphs[ii]).page]++;
		}
		return counts;
	}

	/** Convenience: writes per-page glyph indices (matching the order of {@link #traverse(Color, GlyphVisitor)}) into the
	 * given arrays. {@code out[i]} is filled with the global glyph index of every glyph belonging to page {@code i}. */
	public void writeGlyphIndices (IntArray[] out) {
		int glyphIndex = 0;
		for (int i = 0, n = layout.runs.size; i < n; i++) {
			GlyphRun run = layout.runs.get(i);
			Object[] glyphs = run.glyphs.items;
			for (int ii = 0, nn = run.glyphs.size; ii < nn; ii++) {
				int page = ((Glyph)glyphs[ii]).page;
				if (out[page] != null) out[page].add(glyphIndex);
				glyphIndex++;
			}
		}
	}
}
