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

import com.badlogic.gdx.utils.Null;

/** Marks an {@link com.badlogic.gdx.scenes.scene2d.Actor} as capable of receiving focus from the unified
 * {@link FocusManager} navigation system. Implementations of this interface can participate in keyboard, D-pad,
 * and touch-driven focus traversal and may supply a custom {@link FocusStyle} that is drawn when the actor
 * has focus.
 * <p>
 * When an actor also implements {@link Disableable} and reports {@link Disableable#isDisabled()} {@code true},
 * the default traversal will skip it automatically.
 * @author Trae */
public interface Focusable {
	/** Returns the custom focus style applied when this actor has focus, or null to use the stage default. */
	public @Null FocusStyle getFocusStyle ();

	/** Sets the custom focus style applied when this actor has focus. May be null. */
	public void setFocusStyle (@Null FocusStyle style);
}
