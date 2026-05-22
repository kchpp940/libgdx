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
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Entry;

class AssetStorage {
	final ObjectMap<Class, ObjectMap<String, AssetContainer>> assets = new ObjectMap();
	final ObjectMap<String, Class> assetTypes = new ObjectMap();
	final ObjectMap<String, Array<String>> assetDependencies = new ObjectMap();

	<T> void addAsset (String fileName, Class<T> type, T asset) {
		assetTypes.put(fileName, type);

		ObjectMap<String, AssetContainer> typeToAssets = assets.get(type);
		if (typeToAssets == null) {
			typeToAssets = new ObjectMap<String, AssetContainer>();
			assets.put(type, typeToAssets);
		}
		AssetContainer assetRef = new AssetContainer();
		assetRef.object = asset;
		typeToAssets.put(fileName, assetRef);
	}

	<T> T getAsset (String fileName, Class<T> type) {
		ObjectMap<String, AssetContainer> assetsByType = assets.get(type);
		if (assetsByType != null) {
			AssetContainer assetContainer = assetsByType.get(fileName);
			if (assetContainer != null) return (T)assetContainer.object;
		}
		return null;
	}

	<T> T getAsset (String fileName) {
		Class<T> type = assetTypes.get(fileName);
		if (type != null) {
			return getAsset(fileName, type);
		}
		return null;
	}

	Class getAssetType (String fileName) {
		return assetTypes.get(fileName);
	}

	boolean isAssetLoaded (String fileName) {
		if (fileName == null) return false;
		return assetTypes.containsKey(fileName);
	}

	boolean isAssetLoaded (String fileName, Class type) {
		ObjectMap<String, AssetContainer> assetsByType = assets.get(type);
		if (assetsByType == null) return false;
		return assetsByType.get(fileName) != null;
	}

	<T> Array<T> getAllAssets (Class<T> type, Array<T> out) {
		ObjectMap<String, AssetContainer> assetsByType = assets.get(type);
		if (assetsByType != null) {
			for (AssetContainer assetRef : assetsByType.values())
				out.add((T)assetRef.object);
		}
		return out;
	}

	<T> boolean containsAsset (T asset) {
		ObjectMap<String, AssetContainer> assetsByType = assets.get(asset.getClass());
		if (assetsByType == null) return false;
		for (AssetContainer assetRef : assetsByType.values())
			if (assetRef.object == asset || asset.equals(assetRef.object)) return true;
		return false;
	}

	<T> String getAssetFileName (T asset) {
		for (Class assetType : assets.keys()) {
			ObjectMap<String, AssetContainer> assetsByType = assets.get(assetType);
			for (Entry<String, AssetContainer> entry : assetsByType) {
				Object object = entry.value.object;
				if (object == asset || asset.equals(object)) return entry.key;
			}
		}
		return null;
	}

	AssetContainer getAssetContainer (String fileName, Class type) {
		ObjectMap<String, AssetContainer> assetsByType = assets.get(type);
		if (assetsByType == null) return null;
		return assetsByType.get(fileName);
	}

	AssetContainer getAssetContainer (String fileName) {
		Class type = assetTypes.get(fileName);
		if (type == null) return null;
		return getAssetContainer(fileName, type);
	}

	void removeAsset (String fileName, Class type) {
		assetTypes.remove(fileName);
		ObjectMap<String, AssetContainer> assetsByType = assets.get(type);
		if (assetsByType != null) {
			assetsByType.remove(fileName);
		}
	}

	Array<String> getDependencies (String fileName) {
		return assetDependencies.get(fileName);
	}

	void addDependency (String parentAssetFilename, String dependencyFileName) {
		Array<String> dependencies = assetDependencies.get(parentAssetFilename);
		if (dependencies == null) {
			dependencies = new Array();
			assetDependencies.put(parentAssetFilename, dependencies);
		}
		dependencies.add(dependencyFileName);
	}

	void removeDependencies (String fileName) {
		assetDependencies.remove(fileName);
	}

	int getLoadedAssetCount () {
		return assetTypes.size;
	}

	Array<String> getAssetNames () {
		return assetTypes.keys().toArray();
	}

	void clear (int initialCapacity) {
		assets.clear(initialCapacity);
		assetTypes.clear(initialCapacity);
		assetDependencies.clear(initialCapacity);
	}

	static class AssetContainer {
		Object object;
		int refCount = 1;
	}
}
