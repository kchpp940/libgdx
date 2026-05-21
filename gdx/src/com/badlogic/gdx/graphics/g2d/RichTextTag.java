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

import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.Pool.Poolable;

/** Represents a parsed rich text tag with its name, parameters, and position in the source text.
 * <p>
 * Tags in the source text have the format: {@code [tagName param1=value1 param2=value2]}
 * <p>
 * Examples:
 * <ul>
 * <li>{@code [#FF0000]} - Hex color tag</li>
 * <li>{@code [RED]} - Named color tag</li>
 * <li>{@code [stroke color=#000000 width=2]} - Stroke tag</li>
 * <li>{@code [icon=gold size=16]} - Icon tag</li>
 * <li>{@code [b]} - Bold tag</li>
 * <li>{@code []} - Pop/end tag</li>
 * </ul>
 * @author libGDX extended rich text system */
public class RichTextTag implements Poolable {

	public static final int TAG_OPEN = 0;
	public static final int TAG_CLOSE = 1;
	public static final int TAG_SELF_CLOSE = 2;

	public String name;
	public int type;
	public int start;
	public int end;
	public ObjectMap<String, String> params;

	public RichTextTag () {
		this.params = new ObjectMap<String, String>();
	}

	public RichTextTag (String name, int type, int start, int end) {
		this.name = name;
		this.type = type;
		this.start = start;
		this.end = end;
		this.params = new ObjectMap<String, String>();
	}

	public String getParam (String key) {
		return params.get(key);
	}

	public String getParam (String key, String defaultValue) {
		String value = params.get(key);
		return value != null ? value : defaultValue;
	}

	public int getIntParam (String key, int defaultValue) {
		String value = params.get(key);
		if (value == null) return defaultValue;
		try {
			return Integer.parseInt(value);
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}

	public float getFloatParam (String key, float defaultValue) {
		String value = params.get(key);
		if (value == null) return defaultValue;
		try {
			return Float.parseFloat(value);
		} catch (NumberFormatException e) {
			return defaultValue;
		}
	}

	public boolean getBoolParam (String key, boolean defaultValue) {
		String value = params.get(key);
		if (value == null) return defaultValue;
		return Boolean.parseBoolean(value);
	}

	public boolean isCloseTag () {
		return type == TAG_CLOSE;
	}

	public boolean isOpenTag () {
		return type == TAG_OPEN;
	}

	@Override
	public void reset () {
		name = null;
		type = TAG_OPEN;
		start = 0;
		end = 0;
		params.clear();
	}

	@Override
	public String toString () {
		StringBuilder sb = new StringBuilder(64);
		sb.append("RichTextTag{name='").append(name).append('\'');
		sb.append(", type=").append(type == TAG_OPEN ? "OPEN" : type == TAG_CLOSE ? "CLOSE" : "SELF_CLOSE");
		sb.append(", start=").append(start).append(", end=").append(end);
		if (params.size > 0) sb.append(", params=").append(params);
		sb.append('}');
		return sb.toString();
	}
}