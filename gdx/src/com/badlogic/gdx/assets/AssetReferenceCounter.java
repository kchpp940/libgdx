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

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.GdxRuntimeException;

class AssetReferenceCounter {
	private final AssetStorage storage;

	AssetReferenceCounter (AssetStorage storage) {
		this.storage = storage;
	}

	int getReferenceCount (String fileName) {
		Class type = storage.getAssetType(fileName);
		if (type == null) throw new GdxRuntimeException("Asset not loaded: " + fileName);
		return storage.getAssetContainer(fileName, type).refCount;
	}

	void setReferenceCount (String fileName, int refCount) {
		Class type = storage.getAssetType(fileName);
		if (type == null) throw new GdxRuntimeException("Asset not loaded: " + fileName);
		storage.getAssetContainer(fileName, type).refCount = refCount;
	}

	void incrementReferenceCount (String fileName) {
		Class type = storage.getAssetType(fileName);
		if (type != null) {
			AssetStorage.AssetContainer assetRef = storage.getAssetContainer(fileName, type);
			if (assetRef != null) {
				assetRef.refCount++;
			}
		}
	}

	boolean decrementReferenceCount (String fileName) {
		Class type = storage.getAssetType(fileName);
		if (type == null) return false;
		AssetStorage.AssetContainer assetRef = storage.getAssetContainer(fileName, type);
		if (assetRef == null) return false;
		assetRef.refCount--;
		return assetRef.refCount <= 0;
	}

	void incrementRefCountedDependencies (String parent) {
		Array<String> dependencies = storage.getDependencies(parent);
		if (dependencies == null) return;

		for (String dependency : dependencies) {
			incrementReferenceCount(dependency);
			incrementRefCountedDependencies(dependency);
		}
	}

	int getDependencyCount (Array<String> assets, String fileName) {
		int count = 0;
		for (String asset : assets) {
			Array<String> dependencies = storage.getDependencies(asset);
			if (dependencies == null) continue;
			for (String dependency : dependencies) {
				if (dependency.equals(fileName)) {
					count++;
				}
			}
		}
		return count;
	}
}
