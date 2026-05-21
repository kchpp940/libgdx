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
import com.badlogic.gdx.utils.Null;

/** Pluggable strategy that resolves the next actor to focus when a navigation event is received by the
 * {@link FocusManager}. A default implementation ({@link DefaultFocusTraversal}) provides spatial,
 * direction-aware traversal; users may supply their own to implement custom tab orders, group-based
 * traversal, etc.
 * @author Trae */
public interface FocusTraversal {
	/** Direction of focus movement supplied to {@link #traverse(Actor, FocusDirection, boolean)}. */
	public enum FocusDirection {
		left, right, up, down,
		/** Move forward in the default focus order (typically Tab key). */
		next,
		/** Move backward in the default focus order (typically Shift+Tab). */
		previous
	}

	/** Resolves the next actor to focus.
	 * @param current Actor that currently has focus, or null if no actor has focus.
	 * @param direction Direction of the requested movement.
	 * @param wrap If true, navigation should wrap around to the opposite end of the focus order instead of
	 *           stopping.
	 * @return Next actor to focus, or null if there is no suitable actor and wrapping is disabled. */
	public @Null Actor traverse (@Null Actor current, FocusDirection direction, boolean wrap);
}
