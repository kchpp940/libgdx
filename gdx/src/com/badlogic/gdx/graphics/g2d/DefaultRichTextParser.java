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
import com.badlogic.gdx.graphics.g2d.RichTextTagHandler.IconProvider;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.Pool;

/** Default implementation of a rich text parser that supports:
 * <ul>
 * <li><b>Color tags</b>: {@code [#RRGGBBAA]}, {@code [ColorName]}, {@code []} (pop)</li>
 * <li><b>Stroke tags</b>: {@code [stroke color=#000000 width=2]}, {@code [stroke]} (remove stroke)</li>
 * <li><b>Icon tags</b>: {@code [icon=name width=16 height=16 offsetY=0]}</li>
 * <li><b>Bold/Italic</b>: {@code [b]}, {@code [/b]}, {@code [i]}, {@code [/i]}</li>
 * <li><b>Underline</b>: {@code [u]}, {@code [/u]}</li>
 * <li><b>Custom handlers</b>: Register via {@link #registerHandler(String, RichTextTagHandler)}</li>
 * </ul>
 * <p>
 * Usage:
 * <pre>
 * DefaultRichTextParser parser = new DefaultRichTextParser();
 * parser.setIconProvider(iconProvider);
 * parser.registerHandler("custom", customHandler);
 * 
 * Array<RichTextSegment> segments = parser.parse(text, baseColor);
 * for (RichTextSegment segment : segments) {
 *     // Draw each segment with its style
 * }
 * </pre>
 * @author libGDX extended rich text system */
public class DefaultRichTextParser {

	protected ObjectMap<String, RichTextTagHandler> handlers = new ObjectMap<String, RichTextTagHandler>();
	protected IconProvider iconProvider;
	protected final Array<RichTextStyle> styleStack = new Array<RichTextStyle>();
	protected final Pool<RichTextTag> tagPool = new Pool<RichTextTag>() {
		protected RichTextTag newObject () {
			return new RichTextTag();
		}
	};

	public DefaultRichTextParser () {
		registerDefaultHandlers();
	}

	protected void registerDefaultHandlers () {
		registerHandler("stroke", new RichTextTagHandler() {
			public void openTag (RichTextTag tag, RichTextStyle style, Object context) {
				String colorParam = tag.getParam("color");
				String widthParam = tag.getParam("width");
				if (colorParam == null && widthParam == null) {
					style.strokeColor = null;
					style.strokeWidth = 0;
					return;
				}
				if (colorParam != null) {
					Color color = parseColor(colorParam);
					if (color != null) {
						if (style.strokeColor == null) style.strokeColor = new Color();
						style.strokeColor.set(color);
					}
				}
				if (widthParam != null) {
					style.strokeWidth = tag.getFloatParam("width", 2f);
				}
			}

			public void closeTag (RichTextTag tag, RichTextStyle style, Object context) {
				style.strokeColor = null;
				style.strokeWidth = 0;
			}
		});

		registerHandler("b", new RichTextTagHandler() {
			public void openTag (RichTextTag tag, RichTextStyle style, Object context) {
				style.bold = true;
			}

			public void closeTag (RichTextTag tag, RichTextStyle style, Object context) {
				style.bold = false;
			}
		});

		registerHandler("i", new RichTextTagHandler() {
			public void openTag (RichTextTag tag, RichTextStyle style, Object context) {
				style.italic = true;
			}

			public void closeTag (RichTextTag tag, RichTextStyle style, Object context) {
				style.italic = false;
			}
		});

		registerHandler("u", new RichTextTagHandler() {
			public void openTag (RichTextTag tag, RichTextStyle style, Object context) {
				style.underlined = true;
			}

			public void closeTag (RichTextTag tag, RichTextStyle style, Object context) {
				style.underlined = false;
			}
		});

		registerHandler("icon", new RichTextTagHandler() {
			public void openTag (RichTextTag tag, RichTextStyle style, Object context) {
				String iconName = tag.getParam("name");
				if (iconName == null) iconName = tag.getParam("icon");
				if (iconName == null || iconProvider == null) return;

				TextureRegion icon = iconProvider.getIcon(iconName);
				if (icon == null) return;

				style.icon = icon;
				style.iconWidth = tag.getFloatParam("width", iconProvider.getDefaultIconWidth());
				style.iconHeight = tag.getFloatParam("height", iconProvider.getDefaultIconHeight());
				style.iconOffsetY = tag.getFloatParam("offsetY", 0);
			}

			public void closeTag (RichTextTag tag, RichTextStyle style, Object context) {
				style.icon = null;
				style.iconWidth = 0;
				style.iconHeight = 0;
				style.iconOffsetY = 0;
			}
		});
	}

	public void registerHandler (String tagName, RichTextTagHandler handler) {
		handlers.put(tagName, handler);
	}

	public void unregisterHandler (String tagName) {
		handlers.remove(tagName);
	}

	public void setIconProvider (IconProvider provider) {
		this.iconProvider = provider;
	}

	public IconProvider getIconProvider () {
		return iconProvider;
	}

	/** Parses rich text into segments with styles.
	 * @param text The text to parse
	 * @param baseColor The base color for text
	 * @return Array of segments, each with text and style */
	public Array<RichTextSegment> parse (CharSequence text, Color baseColor) {
		Array<RichTextSegment> segments = new Array<RichTextSegment>();
		styleStack.clear();
		RichTextStyle currentStyle = new RichTextStyle(baseColor != null ? new Color(baseColor) : new Color(Color.WHITE));

		int textStart = 0;
		int i = 0;
		int len = text.length();

		while (i < len) {
			char ch = text.charAt(i);

			if (ch == '[') {
				if (textStart < i) {
					segments.add(new RichTextSegment(text.subSequence(textStart, i).toString(), currentStyle.clone()));
				}

				RichTextTag tag = parseTag(text, i, len);
				if (tag != null) {
					i = tag.end + 1;
					textStart = i;

					if (tag.isCloseTag()) {
						if (styleStack.size > 0) {
							currentStyle = styleStack.pop();
						}
						RichTextTagHandler handler = handlers.get(tag.name);
						if (handler != null) {
							handler.closeTag(tag, currentStyle, iconProvider);
						}
					} else {
						styleStack.add(currentStyle.clone());

						if (isColorTag(tag)) {
							handleColorTag(tag, currentStyle);
						} else {
							RichTextTagHandler handler = handlers.get(tag.name);
							if (handler != null) {
								handler.openTag(tag, currentStyle, iconProvider);
							}
						}
					}
					tagPool.free(tag);
				} else {
					i++;
				}
			} else {
				i++;
			}
		}

		if (textStart < len) {
			segments.add(new RichTextSegment(text.subSequence(textStart, len).toString(), currentStyle));
		}

		return segments;
	}

	protected RichTextTag parseTag (CharSequence text, int start, int end) {
		if (start >= end || text.charAt(start) != '[') return null;

		int tagStart = start + 1;
		int closeBracket = -1;
		boolean isClose = false;

		if (tagStart < end && text.charAt(tagStart) == '/') {
			isClose = true;
			tagStart++;
		}

		for (int i = tagStart; i < end; i++) {
			if (text.charAt(i) == ']') {
				closeBracket = i;
				break;
			}
		}

		if (closeBracket == -1) return null;

		if (tagStart == closeBracket) {
			RichTextTag tag = tagPool.obtain();
			tag.name = "";
			tag.type = RichTextTag.TAG_CLOSE;
			tag.start = start;
			tag.end = closeBracket;
			return tag;
		}

		String tagContent = text.subSequence(tagStart, closeBracket).toString();
		String tagName;
		ObjectMap<String, String> params = new ObjectMap<String, String>();

		int spaceIdx = tagContent.indexOf(' ');
		if (spaceIdx == -1) {
			tagName = tagContent;
		} else {
			tagName = tagContent.substring(0, spaceIdx);
			String paramStr = tagContent.substring(spaceIdx + 1);
			parseParams(paramStr, params);
		}

		RichTextTag tag = tagPool.obtain();
		tag.name = tagName;
		tag.type = isClose ? RichTextTag.TAG_CLOSE : RichTextTag.TAG_OPEN;
		tag.start = start;
		tag.end = closeBracket;
		tag.params = params;

		return tag;
	}

	protected void parseParams (String paramStr, ObjectMap<String, String> params) {
		String[] parts = paramStr.split(" ");
		for (String part : parts) {
			if (part.isEmpty()) continue;
			int eqIdx = part.indexOf('=');
			if (eqIdx > 0) {
				String key = part.substring(0, eqIdx);
				String value = part.substring(eqIdx + 1);
				if (value.startsWith("\"") && value.endsWith("\"") && value.length() > 1) {
					value = value.substring(1, value.length() - 1);
				}
				params.put(key, value);
			} else {
				params.put(part, "true");
			}
		}
	}

	protected boolean isColorTag (RichTextTag tag) {
		String name = tag.name;
		if (name.isEmpty()) return true;
		if (name.startsWith("#")) return true;
		if (Colors.get(name) != null) return true;
		return false;
	}

	protected void handleColorTag (RichTextTag tag, RichTextStyle style) {
		String name = tag.name;
		if (name.isEmpty()) {
			if (style.color == null) style.color = new Color();
			style.color.set(Color.WHITE);
			return;
		}

		Color color = parseColor(name);
		if (color != null) {
			if (style.color == null) style.color = new Color();
			style.color.set(color);
		}
	}

	public static Color parseColor (String colorStr) {
		if (colorStr == null || colorStr.isEmpty()) return null;

		if (colorStr.startsWith("#")) {
			return parseHexColor(colorStr.substring(1));
		}

		Color namedColor = Colors.get(colorStr);
		if (namedColor != null) return namedColor;

		return parseHexColor(colorStr);
	}

	protected static Color parseHexColor (String hex) {
		if (hex == null || hex.isEmpty()) return null;

		try {
			if (hex.length() == 6) {
				int r = Integer.parseInt(hex.substring(0, 2), 16);
				int g = Integer.parseInt(hex.substring(2, 4), 16);
				int b = Integer.parseInt(hex.substring(4, 6), 16);
				return new Color(r / 255f, g / 255f, b / 255f, 1f);
			} else if (hex.length() == 8) {
				int r = Integer.parseInt(hex.substring(0, 2), 16);
				int g = Integer.parseInt(hex.substring(2, 4), 16);
				int b = Integer.parseInt(hex.substring(4, 6), 16);
				int a = Integer.parseInt(hex.substring(6, 8), 16);
				return new Color(r / 255f, g / 255f, b / 255f, a / 255f);
			}
		} catch (NumberFormatException e) {
			return null;
		}
		return null;
	}

	/** Represents a segment of text with its associated style. */
	public static class RichTextSegment {
		public String text;
		public RichTextStyle style;

		public RichTextSegment (String text, RichTextStyle style) {
			this.text = text;
			this.style = style;
		}

		public String toString () {
			return "Segment{text='" + text + "', style=" + style + "}";
		}
	}
}