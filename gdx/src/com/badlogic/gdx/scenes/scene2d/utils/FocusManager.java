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

import com.badlogic.gdx.Input.Keys;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.utils.FocusTraversal.FocusDirection;
import com.badlogic.gdx.utils.Null;

/** Centralizes focus management for a {@link Stage} so that keyboard, D-pad, and touch all share a single
 * focus state ({@link Stage#getKeyboardFocus()}). This manager is attached to a stage via
 * {@link Stage#setFocusManager(FocusManager)}; the stage will then route navigation key events to
 * {@link #handleKeyDown(int)} and touch events to {@link #handleTouchDown(Actor)} automatically.
 * <p>
 * Features:
 * <ul>
 * <li>Custom traversal strategies via {@link FocusTraversal} (default:
 * {@link DefaultFocusTraversal}).
 * <li>Cyclic navigation when {@link #setWrap(boolean) wrap} is enabled.
 * <li>Disabled / invisible actors are automatically skipped by the default traversal.
 * <li>Touch-to-focus: a {@link Focusable} actor hit by a touch-down event receives focus automatically.
 * <li>Optional focus-style rendering: when {@link #setDrawFocusStyle(boolean)} is enabled,
 * {@link #drawFocus(Batch)} draws the {@link FocusStyle} of the currently focused actor.
 * <li>DPad, arrow keys, Tab / Shift-Tab all drive the same traversal.
 * </ul>
 * Typical usage:
 * 
 * <pre>
 * Stage stage = new Stage();
 * stage.setFocusManager(new FocusManager(stage));
 * ...
 * // in render():
 * stage.act();
 * stage.draw();
 * </pre>
 * 
 * @author Trae */
public class FocusManager {
	private final Stage stage;
	private FocusTraversal traversal;
	private boolean wrap = true;
	private boolean drawFocusStyle = true;
	private boolean touchToFocus = true;
	private @Null FocusStyle defaultStyle;
	private final Vector2 tmp = new Vector2();

	public FocusManager (Stage stage) {
		this(stage, new DefaultFocusTraversal(stage));
	}

	public FocusManager (Stage stage, FocusTraversal traversal) {
		if (stage == null) throw new IllegalArgumentException("stage cannot be null.");
		if (traversal == null) throw new IllegalArgumentException("traversal cannot be null.");
		this.stage = stage;
		this.traversal = traversal;
		this.defaultStyle = createDefaultStyle();
	}

	private FocusStyle createDefaultStyle () {
		FocusStyle s = new FocusStyle();
		s.borderColor = new Color(1, 1, 1, 0.9f);
		s.borderWidth = 2;
		s.padding = 2;
		return s;
	}

	/** Handles a navigation key. Returns true if the key was consumed. This is normally called automatically
	 * by the {@link Stage}; users can also invoke it explicitly for custom input sources. Arrow / D-pad keys
	 * share the same keycode values ({@link Keys#LEFT} == {@link Keys#DPAD_LEFT}, etc), so both are handled
	 * by the same switch branches. */
	public boolean handleKeyDown (int keycode) {
		FocusDirection direction = null;
		switch (keycode) {
		case Keys.TAB:
			direction = UIUtils.shift() ? FocusDirection.previous : FocusDirection.next;
			break;
		case Keys.LEFT:
			direction = FocusDirection.left;
			break;
		case Keys.RIGHT:
			direction = FocusDirection.right;
			break;
		case Keys.UP:
			direction = FocusDirection.up;
			break;
		case Keys.DOWN:
			direction = FocusDirection.down;
			break;
		default:
			return false;
		}
		navigate(direction);
		return true;
	}

	/** Called by the {@link Stage} when a touch-down occurs on the given target. If
	 * {@link #isTouchToFocus()} is enabled and the target (or its nearest {@link Focusable} ascendant) is
	 * focusable, focus is transferred to it. Returns true if focus was changed. */
	public boolean handleTouchDown (Actor target) {
		if (!touchToFocus || target == null) return false;
		Actor focusable = target;
		while (focusable != null && !(focusable instanceof Focusable))
			focusable = focusable.getParent();
		if (focusable == null) return false;
		return setFocus(focusable);
	}

	/** Moves focus in the given direction, wrapping if {@link #isWrap()} is enabled. */
	public @Null Actor navigate (FocusDirection direction) {
		Actor current = stage.getKeyboardFocus();
		Actor next = traversal.traverse(current, direction, wrap);
		if (next != null && next != current) setFocus(next);
		return next;
	}

	/** Explicitly sets focus to the specified actor (which should normally implement {@link Focusable}).
	 * @return true if focus was successfully transferred. */
	public boolean setFocus (@Null Actor actor) {
		if (actor != null && !(actor instanceof Focusable)) {
			// Non-focusable actors may still accept keyboard focus; don't block them.
		}
		return stage.setKeyboardFocus(actor);
	}

	/** Draws the focus background for the currently focused actor, if any. Call this inside a Batch begin/end
	 * block if the manager's {@link #setDrawFocusStyle(boolean)} is enabled. The focus border is drawn via
	 * {@link #drawFocusBorder(ShapeRenderer)} using a separate ShapeRenderer pass. */
	public void drawFocus (Batch batch) {
		if (!drawFocusStyle) return;
		Actor focus = stage.getKeyboardFocus();
		if (focus == null) return;

		FocusStyle style = focus instanceof Focusable ? ((Focusable)focus).getFocusStyle() : null;
		if (style == null) style = defaultStyle;
		if (style == null) return;

		float pad = style.padding;
		focus.localToStageCoordinates(tmp.set(0, 0));
		float x = tmp.x - pad;
		float y = tmp.y - pad;
		float w = focus.getWidth() + pad * 2;
		float h = focus.getHeight() + pad * 2;

		if (style.background != null) {
			batch.setColor(style.tint == null ? Color.WHITE : style.tint);
			style.background.draw(batch, x, y, w, h);
			batch.setColor(Color.WHITE);
		}
	}

	/** Draws the focus border using a {@link ShapeRenderer}. Call between {@code begin()} and {@code end()}. */
	public void drawFocusBorder (ShapeRenderer shapes) {
		if (!drawFocusStyle) return;
		Actor focus = stage.getKeyboardFocus();
		if (focus == null) return;
		FocusStyle style = focus instanceof Focusable ? ((Focusable)focus).getFocusStyle() : null;
		if (style == null) style = defaultStyle;
		if (style == null) return;
		if (style.borderColor == null || style.borderWidth <= 0) return;

		float pad = style.padding;
		focus.localToStageCoordinates(tmp.set(0, 0));
		float x = tmp.x - pad;
		float y = tmp.y - pad;
		float w = focus.getWidth() + pad * 2;
		float h = focus.getHeight() + pad * 2;
		shapes.setColor(style.borderColor);
		shapes.rectLine(x, y, x + w, y, style.borderWidth);
		shapes.rectLine(x + w, y, x + w, y + h, style.borderWidth);
		shapes.rectLine(x + w, y + h, x, y + h, style.borderWidth);
		shapes.rectLine(x, y + h, x, y, style.borderWidth);
	}

	/** Called when the manager is detached from the stage. Default implementation is a no-op; subclasses may
	 * override to release resources. */
	public void dispose () {
	}

	public Stage getStage () {
		return stage;
	}

	public FocusTraversal getTraversal () {
		return traversal;
	}

	public void setTraversal (FocusTraversal traversal) {
		if (traversal == null) throw new IllegalArgumentException("traversal cannot be null.");
		this.traversal = traversal;
	}

	/** Whether navigation wraps at the start/end of the focus order. Default true. */
	public boolean isWrap () {
		return wrap;
	}

	public FocusManager setWrap (boolean wrap) {
		this.wrap = wrap;
		return this;
	}

	/** Whether the focus style is drawn by {@link #drawFocus(Batch)}. Default true. */
	public boolean isDrawFocusStyle () {
		return drawFocusStyle;
	}

	public FocusManager setDrawFocusStyle (boolean drawFocusStyle) {
		this.drawFocusStyle = drawFocusStyle;
		return this;
	}

	/** Whether touching a {@link Focusable} actor automatically grants it focus. Default true. */
	public boolean isTouchToFocus () {
		return touchToFocus;
	}

	public FocusManager setTouchToFocus (boolean touchToFocus) {
		this.touchToFocus = touchToFocus;
		return this;
	}

	/** Default focus style used when a focused actor does not supply its own. */
	public @Null FocusStyle getDefaultStyle () {
		return defaultStyle;
	}

	public FocusManager setDefaultStyle (@Null FocusStyle defaultStyle) {
		this.defaultStyle = defaultStyle;
		return this;
	}
}
