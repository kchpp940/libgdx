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

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.assets.loaders.AssetLoader;
import com.badlogic.gdx.assets.loaders.AsynchronousAssetLoader;
import com.badlogic.gdx.assets.loaders.BitmapFontLoader;
import com.badlogic.gdx.assets.loaders.CubemapLoader;
import com.badlogic.gdx.assets.loaders.FileHandleResolver;
import com.badlogic.gdx.assets.loaders.I18NBundleLoader;
import com.badlogic.gdx.assets.loaders.MusicLoader;
import com.badlogic.gdx.assets.loaders.ParticleEffectLoader;
import com.badlogic.gdx.assets.loaders.PixmapLoader;
import com.badlogic.gdx.assets.loaders.ShaderProgramLoader;
import com.badlogic.gdx.assets.loaders.SkinLoader;
import com.badlogic.gdx.assets.loaders.SoundLoader;
import com.badlogic.gdx.assets.loaders.SynchronousAssetLoader;
import com.badlogic.gdx.assets.loaders.TextureAtlasLoader;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.assets.loaders.resolvers.InternalFileHandleResolver;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.graphics.Cubemap;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.ParticleEffect;
import com.badlogic.gdx.graphics.g2d.PolygonRegion;
import com.badlogic.gdx.graphics.g2d.PolygonRegionLoader;
import com.badlogic.gdx.graphics.g2d.TextureAtlas;
import com.badlogic.gdx.graphics.g3d.Model;
import com.badlogic.gdx.graphics.g3d.loader.G3dModelLoader;
import com.badlogic.gdx.graphics.g3d.loader.ObjLoader;
import com.badlogic.gdx.graphics.glutils.ShaderProgram;
import com.badlogic.gdx.scenes.scene2d.ui.Skin;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.I18NBundle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.Logger;
import com.badlogic.gdx.utils.Null;
import com.badlogic.gdx.utils.ObjectIntMap;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.TimeUtils;
import com.badlogic.gdx.utils.UBJsonReader;
import com.badlogic.gdx.utils.async.AsyncExecutor;
import com.badlogic.gdx.utils.async.ThreadUtils;
import com.badlogic.gdx.utils.reflect.ClassReflection;

/** Loads and stores assets like textures, bitmapfonts, tile maps, sounds, music and so on.
 * @author mzechner */
public class AssetManager implements Disposable, TaskCompletionListener, DependencyInjectionListener, UnloadCallback,
	AssetLoaderInvoker, AssetTaskFactory, AssetCallbackInvoker {
	private final AssetStorage storage;
	private final AssetReferenceCounter referenceCounter;
	private final AssetDependencyResolver dependencyResolver;
	private final AssetTaskScheduler taskScheduler;
	private final AssetRollbackManager rollbackManager;

	final FileHandleResolver resolver;
	final AsyncExecutor executor;

	Logger log = new Logger("AssetManager", Application.LOG_NONE);

	public AssetManager () {
		this(new InternalFileHandleResolver());
	}

	public AssetManager (FileHandleResolver resolver) {
		this(resolver, true);
	}

	public AssetManager (FileHandleResolver resolver, boolean defaultLoaders) {
		this.resolver = resolver;

		this.storage = new AssetStorage();
		this.referenceCounter = new AssetReferenceCounter(storage);
		this.dependencyResolver = new AssetDependencyResolver(storage, referenceCounter, this, log);
		this.executor = new AsyncExecutor(1, "AssetManager");
		this.taskScheduler = new AssetTaskScheduler(this, this, executor, storage, referenceCounter, dependencyResolver, this,
			log);
		this.rollbackManager = new AssetRollbackManager(storage, taskScheduler, this, log);

		if (defaultLoaders) {
			setLoader(BitmapFont.class, new BitmapFontLoader(resolver));
			setLoader(Music.class, new MusicLoader(resolver));
			setLoader(Pixmap.class, new PixmapLoader(resolver));
			setLoader(Sound.class, new SoundLoader(resolver));
			setLoader(TextureAtlas.class, new TextureAtlasLoader(resolver));
			setLoader(Texture.class, new TextureLoader(resolver));
			setLoader(Skin.class, new SkinLoader(resolver));
			setLoader(ParticleEffect.class, new ParticleEffectLoader(resolver));
			setLoader(com.badlogic.gdx.graphics.g3d.particles.ParticleEffect.class,
				new com.badlogic.gdx.graphics.g3d.particles.ParticleEffectLoader(resolver));
			setLoader(PolygonRegion.class, new PolygonRegionLoader(resolver));
			setLoader(I18NBundle.class, new I18NBundleLoader(resolver));
			setLoader(Model.class, ".g3dj", new G3dModelLoader(new JsonReader(), resolver));
			setLoader(Model.class, ".g3db", new G3dModelLoader(new UBJsonReader(), resolver));
			setLoader(Model.class, ".obj", new ObjLoader(resolver));
			setLoader(ShaderProgram.class, new ShaderProgramLoader(resolver));
			setLoader(Cubemap.class, new CubemapLoader(resolver));
		}
	}

	public FileHandleResolver getFileHandleResolver () {
		return resolver;
	}

	public synchronized <T> T get (String fileName) {
		return get(fileName, true);
	}

	public synchronized <T> T get (String fileName, Class<T> type) {
		return get(fileName, type, true);
	}

	public synchronized @Null <T> T get (String fileName, boolean required) {
		T asset = storage.getAsset(fileName);
		if (asset != null) return asset;
		if (required) throw new GdxRuntimeException("Asset not loaded: " + fileName);
		return null;
	}

	public synchronized @Null <T> T get (String fileName, Class<T> type, boolean required) {
		T asset = storage.getAsset(fileName, type);
		if (asset != null) return asset;
		if (required) throw new GdxRuntimeException("Asset not loaded: " + fileName);
		return null;
	}

	public synchronized <T> T get (AssetDescriptor<T> assetDescriptor) {
		return get(assetDescriptor.fileName, assetDescriptor.type, true);
	}

	public synchronized <T> Array<T> getAll (Class<T> type, Array<T> out) {
		return storage.getAllAssets(type, out);
	}

	public synchronized boolean contains (String fileName) {
		if (taskScheduler.isCurrentTask(fileName)) return true;
		if (taskScheduler.isInQueue(fileName)) return true;
		return isLoaded(fileName);
	}

	public synchronized boolean contains (String fileName, Class type) {
		AssetLoadingTask currentTask = taskScheduler.getCurrentTask();
		if (currentTask != null) {
			AssetDescriptor assetDesc = currentTask.assetDesc;
			if (assetDesc.type == type && assetDesc.fileName.equals(fileName)) return true;
		}
		if (taskScheduler.isInQueue(fileName, type)) return true;
		return isLoaded(fileName, type);
	}

	public synchronized void unload (String fileName) {
		AssetLoadingTask currentTask = taskScheduler.getCurrentTask();
		if (currentTask != null && currentTask.assetDesc.fileName.equals(fileName)) {
			log.info("Unload (from tasks): " + fileName);
			currentTask.cancel = true;
			currentTask.unload();
			return;
		}

		Class type = storage.getAssetType(fileName);

		int foundIndex = taskScheduler.removeFromQueue(fileName);
		if (foundIndex != -1) {
			log.info("Unload (from queue): " + fileName);
			return;
		}

		if (type == null) throw new GdxRuntimeException("Asset not loaded: " + fileName);

		AssetStorage.AssetContainer assetRef = storage.getAssetContainer(fileName, type);

		boolean shouldDispose = referenceCounter.decrementReferenceCount(fileName);
		if (shouldDispose) {
			log.info("Unload (dispose): " + fileName);
			rollbackManager.disposeAsset(assetRef.object);
			storage.removeAsset(fileName, type);
		} else {
			log.info("Unload (decrement): " + fileName);
		}

		Array<String> dependencies = storage.getDependencies(fileName);
		if (dependencies != null) {
			for (String dependency : dependencies)
				if (isLoaded(dependency)) unload(dependency);
		}
		if (shouldDispose) storage.removeDependencies(fileName);
	}

	public synchronized <T> boolean containsAsset (T asset) {
		return storage.containsAsset(asset);
	}

	public synchronized <T> String getAssetFileName (T asset) {
		return storage.getAssetFileName(asset);
	}

	public synchronized boolean isLoaded (AssetDescriptor assetDesc) {
		return isLoaded(assetDesc.fileName);
	}

	public synchronized boolean isLoaded (String fileName) {
		return storage.isAssetLoaded(fileName);
	}

	public synchronized boolean isLoaded (String fileName, Class type) {
		return storage.isAssetLoaded(fileName, type);
	}

	public <T> AssetLoader getLoader (final Class<T> type) {
		return dependencyResolver.getLoader(type);
	}

	public <T> AssetLoader getLoader (final Class<T> type, final String fileName) {
		return dependencyResolver.getLoader(type, fileName);
	}

	public synchronized <T> void load (String fileName, Class<T> type) {
		load(fileName, type, null);
	}

	public synchronized <T> void load (String fileName, Class<T> type, AssetLoaderParameters<T> parameter) {
		AssetLoader loader = getLoader(type, fileName);
		if (loader == null) throw new GdxRuntimeException("No loader for type: " + ClassReflection.getSimpleName(type));

		taskScheduler.resetStats();

		for (int i = 0; i < taskScheduler.loadQueue.size; i++) {
			AssetDescriptor desc = taskScheduler.loadQueue.get(i);
			if (desc.fileName.equals(fileName) && !desc.type.equals(type)) throw new GdxRuntimeException(
				"Asset with name '" + fileName + "' already in preload queue, but has different type (expected: "
					+ ClassReflection.getSimpleName(type) + ", found: " + ClassReflection.getSimpleName(desc.type) + ")");
		}

		Class taskType = taskScheduler.getTaskType(fileName);
		if (taskType != null && !taskType.equals(type)) throw new GdxRuntimeException(
			"Asset with name '" + fileName + "' already in task list, but has different type (expected: "
				+ ClassReflection.getSimpleName(type) + ", found: " + ClassReflection.getSimpleName(taskType) + ")");

		Class otherType = storage.getAssetType(fileName);
		if (otherType != null && !otherType.equals(type))
			throw new GdxRuntimeException("Asset with name '" + fileName + "' already loaded, but has different type (expected: "
				+ ClassReflection.getSimpleName(type) + ", found: " + ClassReflection.getSimpleName(otherType) + ")");

		AssetDescriptor assetDesc = new AssetDescriptor(fileName, type, parameter);
		taskScheduler.addToQueue(assetDesc);
	}

	public synchronized void load (AssetDescriptor desc) {
		load(desc.fileName, desc.type, desc.params);
	}

	public synchronized boolean update () {
		try {
			if (!taskScheduler.hasTasks()) {
				while (taskScheduler.hasQueuedItems() && !taskScheduler.hasTasks())
					taskScheduler.nextTask();
				if (!taskScheduler.hasTasks()) return true;
			}
			return taskScheduler.updateTask() && !taskScheduler.hasQueuedItems() && !taskScheduler.hasTasks();
		} catch (Throwable t) {
			rollbackManager.handleTaskError(t);
			return !taskScheduler.hasQueuedItems();
		}
	}

	public boolean update (int millis) {
		if (Gdx.app.getType() == Application.ApplicationType.WebGL) return update();
		long endTime = TimeUtils.millis() + millis;
		while (true) {
			boolean done = update();
			if (done || TimeUtils.millis() > endTime) return done;
			ThreadUtils.yield();
		}
	}

	public synchronized boolean isFinished () {
		return taskScheduler.isFinished();
	}

	public void finishLoading () {
		log.debug("Waiting for loading to complete...");
		while (!update())
			ThreadUtils.yield();
		log.debug("Loading complete.");
	}

	public <T> T finishLoadingAsset (AssetDescriptor assetDesc) {
		return finishLoadingAsset(assetDesc.fileName);
	}

	public <T> T finishLoadingAsset (String fileName) {
		log.debug("Waiting for asset to be loaded: " + fileName);
		while (true) {
			synchronized (this) {
				T asset = storage.getAsset(fileName);
				if (asset != null) {
					log.debug("Asset loaded: " + fileName);
					return asset;
				}
				update();
			}
			ThreadUtils.yield();
		}
	}

	@Override
	public void onTaskCompleted (AssetLoadingTask task) {
	}

	@Override
	public void onTaskFailed (AssetDescriptor assetDesc, RuntimeException ex) {
		throw ex;
	}

	@Override
	public void onDependencyAlreadyLoaded (AssetDescriptor dependendAssetDesc) {
	}

	@Override
	public void onDependencyNeedsLoading (String parentAssetFilename, AssetDescriptor dependendAssetDesc) {
		taskScheduler.injectTask(dependendAssetDesc);
	}

	@Override
	public <T, P extends AssetLoaderParameters<T>> void invokeLoadAsync (AsynchronousAssetLoader<T, P> loader, String fileName,
		FileHandle file, P parameter) {
		loader.loadAsync(this, fileName, file, parameter);
	}

	@Override
	public <T, P extends AssetLoaderParameters<T>> T invokeLoadSync (AsynchronousAssetLoader<T, P> loader, String fileName,
		FileHandle file, P parameter) {
		return loader.loadSync(this, fileName, file, parameter);
	}

	@Override
	public <T, P extends AssetLoaderParameters<T>> void invokeUnloadAsync (AsynchronousAssetLoader<T, P> loader, String fileName,
		FileHandle file, P parameter) {
		loader.unloadAsync(this, fileName, file, parameter);
	}

	@Override
	public <T, P extends AssetLoaderParameters<T>> T invokeSyncLoad (SynchronousAssetLoader<T, P> loader, String fileName,
		FileHandle file, P parameter) {
		return loader.load(this, fileName, file, parameter);
	}

	@Override
	public <T> void invokeLoadedCallback (AssetLoaderParameters.LoadedCallback callback, String fileName, Class<T> type) {
		callback.finishedLoading(this, fileName, type);
	}

	@Override
	public AssetLoadingTask createTask (AssetDescriptor assetDesc, AssetLoader loader) {
		return new AssetLoadingTask(this, dependencyResolver, assetDesc, loader, executor);
	}

	protected void taskFailed (AssetDescriptor assetDesc, RuntimeException ex) {
		throw ex;
	}

	protected <T> void addAsset (final String fileName, Class<T> type, T asset) {
		storage.addAsset(fileName, type, asset);
	}

	private void handleTaskError (Throwable t) {
		rollbackManager.handleTaskError(t);
	}

	public synchronized <T, P extends AssetLoaderParameters<T>> void setLoader (Class<T> type, AssetLoader<T, P> loader) {
		setLoader(type, null, loader);
	}

	public synchronized <T, P extends AssetLoaderParameters<T>> void setLoader (Class<T> type, String suffix,
		AssetLoader<T, P> loader) {
		if (type == null) throw new IllegalArgumentException("type cannot be null.");
		if (loader == null) throw new IllegalArgumentException("loader cannot be null.");
		log.debug("Loader set: " + ClassReflection.getSimpleName(type) + " -> " + ClassReflection.getSimpleName(loader.getClass()));
		dependencyResolver.setLoader(type, suffix, loader);
	}

	public synchronized int getLoadedAssets () {
		return storage.getLoadedAssetCount();
	}

	public synchronized int getQueuedAssets () {
		return taskScheduler.getQueuedAssetCount();
	}

	public synchronized float getProgress () {
		return taskScheduler.getProgress();
	}

	public synchronized void setErrorListener (AssetErrorListener listener) {
		rollbackManager.setErrorListener(listener);
	}

	@Override
	public void dispose () {
		log.debug("Disposing.");
		clear();
		executor.dispose();
	}

	public void clear () {
		synchronized (this) {
			taskScheduler.clearQueue();
		}

		finishLoading();

		synchronized (this) {
			ObjectIntMap<String> dependencyCount = new ObjectIntMap<String>();
			while (storage.getLoadedAssetCount() > 0) {
				dependencyCount.clear(51);
				Array<String> assets = storage.getAssetNames();
				for (String asset : assets) {
					Array<String> dependencies = storage.getDependencies(asset);
					if (dependencies == null) continue;
					for (String dependency : dependencies)
						dependencyCount.getAndIncrement(dependency, 0, 1);
				}

				for (String asset : assets)
					if (dependencyCount.get(asset, 0) == 0) unload(asset);
			}

			storage.clear(51);
			taskScheduler.resetCounters();
			taskScheduler.clearQueue();
			taskScheduler.clearTasks();
		}
	}

	public Logger getLogger () {
		return log;
	}

	public void setLogger (Logger logger) {
		log = logger;
	}

	public synchronized int getReferenceCount (String fileName) {
		return referenceCounter.getReferenceCount(fileName);
	}

	public synchronized void setReferenceCount (String fileName, int refCount) {
		referenceCounter.setReferenceCount(fileName, refCount);
	}

	public synchronized String getDiagnostics () {
		StringBuilder buffer = new StringBuilder(256);
		for (Entry<String, Class> entry : storage.assetTypes) {
			String fileName = entry.key;
			Class type = entry.value;

			if (buffer.length() > 0) buffer.append('\n');
			buffer.append(fileName);
			buffer.append(", ");
			buffer.append(ClassReflection.getSimpleName(type));
			buffer.append(", refs: ");
			buffer.append(storage.getAssetContainer(fileName, type).refCount);

			Array<String> dependencies = storage.getDependencies(fileName);
			if (dependencies != null) {
				buffer.append(", deps: [");
				for (String dep : dependencies) {
					buffer.append(dep);
					buffer.append(',');
				}
				buffer.append(']');
			}
		}
		return buffer.toString();
	}

	public synchronized Array<String> getAssetNames () {
		return storage.getAssetNames();
	}

	public synchronized Array<String> getDependencies (String fileName) {
		return storage.getDependencies(fileName);
	}

	public synchronized Class getAssetType (String fileName) {
		return storage.getAssetType(fileName);
	}
}
