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

/** Interface for handling rich text tags during parsing.
 * <p>
 * Implementations can modify the current {@link RichTextStyle} when a tag is opened or closed.
 * This allows for extensible tag systems - users can register custom handlers for new tag types.
 * <p>
 * Example custom tag handler:
 * <pre>
 * RichTextTagHandler rainbowHandler = new RichTextTagHandler() {
 *     public void openTag(RichTextTag tag, RichTextStyle style, Object context) {
 *         style.color = new Color(MathUtils.random(1f), MathUtils.random(1f), MathUtils.random(1f), 1f);
 *     }
 *     public void closeTag(RichTextTag tag, RichTextStyle style, Object context) {
 *         // Reset color on close
 *     }
 * };
 * parser.registerHandler("rainbow", rainbowHandler);
 * </pre>
 * @author libGDX extended rich text system */
public interface RichTextTagHandler {

	/** Called when an opening tag is encountered.
	 * @param tag The parsed tag with its name and parameters
	 * @param style The current style that can be modified
	 * @param context Optional context object (can be used to pass TextureProvider or other data) */
	void openTag (RichTextTag tag, RichTextStyle style, Object context);

	/** Called when a closing tag is encountered.
	 * @param tag The parsed tag with its name and parameters
	 * @param style The current style that can be modified (to restore previous state)
	 * @param context Optional context object */
	void closeTag (RichTextTag tag, RichTextStyle style, Object context);

	/** Interface for providing icons by name during rich text parsing. */
	public interface IconProvider {
		/** Returns a TextureRegion for the given icon name, or null if the icon is not found.
		 * @param iconName The name of the icon to retrieve
		 * @return The TextureRegion for the icon, or null */
		TextureRegion getIcon (String iconName);

		/** Returns the default width for icons, used when the tag does not specify a width.
		 * @return Default icon width in pixels */
		float getDefaultIconWidth ();

		/** Returns the default height for icons, used when the tag does not specify a height.
		 * @return Default icon height in pixels */
		float getDefaultIconHeight ();
	}
}