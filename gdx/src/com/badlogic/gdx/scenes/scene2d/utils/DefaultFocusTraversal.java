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

import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.utils.FocusTraversal.FocusDirection;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Null;

/** Default {@link FocusTraversal} implementation used by {@link FocusManager}. Collects all focusable actors
 * in the stage and resolves movement by:
 * <ul>
 * <li>{@link FocusDirection#next next}/{@link FocusDirection#previous previous}: scanning the actor hierarchy
 * from top-left to bottom-right (rough layout order) and wrapping when requested.
 * <li>{@link FocusDirection#left left}/{@link FocusDirection#right right}/{@link FocusDirection#up up}/
 * {@link FocusDirection#down down}: finding the closest actor whose center is in the requested direction
 * relative to the current actor's center.
 * </ul>
 * Actors that are not visible, not touchable, or implement {@link Disableable} and report disabled are
 * automatically skipped.
 * @author Trae */
public class DefaultFocusTraversal implements FocusTraversal {
	private final Stage stage;
	private final Vector2 tmp = new Vector2();
	private final Vector2 tmp2 = new Vector2();

	public DefaultFocusTraversal (Stage stage) {
		if (stage == null) throw new IllegalArgumentException("stage cannot be null.");
		this.stage = stage;
	}

	/** Returns true if the given actor should be skipped during traversal. The default implementation skips
	 * actors that are null, not visible, not touchable, or that implement {@link Disableable} and return
	 * {@code true} from {@link Disableable#isDisabled()}. Subclasses may override to add additional filters
	 * (for example, skipping actors that belong to a hidden {@link com.badlogic.gdx.scenes.scene2d.ui.Window}). */
	protected boolean isFocusable (Actor actor) {
		if (actor == null) return false;
		if (!(actor instanceof Focusable)) return false;
		if (!actor.isVisible()) return false;
		if (!actor.isTouchable()) return false;
		if (!actor.ascendantsVisible()) return false;
		if (actor instanceof Disableable && ((Disableable)actor).isDisabled()) return false;
		return true;
	}

	/** Collects all focusable actors into the supplied array, in the order they should be traversed for
	 * {@link FocusDirection#next next} / {@link FocusDirection#previous previous} movements. The default
	 * implementation performs a depth-first pre-order walk of the actor hierarchy, which matches the
	 * order actors are typically added to a {@link com.badlogic.gdx.scenes.scene2d.ui.Table} or
	 * {@link com.badlogic.gdx.scenes.scene2d.ui.Window}. Subclasses may override to reorder actors (eg
	 * sort by stage coordinates). */
	protected void collectFocusables (com.badlogic.gdx.scenes.scene2d.Group root,
		com.badlogic.gdx.utils.Array<Actor> out) {
		collectRecursive(root, out);
	}

	private void collectRecursive (com.badlogic.gdx.scenes.scene2d.Group group,
		com.badlogic.gdx.utils.Array<Actor> out) {
		com.badlogic.gdx.utils.Array<Actor> children = group.getChildren();
		for (int i = 0, n = children.size; i < n; i++) {
			Actor a = children.get(i);
			if (isFocusable(a)) out.add(a);
			if (a instanceof com.badlogic.gdx.scenes.scene2d.Group)
				collectRecursive((com.badlogic.gdx.scenes.scene2d.Group)a, out);
		}
	}

	@Override
	public @Null Actor traverse (@Null Actor current, FocusDirection direction, boolean wrap) {
		com.badlogic.gdx.utils.Array<Actor> focusables = new com.badlogic.gdx.utils.Array<>(true, 16, Actor.class);
		collectFocusables(stage.getRoot(), focusables);
		if (focusables.size == 0) return null;

		if (direction == FocusDirection.next || direction == FocusDirection.previous || current == null) {
			return linearTraverse(focusables, current, direction, wrap);
		}
		return spatialTraverse(focusables, current, direction, wrap);
	}

	private @Null Actor linearTraverse (com.badlogic.gdx.utils.Array<Actor> focusables, @Null Actor current,
		FocusDirection direction, boolean wrap) {
		int index;
		if (current == null) {
			index = direction == FocusDirection.previous ? focusables.size - 1 : 0;
		} else {
			index = focusables.indexOf(current, true);
			if (index == -1)
				index = direction == FocusDirection.previous ? focusables.size - 1 : 0;
			else
				index += direction == FocusDirection.previous ? -1 : 1;
		}

		if (focusables.size == 1) return focusables.get(0);

		for (int i = 0, n = focusables.size; i < n; i++) {
			if (index < 0) {
				if (!wrap) return current;
				index = focusables.size - 1;
			} else if (index >= focusables.size) {
				if (!wrap) return current;
				index = 0;
			}
			Actor candidate = focusables.get(index);
			if (isFocusable(candidate)) return candidate;
			index += direction == FocusDirection.previous ? -1 : 1;
		}
		return current;
	}

	private @Null Actor spatialTraverse (com.badlogic.gdx.utils.Array<Actor> focusables, Actor current,
		FocusDirection direction, boolean wrap) {
		current.localToStageCoordinates(tmp.set(current.getWidth() / 2f, current.getHeight() / 2f));
		float cx = tmp.x, cy = tmp.y;

		Actor best = null;
		float bestScore = Float.POSITIVE_INFINITY;
		for (int i = 0, n = focusables.size; i < n; i++) {
			Actor a = focusables.get(i);
			if (a == current) continue;
			a.localToStageCoordinates(tmp2.set(a.getWidth() / 2f, a.getHeight() / 2f));
			float dx = tmp2.x - cx;
			float dy = tmp2.y - cy;
			if (!matchesDirection(dx, dy, direction)) continue;
			float score = score(dx, dy, direction);
			if (score < bestScore) {
				bestScore = score;
				best = a;
			}
		}
		if (best != null) return best;
		if (wrap) return linearTraverse(focusables, current,
			direction == FocusDirection.up || direction == FocusDirection.left ? FocusDirection.previous
				: FocusDirection.next,
			true);
		return current;
	}

	private static boolean matchesDirection (float dx, float dy, FocusDirection direction) {
		switch (direction) {
		case left:
			return dx < 0 && Math.abs(dx) >= Math.abs(dy) * 0.75f;
		case right:
			return dx > 0 && Math.abs(dx) >= Math.abs(dy) * 0.75f;
		case up:
			return dy > 0 && Math.abs(dy) >= Math.abs(dx) * 0.75f;
		case down:
			return dy < 0 && Math.abs(dy) >= Math.abs(dx) * 0.75f;
		default:
			return false;
		}
	}

	private static float score (float dx, float dy, FocusDirection direction) {
		switch (direction) {
		case left:
			return -dx + Math.abs(dy) * 2f;
		case right:
			return dx + Math.abs(dy) * 2f;
		case up:
			return -dy + Math.abs(dx) * 2f;
		case down:
			return dy + Math.abs(dx) * 2f;
		default:
			return 0;
		}
	}
}
