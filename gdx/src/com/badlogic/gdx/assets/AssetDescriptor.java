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

package com.badlogic.gdx.assets;

import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.ObjectSet;

/** Describes an asset to be loaded by its filename, type and {@link AssetLoaderParameters}. Instances of this are used in
 * {@link AssetLoadingTask} to load the actual asset.
 * @author mzechner */
public class AssetDescriptor<T> {
	public static final int PRIORITY_LOW = 0;
	public static final int PRIORITY_NORMAL = 1;
	public static final int PRIORITY_HIGH = 2;
	public static final int PRIORITY_CRITICAL = 3;

	public final String fileName;
	public final Class<T> type;
	public final AssetLoaderParameters params;
	/** The resolved file. May be null if the fileName has not been resolved yet. */
	public FileHandle file;

	public int priority = PRIORITY_NORMAL;

	public ObjectSet<String> tags;

	public AssetDescriptor (String fileName, Class<T> assetType) {
		this(fileName, assetType, null);
	}

	/** Creates an AssetDescriptor with an already resolved name. */
	public AssetDescriptor (FileHandle file, Class<T> assetType) {
		this(file, assetType, null);
	}

	public AssetDescriptor (String fileName, Class<T> assetType, AssetLoaderParameters<T> params) {
		this.fileName = fileName;
		this.type = assetType;
		this.params = params;
	}

	/** Creates an AssetDescriptor with an already resolved name. */
	public AssetDescriptor (FileHandle file, Class<T> assetType, AssetLoaderParameters<T> params) {
		this.fileName = file.path();
		this.file = file;
		this.type = assetType;
		this.params = params;
	}

	public AssetDescriptor<T> setPriority (int priority) {
		this.priority = priority;
		return this;
	}

	public AssetDescriptor<T> setTags (ObjectSet<String> tags) {
		this.tags = tags;
		return this;
	}

	public AssetDescriptor<T> addTag (String tag) {
		if (tags == null) tags = new ObjectSet<String>();
		tags.add(tag);
		return this;
	}

	public boolean hasTag (String tag) {
		return tags != null && tags.contains(tag);
	}

	@Override
	public String toString () {
		StringBuilder sb = new StringBuilder();
		sb.append(fileName);
		sb.append(", ");
		sb.append(type.getName());
		sb.append(", priority: ");
		sb.append(priority);
		if (tags != null && tags.size > 0) {
			sb.append(", tags: ");
			sb.append(tags);
		}
		return sb.toString();
	}
}
