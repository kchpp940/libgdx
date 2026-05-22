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

import com.badlogic.gdx.assets.loaders.AssetLoader;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Logger;
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import com.badlogic.gdx.utils.ObjectSet;

interface DependencyInjectionListener {
	void onDependencyAlreadyLoaded (AssetDescriptor dependendAssetDesc);

	void onDependencyNeedsLoading (String parentAssetFilename, AssetDescriptor dependendAssetDesc);
}

class AssetDependencyResolver {
	private final ObjectMap<Class, ObjectMap<String, AssetLoader>> loaders = new ObjectMap();
	private final ObjectSet<String> injected = new ObjectSet();

	private final AssetStorage storage;
	private final AssetReferenceCounter referenceCounter;
	private final DependencyInjectionListener injectionListener;
	private final Logger log;

	AssetDependencyResolver (AssetStorage storage, AssetReferenceCounter referenceCounter,
		DependencyInjectionListener injectionListener, Logger log) {
		this.storage = storage;
		this.referenceCounter = referenceCounter;
		this.injectionListener = injectionListener;
		this.log = log;
	}

	<T> AssetLoader getLoader (final Class<T> type) {
		return getLoader(type, null);
	}

	<T> AssetLoader getLoader (final Class<T> type, final String fileName) {
		ObjectMap<String, AssetLoader> loaders = this.loaders.get(type);
		if (loaders == null || loaders.size < 1) return null;
		if (fileName == null) return loaders.get("");
		AssetLoader result = null;
		int length = -1;
		for (Entry<String, AssetLoader> entry : loaders.entries()) {
			if (entry.key.length() > length && fileName.endsWith(entry.key)) {
				result = entry.value;
				length = entry.key.length();
			}
		}
		return result;
	}

	<T, P extends AssetLoaderParameters<T>> void setLoader (Class<T> type, String suffix, AssetLoader<T, P> loader) {
		ObjectMap<String, AssetLoader> loaders = this.loaders.get(type);
		if (loaders == null) this.loaders.put(type, loaders = new ObjectMap<String, AssetLoader>());
		loaders.put(suffix == null ? "" : suffix, loader);
	}

	void injectDependencies (String parentAssetFilename, Array<AssetDescriptor> dependendAssetDescs) {
		ObjectSet<String> injected = this.injected;
		for (AssetDescriptor desc : dependendAssetDescs) {
			if (injected.contains(desc.fileName)) continue;
			injected.add(desc.fileName);
			injectDependency(parentAssetFilename, desc);
		}
		injected.clear(32);
	}

	private void injectDependency (String parentAssetFilename, AssetDescriptor dependendAssetDesc) {
		storage.addDependency(parentAssetFilename, dependendAssetDesc.fileName);

		if (storage.isAssetLoaded(dependendAssetDesc.fileName)) {
			log.debug("Dependency already loaded: " + dependendAssetDesc);
			referenceCounter.incrementReferenceCount(dependendAssetDesc.fileName);
			referenceCounter.incrementRefCountedDependencies(dependendAssetDesc.fileName);
			injectionListener.onDependencyAlreadyLoaded(dependendAssetDesc);
		} else {
			log.info("Loading dependency: " + dependendAssetDesc);
			injectionListener.onDependencyNeedsLoading(parentAssetFilename, dependendAssetDesc);
		}
	}
}
