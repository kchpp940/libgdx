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

package com.badlogic.gdx.scenes.scene2d.utils;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.Null;

/** Describes the visual presentation applied to an actor that currently has focus. A focus style is typically
 * drawn around or behind the focused actor by the {@link FocusManager} each frame.
 * <p>
 * The style contains a {@link Drawable} background, a border color, a padding applied to the actor's bounds,
 * and a tint color multiplied with the drawable. All fields are optional; when null the stage default is used.
 * @author Trae */
public class FocusStyle {
	/** Background drawn behind the focused actor. May be null. */
	public @Null Drawable background;
	/** Border color drawn as a thin rectangle around the focused actor. May be null. */
	public @Null Color borderColor;
	/** Width in pixels of the border rectangle. 0 means no border is drawn. */
	public float borderWidth;
	/** Padding added around the actor's bounds when drawing the focus background / border. */
	public float padding;
	/** Tint color multiplied with the background drawable. May be null to use white (no tint). */
	public @Null Color tint;

	public FocusStyle () {
	}

	public FocusStyle (FocusStyle style) {
		background = style.background;
		borderColor = style.borderColor == null ? null : new Color(style.borderColor);
		borderWidth = style.borderWidth;
		padding = style.padding;
		tint = style.tint == null ? null : new Color(style.tint);
	}

	/** Drawable drawn behind the focused actor. May be null. */
	public @Null Drawable getBackground () {
		return background;
	}

	public FocusStyle setBackground (@Null Drawable background) {
		this.background = background;
		return this;
	}

	public @Null Color getBorderColor () {
		return borderColor;
	}

	public FocusStyle setBorderColor (@Null Color borderColor) {
		this.borderColor = borderColor;
		return this;
	}

	public float getBorderWidth () {
		return borderWidth;
	}

	public FocusStyle setBorderWidth (float borderWidth) {
		this.borderWidth = borderWidth;
		return this;
	}

	public float getPadding () {
		return padding;
	}

	public FocusStyle setPadding (float padding) {
		this.padding = padding;
		return this;
	}

	public @Null Color getTint () {
		return tint;
	}

	public FocusStyle setTint (@Null Color tint) {
		this.tint = tint;
		return this;
	}
}
