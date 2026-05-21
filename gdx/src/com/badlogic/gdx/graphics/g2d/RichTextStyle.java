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
import com.badlogic.gdx.utils.Array;

/** Defines a rich text style that can be applied to portions of text.
 * <p>
 * RichTextStyle supports:
 * <ul>
 * <li>Color - The text fill color</li>
 * <li>Stroke - Outline/stroke color and width</li>
 * <li>Icon - A TextureRegion to draw as an inline icon</li>
 * <li>Underline - Underline styling</li>
 * <li>Bold/Italic - Weight and style modifiers (requires font variants)</li>
 * </ul>
 * <p>
 * Styles are designed to be stackable - when parsing rich text, styles are pushed onto
 * a stack and popped when end tags are encountered.
 * @author libGDX extended rich text system */
public class RichTextStyle implements Cloneable {

	public static final RichTextStyle EMPTY = new RichTextStyle();

	public Color color;
	public Color strokeColor;
	public float strokeWidth;
	public boolean underlined;
	public boolean bold;
	public boolean italic;
	public TextureRegion icon;
	public float iconWidth;
	public float iconHeight;
	public float iconOffsetY;

	public RichTextStyle () {
		this.color = null;
		this.strokeColor = null;
		this.strokeWidth = 0;
		this.underlined = false;
		this.bold = false;
		this.italic = false;
		this.icon = null;
		this.iconWidth = 0;
		this.iconHeight = 0;
		this.iconOffsetY = 0;
	}

	public RichTextStyle (Color color) {
		this.color = color;
		this.strokeColor = null;
		this.strokeWidth = 0;
		this.underlined = false;
		this.bold = false;
		this.italic = false;
		this.icon = null;
		this.iconWidth = 0;
		this.iconHeight = 0;
		this.iconOffsetY = 0;
	}

	public void set (RichTextStyle other) {
		if (other.color != null) {
			if (color == null) color = new Color();
			color.set(other.color);
		} else {
			color = null;
		}
		if (other.strokeColor != null) {
			if (strokeColor == null) strokeColor = new Color();
			strokeColor.set(other.strokeColor);
		} else {
			strokeColor = null;
		}
		strokeWidth = other.strokeWidth;
		underlined = other.underlined;
		bold = other.bold;
		italic = other.italic;
		icon = other.icon;
		iconWidth = other.iconWidth;
		iconHeight = other.iconHeight;
		iconOffsetY = other.iconOffsetY;
	}

	public boolean hasStroke () {
		return strokeColor != null && strokeWidth > 0;
	}

	public boolean hasIcon () {
		return icon != null;
	}

	public boolean hasColor () {
		return color != null;
	}

	public void clear () {
		color = null;
		strokeColor = null;
		strokeWidth = 0;
		underlined = false;
		bold = false;
		italic = false;
		icon = null;
		iconWidth = 0;
		iconHeight = 0;
		iconOffsetY = 0;
	}

	@Override
	public RichTextStyle clone () {
		RichTextStyle style = new RichTextStyle();
		style.set(this);
		return style;
	}

	public String toString () {
		StringBuilder sb = new StringBuilder(64);
		sb.append("RichTextStyle{");
		if (color != null) sb.append("color=").append(color).append(", ");
		if (strokeColor != null) sb.append("stroke=").append(strokeColor).append(", w=").append(strokeWidth).append(", ");
		if (underlined) sb.append("underline, ");
		if (bold) sb.append("bold, ");
		if (italic) sb.append("italic, ");
		if (icon != null) sb.append("icon, ");
		if (sb.charAt(sb.length() - 2) == ',') sb.setLength(sb.length() - 2);
		sb.append('}');
		return sb.toString();
	}
}