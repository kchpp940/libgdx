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
import com.badlogic.gdx.assets.loaders.TextureAtlasLoader;
import com.badlogic.gdx.assets.loaders.TextureLoader;
import com.badlogic.gdx.assets.loaders.resolvers.InternalFileHandleResolver;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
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
import com.badlogic.gdx.utils.ObjectMap;
import com.badlogic.gdx.utils.ObjectMap.Entry;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.TimeUtils;
import com.badlogic.gdx.utils.UBJsonReader;
import com.badlogic.gdx.utils.async.AsyncExecutor;
import com.badlogic.gdx.utils.async.ThreadUtils;
import com.badlogic.gdx.utils.reflect.ClassReflection;

/** Loads and stores assets like textures, bitmapfonts, tile maps, sounds, music and so on.
 * @author mzechner */
public class AssetManager implements Disposable {
	final ObjectMap<Class, ObjectMap<String, RefCountedContainer>> assets = new ObjectMap();
	final ObjectMap<String, Class> assetTypes = new ObjectMap();
	final ObjectMap<String, Array<String>> assetDependencies = new ObjectMap();
	final ObjectSet<String> injected = new ObjectSet();

	final ObjectMap<Class, ObjectMap<String, AssetLoader>> loaders = new ObjectMap();
	final Array<AssetDescriptor> loadQueue = new Array();
	final ObjectMap<String, Array<AssetDescriptor>> tagToAssets = new ObjectMap();
	final AsyncExecutor executor;

	final Array<AssetLoadingTask> tasks = new Array();
	AssetErrorListener listener;
	int loaded;
	int toLoad;
	int peakTasks;

	final FileHandleResolver resolver;

	Logger log = new Logger("AssetManager", Application.LOG_NONE);

	/** Creates a new AssetManager with all default loaders. */
	public AssetManager () {
		this(new InternalFileHandleResolver());
	}

	/** Creates a new AssetManager with all default loaders. */
	public AssetManager (FileHandleResolver resolver) {
		this(resolver, true);
	}

	/** Creates a new AssetManager with optionally all default loaders. If you don't add the default loaders then you do have to
	 * manually add the loaders you need, including any loaders they might depend on.
	 * @param defaultLoaders whether to add the default loaders */
	public AssetManager (FileHandleResolver resolver, boolean defaultLoaders) {
		this.resolver = resolver;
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
		executor = new AsyncExecutor(1, "AssetManager");
	}

	/** Returns the {@link FileHandleResolver} for which this AssetManager was loaded with.
	 * @return the file handle resolver which this AssetManager uses */
	public FileHandleResolver getFileHandleResolver () {
		return resolver;
	}

	/** @param fileName the asset file name
	 * @return the asset
	 * @throws GdxRuntimeException if the asset is not loaded */
	public synchronized <T> T get (String fileName) {
		return get(fileName, true);
	}

	/** @param fileName the asset file name
	 * @param type the asset type
	 * @return the asset
	 * @throws GdxRuntimeException if the asset is not loaded */
	public synchronized <T> T get (String fileName, Class<T> type) {
		return get(fileName, type, true);
	}

	/** @param fileName the asset file name
	 * @param required true to throw GdxRuntimeException if the asset is not loaded, else null is returned
	 * @return the asset or null if it is not loaded and required is false */
	public synchronized @Null <T> T get (String fileName, boolean required) {
		Class<T> type = assetTypes.get(fileName);
		if (type != null) {
			ObjectMap<String, RefCountedContainer> assetsByType = assets.get(type);
			if (assetsByType != null) {
				RefCountedContainer assetContainer = assetsByType.get(fileName);
				if (assetContainer != null) return (T)assetContainer.object;
			}
		}
		if (required) throw new GdxRuntimeException("Asset not loaded: " + fileName);
		return null;
	}

	/** @param fileName the asset file name
	 * @param type the asset type
	 * @param required true to throw GdxRuntimeException if the asset is not loaded, else null is returned
	 * @return the asset or null if it is not loaded and required is false */
	public synchronized @Null <T> T get (String fileName, Class<T> type, boolean required) {
		ObjectMap<String, RefCountedContainer> assetsByType = assets.get(type);
		if (assetsByType != null) {
			RefCountedContainer assetContainer = assetsByType.get(fileName);
			if (assetContainer != null) return (T)assetContainer.object;
		}
		if (required) throw new GdxRuntimeException("Asset not loaded: " + fileName);
		return null;
	}

	/** @param assetDescriptor the asset descriptor
	 * @return the asset
	 * @throws GdxRuntimeException if the asset is not loaded */
	public synchronized <T> T get (AssetDescriptor<T> assetDescriptor) {
		return get(assetDescriptor.fileName, assetDescriptor.type, true);
	}

	/** @param type the asset type
	 * @return all the assets matching the specified type */
	public synchronized <T> Array<T> getAll (Class<T> type, Array<T> out) {
		ObjectMap<String, RefCountedContainer> assetsByType = assets.get(type);
		if (assetsByType != null) {
			for (RefCountedContainer assetRef : assetsByType.values())
				out.add((T)assetRef.object);
		}
		return out;
	}

	/** Returns true if an asset with the specified name is loading, queued to be loaded, or has been loaded. */
	public synchronized boolean contains (String fileName) {
		if (tasks.size > 0 && tasks.first().assetDesc.fileName.equals(fileName)) return true;

		for (int i = 0; i < loadQueue.size; i++)
			if (loadQueue.get(i).fileName.equals(fileName)) return true;

		return isLoaded(fileName);
	}

	/** Returns true if an asset with the specified name and type is loading, queued to be loaded, or has been loaded. */
	public synchronized boolean contains (String fileName, Class type) {
		if (tasks.size > 0) {
			AssetDescriptor assetDesc = tasks.first().assetDesc;
			if (assetDesc.type == type && assetDesc.fileName.equals(fileName)) return true;
		}

		for (int i = 0; i < loadQueue.size; i++) {
			AssetDescriptor assetDesc = loadQueue.get(i);
			if (assetDesc.type == type && assetDesc.fileName.equals(fileName)) return true;
		}

		return isLoaded(fileName, type);
	}

	/** Removes the asset and all its dependencies, if they are not used by other assets.
	 * @param fileName the file name */
	public synchronized void unload (String fileName) {
		// check if it's currently processed (and the first element in the stack, thus not a dependency) and cancel if necessary
		if (tasks.size > 0) {
			AssetLoadingTask currentTask = tasks.first();
			if (currentTask.assetDesc.fileName.equals(fileName)) {
				log.info("Unload (from tasks): " + fileName);
				currentTask.cancel = true;
				currentTask.unload();
				return;
			}
		}

		Class type = assetTypes.get(fileName);

		// check if it's in the queue
		int foundIndex = -1;
		for (int i = 0; i < loadQueue.size; i++) {
			if (loadQueue.get(i).fileName.equals(fileName)) {
				foundIndex = i;
				break;
			}
		}
		if (foundIndex != -1) {
			toLoad--;
			AssetDescriptor desc = loadQueue.removeIndex(foundIndex);
			log.info("Unload (from queue): " + fileName);

			// if the queued asset was already loaded, let the callback know it is available.
			if (type != null && desc.params != null && desc.params.loadedCallback != null)
				desc.params.loadedCallback.finishedLoading(this, desc.fileName, desc.type);
			return;
		}

		if (type == null) throw new GdxRuntimeException("Asset not loaded: " + fileName);

		RefCountedContainer assetRef = assets.get(type).get(fileName);

		// if it is reference counted, decrement ref count and check if we can really get rid of it.
		assetRef.refCount--;
		if (assetRef.refCount <= 0) {
			log.info("Unload (dispose): " + fileName);

			// if it is disposable dispose it
			if (assetRef.object instanceof Disposable) ((Disposable)assetRef.object).dispose();

			// remove the asset from the manager.
			assetTypes.remove(fileName);
			assets.get(type).remove(fileName);
		} else
			log.info("Unload (decrement): " + fileName);

		// remove any dependencies (or just decrement their ref count).
		Array<String> dependencies = assetDependencies.get(fileName);
		if (dependencies != null) {
			for (String dependency : dependencies)
				if (isLoaded(dependency)) unload(dependency);
		}
		// remove dependencies if ref count < 0
		if (assetRef.refCount <= 0) assetDependencies.remove(fileName);
	}

	/** @param asset the asset
	 * @return whether the asset is contained in this manager */
	public synchronized <T> boolean containsAsset (T asset) {
		ObjectMap<String, RefCountedContainer> assetsByType = assets.get(asset.getClass());
		if (assetsByType == null) return false;
		for (RefCountedContainer assetRef : assetsByType.values())
			if (assetRef.object == asset || asset.equals(assetRef.object)) return true;
		return false;
	}

	/** @param asset the asset
	 * @return the filename of the asset or null */
	public synchronized <T> String getAssetFileName (T asset) {
		for (Class assetType : assets.keys()) {
			ObjectMap<String, RefCountedContainer> assetsByType = assets.get(assetType);
			for (Entry<String, RefCountedContainer> entry : assetsByType) {
				Object object = entry.value.object;
				if (object == asset || asset.equals(object)) return entry.key;
			}
		}
		return null;
	}

	/** @param assetDesc the AssetDescriptor of the asset
	 * @return whether the asset is loaded */
	public synchronized boolean isLoaded (AssetDescriptor assetDesc) {
		return isLoaded(assetDesc.fileName);
	}

	/** @param fileName the file name of the asset
	 * @return whether the asset is loaded */
	public synchronized boolean isLoaded (String fileName) {
		if (fileName == null) return false;
		return assetTypes.containsKey(fileName);
	}

	/** @param fileName the file name of the asset
	 * @return whether the asset is loaded */
	public synchronized boolean isLoaded (String fileName, Class type) {
		ObjectMap<String, RefCountedContainer> assetsByType = assets.get(type);
		if (assetsByType == null) return false;
		return assetsByType.get(fileName) != null;
	}

	/** Returns the default loader for the given type.
	 * @param type The type of the loader to get
	 * @return The loader capable of loading the type, or null if none exists */
	public <T> AssetLoader getLoader (final Class<T> type) {
		return getLoader(type, null);
	}

	/** Returns the loader for the given type and the specified filename. If no loader exists for the specific filename, the
	 * default loader for that type is returned.
	 * @param type The type of the loader to get
	 * @param fileName The filename of the asset to get a loader for, or null to get the default loader
	 * @return The loader capable of loading the type and filename, or null if none exists */
	public <T> AssetLoader getLoader (final Class<T> type, final String fileName) {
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

	/** Adds the given asset to the loading queue of the AssetManager.
	 * @param fileName the file name (interpretation depends on {@link AssetLoader})
	 * @param type the type of the asset. */
	public synchronized <T> void load (String fileName, Class<T> type) {
		load(fileName, type, null);
	}

	/** Adds the given asset to the loading queue of the AssetManager.
	 * @param fileName the file name (interpretation depends on {@link AssetLoader})
	 * @param type the type of the asset.
	 * @param parameter parameters for the AssetLoader. */
	public synchronized <T> void load (String fileName, Class<T> type, AssetLoaderParameters<T> parameter) {
		AssetLoader loader = getLoader(type, fileName);
		if (loader == null) throw new GdxRuntimeException("No loader for type: " + ClassReflection.getSimpleName(type));

		// reset stats
		if (loadQueue.size == 0) {
			loaded = 0;
			toLoad = 0;
			peakTasks = 0;
		}

		// check if an asset with the same name but a different type has already been added.

		// check preload queue
		for (int i = 0; i < loadQueue.size; i++) {
			AssetDescriptor desc = loadQueue.get(i);
			if (desc.fileName.equals(fileName) && !desc.type.equals(type)) throw new GdxRuntimeException(
				"Asset with name '" + fileName + "' already in preload queue, but has different type (expected: "
					+ ClassReflection.getSimpleName(type) + ", found: " + ClassReflection.getSimpleName(desc.type) + ")");
		}

		// check task list
		for (int i = 0; i < tasks.size; i++) {
			AssetDescriptor desc = tasks.get(i).assetDesc;
			if (desc.fileName.equals(fileName) && !desc.type.equals(type)) throw new GdxRuntimeException(
				"Asset with name '" + fileName + "' already in task list, but has different type (expected: "
					+ ClassReflection.getSimpleName(type) + ", found: " + ClassReflection.getSimpleName(desc.type) + ")");
		}

		// check loaded assets
		Class otherType = assetTypes.get(fileName);
		if (otherType != null && !otherType.equals(type))
			throw new GdxRuntimeException("Asset with name '" + fileName + "' already loaded, but has different type (expected: "
				+ ClassReflection.getSimpleName(type) + ", found: " + ClassReflection.getSimpleName(otherType) + ")");

		toLoad++;
		AssetDescriptor assetDesc = new AssetDescriptor(fileName, type, parameter);
		loadQueue.add(assetDesc);
		log.debug("Queued: " + assetDesc);
	}

	/** Adds the given asset to the loading queue of the AssetManager with a custom load method with priority support.
	 * @param fileName the file name (interpretation depends on {@link AssetLoader})
	 * @param type the type of the asset.
	 * @param priority the load priority, higher priority loads first
	 * @param parameter parameters for the AssetLoader. */
	public synchronized <T> void load (String fileName, Class<T> type, int priority, AssetLoaderParameters<T> parameter) {
		load(fileName, type, parameter);
		AssetDescriptor desc = loadQueue.peek();
		if (desc != null && desc.fileName.equals(fileName)) {
			desc.priority = priority;
		}
	}

	/** Adds the given asset to the loading queue of the AssetManager with priority and tags support.
	 * @param fileName the file name (interpretation depends on {@link AssetLoader})
	 * @param type the type of the asset.
	 * @param priority the load priority, higher priority loads first
	 * @param tags the tags for this asset, used for group management
	 * @param parameter parameters for the AssetLoader. */
	public synchronized <T> void load (String fileName, Class<T> type, int priority, ObjectSet<String> tags, AssetLoaderParameters<T> parameter) {
		load(fileName, type, parameter);
		AssetDescriptor desc = loadQueue.peek();
		if (desc != null && desc.fileName.equals(fileName)) {
			desc.priority = priority;
			desc.tags = tags;
			registerTags(desc);
		}
	}

	/** Adds the given asset to the loading queue of the AssetManager with tags support.
	 * @param fileName the file name (interpretation depends on {@link AssetLoader})
	 * @param type the type of the asset.
	 * @param tags the tags for this asset, used for group management
	 * @param parameter parameters for the AssetLoader. */
	public synchronized <T> void load (String fileName, Class<T> type, ObjectSet<String> tags, AssetLoaderParameters<T> parameter) {
		load(fileName, type, parameter);
		AssetDescriptor desc = loadQueue.peek();
		if (desc != null && desc.fileName.equals(fileName)) {
			desc.tags = tags;
			registerTags(desc);
		}
	}

	/** Adds the given asset to the loading queue of the AssetManager.
	 * @param desc the {@link AssetDescriptor} */
	public synchronized void load (AssetDescriptor desc) {
		load(desc.fileName, desc.type, desc.params);
		if (desc.priority != AssetDescriptor.PRIORITY_NORMAL) {
			AssetDescriptor queuedDesc = loadQueue.peek();
			if (queuedDesc != null && queuedDesc.fileName.equals(desc.fileName)) {
				queuedDesc.priority = desc.priority;
			}
		}
		if (desc.tags != null && desc.tags.size > 0) {
			AssetDescriptor queuedDesc = loadQueue.peek();
			if (queuedDesc != null && queuedDesc.fileName.equals(desc.fileName)) {
				queuedDesc.tags = desc.tags;
				registerTags(queuedDesc);
			}
		}
	}

	/** Updates the AssetManager for a single task. Returns if the current task is still being processed or there are no tasks,
	 * otherwise it finishes the current task and starts the next task.
	 * @return true if all loading is finished. */
	public synchronized boolean update () {
		try {
			if (tasks.size == 0) {
				// loop until we have a new task ready to be processed
				while (loadQueue.size != 0 && tasks.size == 0)
					nextTask();
				// have we not found a task? We are done!
				if (tasks.size == 0) return true;
			}
			return updateTask() && loadQueue.size == 0 && tasks.size == 0;
		} catch (Throwable t) {
			handleTaskError(t);
			return loadQueue.size == 0;
		}
	}

	/** Updates the AssetManager continuously for the specified number of milliseconds, yielding the CPU to the loading thread
	 * between updates. This may block for less time if all loading tasks are complete. This may block for more time if the portion
	 * of a single task that happens in the GL thread takes a long time. On GWT, updates for a single task instead (see
	 * {@link #update()}).
	 * @return true if all loading is finished. */
	public boolean update (int millis) {
		if (Gdx.app.getType() == Application.ApplicationType.WebGL) return update();
		long endTime = TimeUtils.millis() + millis;
		while (true) {
			boolean done = update();
			if (done || TimeUtils.millis() > endTime) return done;
			ThreadUtils.yield();
		}
	}

	/** Returns true when all assets are loaded. Can be called from any thread but note {@link #update()} or related methods must
	 * be called to process tasks. */
	public synchronized boolean isFinished () {
		return loadQueue.size == 0 && tasks.size == 0;
	}

	/** Blocks until all assets are loaded. */
	public void finishLoading () {
		log.debug("Waiting for loading to complete...");
		while (!update())
			ThreadUtils.yield();
		log.debug("Loading complete.");
	}

	/** Blocks until the specified asset is loaded.
	 * @param assetDesc the AssetDescriptor of the asset */
	public <T> T finishLoadingAsset (AssetDescriptor assetDesc) {
		return finishLoadingAsset(assetDesc.fileName);
	}

	/** Blocks until the specified asset is loaded.
	 * @param fileName the file name (interpretation depends on {@link AssetLoader}) */
	public <T> T finishLoadingAsset (String fileName) {
		log.debug("Waiting for asset to be loaded: " + fileName);
		while (true) {
			synchronized (this) {
				Class<T> type = assetTypes.get(fileName);
				if (type != null) {
					ObjectMap<String, RefCountedContainer> assetsByType = assets.get(type);
					if (assetsByType != null) {
						RefCountedContainer assetContainer = assetsByType.get(fileName);
						if (assetContainer != null) {
							log.debug("Asset loaded: " + fileName);
							return (T)assetContainer.object;
						}
					}
				}
				update();
			}
			ThreadUtils.yield();
		}
	}

	synchronized void injectDependencies (String parentAssetFilename, Array<AssetDescriptor> dependendAssetDescs) {
		ObjectSet<String> injected = this.injected;
		for (AssetDescriptor desc : dependendAssetDescs) {
			if (injected.contains(desc.fileName)) continue; // Ignore subsequent dependencies if there are duplicates.
			injected.add(desc.fileName);
			injectDependency(parentAssetFilename, desc);
		}
		injected.clear(32);
	}

	private synchronized void injectDependency (String parentAssetFilename, AssetDescriptor dependendAssetDesc) {
		// add the asset as a dependency of the parent asset
		Array<String> dependencies = assetDependencies.get(parentAssetFilename);
		if (dependencies == null) {
			dependencies = new Array();
			assetDependencies.put(parentAssetFilename, dependencies);
		}
		dependencies.add(dependendAssetDesc.fileName);

		AssetDescriptor parentDesc = findAssetDescriptor(parentAssetFilename);
		if (parentDesc != null) {
			inheritFromParent(dependendAssetDesc, parentDesc);
		}

		// if the asset is already loaded, increase its reference count.
		if (isLoaded(dependendAssetDesc.fileName)) {
			log.debug("Dependency already loaded: " + dependendAssetDesc);
			Class type = assetTypes.get(dependendAssetDesc.fileName);
			RefCountedContainer assetRef = assets.get(type).get(dependendAssetDesc.fileName);
			assetRef.refCount++;
			incrementRefCountedDependencies(dependendAssetDesc.fileName);
		} else {
			// else add a new task for the asset.
			log.info("Loading dependency: " + dependendAssetDesc);
			addTask(dependendAssetDesc);
		}
	}

	/** Inherits tags and priority from parent to dependency.
	 * Tags are merged (union), priority is the maximum of both. */
	private void inheritFromParent (AssetDescriptor depDesc, AssetDescriptor parentDesc) {
		// Inherit priority (take the highest)
		if (parentDesc.priority > depDesc.priority) {
			depDesc.priority = parentDesc.priority;
		}

		// Merge tags (union)
		if (parentDesc.tags != null && parentDesc.tags.size > 0) {
			if (depDesc.tags == null) {
				depDesc.tags = new ObjectSet<String>();
			}
			for (Object tagObj : parentDesc.tags) {
				String tag = (String)tagObj;
				if (!depDesc.tags.contains(tag)) {
					depDesc.tags.add(tag);
				}
			}
			registerTags(depDesc);
		}

		// Update priority and tags for existing in-queue descriptors
		for (AssetDescriptor queuedDesc : loadQueue) {
			if (queuedDesc.fileName.equals(depDesc.fileName)) {
				if (parentDesc.priority > queuedDesc.priority) {
					queuedDesc.priority = parentDesc.priority;
				}
				if (parentDesc.tags != null && parentDesc.tags.size > 0) {
					if (queuedDesc.tags == null) {
						queuedDesc.tags = new ObjectSet<String>();
					}
					for (Object tagObj : parentDesc.tags) {
						String tag = (String)tagObj;
						if (!queuedDesc.tags.contains(tag)) {
							queuedDesc.tags.add(tag);
						}
					}
					registerTags(queuedDesc);
				}
				break;
			}
		}

		// Update priority and tags for existing in-flight tasks
		for (AssetLoadingTask task : tasks) {
			if (task.assetDesc.fileName.equals(depDesc.fileName)) {
				if (parentDesc.priority > task.assetDesc.priority) {
					task.assetDesc.priority = parentDesc.priority;
				}
				if (parentDesc.tags != null && parentDesc.tags.size > 0) {
					if (task.assetDesc.tags == null) {
						task.assetDesc.tags = new ObjectSet<String>();
					}
					for (Object tagObj : parentDesc.tags) {
						String tag = (String)tagObj;
						if (!task.assetDesc.tags.contains(tag)) {
							task.assetDesc.tags.add(tag);
						}
					}
					registerTags(task.assetDesc);
				}
				break;
			}
		}
	}

	/** Finds the AssetDescriptor for a given file name, checking loadQueue and tasks first,
	 * then tagToAssets as fallback. */
	private AssetDescriptor findAssetDescriptor (String fileName) {
		for (AssetDescriptor desc : loadQueue) {
			if (desc.fileName.equals(fileName)) return desc;
		}
		for (AssetLoadingTask task : tasks) {
			if (task.assetDesc.fileName.equals(fileName)) return task.assetDesc;
		}
		for (Array<AssetDescriptor> descs : tagToAssets.values()) {
			for (AssetDescriptor desc : descs) {
				if (desc.fileName.equals(fileName)) return desc;
			}
		}
		return null;
	}

	/** Removes a task from the loadQueue and adds it to the task stack. If the asset is already loaded (which can happen if it was
	 * a dependency of a previously loaded asset) its reference count will be increased.
	 * Tasks are selected by priority (highest priority first). */
	private void nextTask () {
		int highestPriorityIndex = 0;
		int highestPriority = Integer.MIN_VALUE;
		for (int i = 0; i < loadQueue.size; i++) {
			AssetDescriptor desc = loadQueue.get(i);
			if (desc.priority > highestPriority) {
				highestPriority = desc.priority;
				highestPriorityIndex = i;
			}
		}
		AssetDescriptor assetDesc = loadQueue.removeIndex(highestPriorityIndex);

		// if the asset not meant to be reloaded and is already loaded, increase its reference count
		if (isLoaded(assetDesc.fileName)) {
			log.debug("Already loaded: " + assetDesc);
			Class type = assetTypes.get(assetDesc.fileName);
			RefCountedContainer assetRef = assets.get(type).get(assetDesc.fileName);
			assetRef.refCount++;
			incrementRefCountedDependencies(assetDesc.fileName);
			if (assetDesc.params != null && assetDesc.params.loadedCallback != null)
				assetDesc.params.loadedCallback.finishedLoading(this, assetDesc.fileName, assetDesc.type);
			loaded++;
		} else {
			// else add a new task for the asset.
			log.info("Loading: " + assetDesc);
			addTask(assetDesc);
		}
	}

	/** Adds a {@link AssetLoadingTask} to the task stack for the given asset. */
	private void addTask (AssetDescriptor assetDesc) {
		AssetLoader loader = getLoader(assetDesc.type, assetDesc.fileName);
		if (loader == null) throw new GdxRuntimeException("No loader for type: " + ClassReflection.getSimpleName(assetDesc.type));
		tasks.add(new AssetLoadingTask(this, assetDesc, loader, executor));
		peakTasks++;
	}

	/** Adds an asset to this AssetManager */
	protected <T> void addAsset (final String fileName, Class<T> type, T asset) {
		// add the asset to the filename lookup
		assetTypes.put(fileName, type);

		// add the asset to the type lookup
		ObjectMap<String, RefCountedContainer> typeToAssets = assets.get(type);
		if (typeToAssets == null) {
			typeToAssets = new ObjectMap<String, RefCountedContainer>();
			assets.put(type, typeToAssets);
		}
		RefCountedContainer assetRef = new RefCountedContainer();
		assetRef.object = asset;
		typeToAssets.put(fileName, assetRef);
	}

	/** Updates the current task on the top of the task stack.
	 * Cancellation state machine:
	 * - IN_PROGRESS: cancel flag is checked only at safe boundaries (after loadAsync/loadSync returns)
	 * - COMPLETE/CANCELLED: all cleanup happens here after the task has exited its loader code
	 * @return true if the asset is loaded or the task was cancelled. */
	private boolean updateTask () {
		AssetLoadingTask task = tasks.peek();

		boolean complete = false;
		boolean taskFailed = false;
		RuntimeException failureEx = null;

		try {
			// Only call update if not already cancelled.
			// If cancelled, we wait for any in-flight async work to complete via polling.
			if (!task.cancel) {
				complete = task.update();
			} else {
				// Task was cancelled, check if async work has finished
				complete = task.isAsyncWorkComplete();
			}
		} catch (RuntimeException ex) {
			taskFailed = true;
			failureEx = ex;
			task.cancel = true;
		}

		// if the task has been cancelled or has finished loading
		if (complete || taskFailed) {
			// increase the number of loaded assets and pop the task from the stack
			if (tasks.size == 1) {
				loaded++;
				peakTasks = 0;
			}
			tasks.pop();

			if (taskFailed) {
				taskFailed(task.assetDesc, failureEx);
				return true;
			}

			if (task.cancel) {
				// Safe cleanup point: loader code has exited, no half-loaded objects
				log.info("Task cancelled, safe cleanup: " + task.assetDesc.fileName);

				// 1. Call loader's unloadAsync for async cleanup (if needed)
				task.unload();

				// 2. Rollback all dependencies - this handles ref count decrement and proper cleanup
				//    rollbackDependencyRefCount already checks for other references before unloading
				task.rollbackDependencies();

				// 3. Clean up assetDependencies entry for this asset (if not already cleaned)
				assetDependencies.remove(task.assetDesc.fileName);

				// 4. Unregister tags
				unregisterTags(task.assetDesc);

				// 5. Notify callback if present (asset not loaded)
				if (task.assetDesc.params != null && task.assetDesc.params.loadedCallback != null) {
					try {
						task.assetDesc.params.loadedCallback.finishedLoading(this, task.assetDesc.fileName, task.assetDesc.type);
					} catch (Exception e) {
						log.error("Error in loadedCallback after cancellation: " + task.assetDesc.fileName, e);
					}
				}

				return true;
			}

			addAsset(task.assetDesc.fileName, task.assetDesc.type, task.asset);

			// otherwise, if a listener was found in the parameter invoke it
			if (task.assetDesc.params != null && task.assetDesc.params.loadedCallback != null)
				task.assetDesc.params.loadedCallback.finishedLoading(this, task.assetDesc.fileName, task.assetDesc.type);

			long endTime = TimeUtils.nanoTime();
			log.debug("Loaded: " + (endTime - task.startTime) / 1000000f + "ms " + task.assetDesc);

			return true;
		}
		return false;
	}

	/** Called when a task throws an exception during loading. The default implementation rethrows the exception. A subclass may
	 * supress the default implementation when loading assets where loading failure is recoverable. */
	protected void taskFailed (AssetDescriptor assetDesc, RuntimeException ex) {
		throw ex;
	}

	private void incrementRefCountedDependencies (String parent) {
		Array<String> dependencies = assetDependencies.get(parent);
		if (dependencies == null) return;

		for (String dependency : dependencies) {
			Class type = assetTypes.get(dependency);
			RefCountedContainer assetRef = assets.get(type).get(dependency);
			assetRef.refCount++;
			incrementRefCountedDependencies(dependency);
		}
	}

	/** Handles a runtime/loading error in {@link #update()} by optionally invoking the {@link AssetErrorListener}.
	 * @param t */
	private void handleTaskError (Throwable t) {
		log.error("Error loading asset.", t);

		if (tasks.isEmpty()) throw new GdxRuntimeException(t);

		// pop the faulty task from the stack
		AssetLoadingTask task = tasks.pop();
		AssetDescriptor assetDesc = task.assetDesc;

		// remove all dependencies
		if (task.dependenciesLoaded && task.dependencies != null) {
			for (AssetDescriptor desc : task.dependencies)
				unload(desc.fileName);
		}

		// clear the rest of the stack
		tasks.clear();

		// inform the listener that something bad happened
		if (listener != null)
			listener.error(assetDesc, t);
		else
			throw new GdxRuntimeException(t);
	}

	/** Sets a new {@link AssetLoader} for the given type.
	 * @param type the type of the asset
	 * @param loader the loader */
	public synchronized <T, P extends AssetLoaderParameters<T>> void setLoader (Class<T> type, AssetLoader<T, P> loader) {
		setLoader(type, null, loader);
	}

	/** Sets a new {@link AssetLoader} for the given type.
	 * @param type the type of the asset
	 * @param suffix the suffix the filename must have for this loader to be used or null to specify the default loader.
	 * @param loader the loader */
	public synchronized <T, P extends AssetLoaderParameters<T>> void setLoader (Class<T> type, String suffix,
		AssetLoader<T, P> loader) {
		if (type == null) throw new IllegalArgumentException("type cannot be null.");
		if (loader == null) throw new IllegalArgumentException("loader cannot be null.");
		log.debug("Loader set: " + ClassReflection.getSimpleName(type) + " -> " + ClassReflection.getSimpleName(loader.getClass()));
		ObjectMap<String, AssetLoader> loaders = this.loaders.get(type);
		if (loaders == null) this.loaders.put(type, loaders = new ObjectMap<String, AssetLoader>());
		loaders.put(suffix == null ? "" : suffix, loader);
	}

	/** @return the number of loaded assets */
	public synchronized int getLoadedAssets () {
		return assetTypes.size;
	}

	/** @return the number of currently queued assets */
	public synchronized int getQueuedAssets () {
		return loadQueue.size + tasks.size;
	}

	/** @return the progress in percent of completion. */
	public synchronized float getProgress () {
		if (toLoad == 0) return 1;
		float fractionalLoaded = loaded;
		if (peakTasks > 0) {
			fractionalLoaded += ((peakTasks - tasks.size) / (float)peakTasks);
		}
		return Math.min(1, fractionalLoaded / toLoad);
	}

	/** Sets an {@link AssetErrorListener} to be invoked in case loading an asset failed.
	 * @param listener the listener or null */
	public synchronized void setErrorListener (AssetErrorListener listener) {
		this.listener = listener;
	}

	/** Rolls back the reference count of a dependency when the parent task is cancelled.
	 * Only decrements once for this specific parent. If the ref count reaches zero
	 * AND no other assets reference it, the dependency is unloaded.
	 * Transitive dependencies are also properly rolled back. */
	synchronized void rollbackDependencyRefCount (String parentFileName, String depFileName) {
		if (!isLoaded(depFileName)) return;

		Class depType = assetTypes.get(depFileName);
		if (depType == null) return;

		RefCountedContainer depRef = assets.get(depType).get(depFileName);
		if (depRef == null) return;

		// Only decrement once for this parent-child relationship
		depRef.refCount--;
		log.debug("Rollback ref count: " + depFileName + " -> " + depRef.refCount + " (parent: " + parentFileName + ")");

		// Rollback transitive dependencies (one level at a time)
		Array<String> transitiveDeps = assetDependencies.get(depFileName);
		if (transitiveDeps != null) {
			for (String transitiveDep : transitiveDeps) {
				rollbackDependencyRefCount(depFileName, transitiveDep);
			}
		}

		// Only unload if ref count is zero AND no other asset references this dependency
		if (depRef.refCount <= 0) {
			// Double-check that no other queued/in-flight/loaded asset references this
			boolean hasOtherReferences = false;

			// Check loaded assets (excluding the parent being cancelled)
			for (Entry<String, Class> entry : assetTypes.entries()) {
				String otherParent = entry.key;
				if (otherParent.equals(parentFileName) || otherParent.equals(depFileName)) continue;
				Array<String> otherDeps = assetDependencies.get(otherParent);
				if (otherDeps != null && otherDeps.contains(depFileName, true)) {
					hasOtherReferences = true;
					break;
				}
			}

			// Check queued assets
			if (!hasOtherReferences) {
				for (AssetDescriptor queuedDesc : loadQueue) {
					if (queuedDesc.fileName.equals(parentFileName) || queuedDesc.fileName.equals(depFileName)) continue;
					Array<String> queuedDeps = assetDependencies.get(queuedDesc.fileName);
					if (queuedDeps != null && queuedDeps.contains(depFileName, true)) {
						hasOtherReferences = true;
						break;
					}
				}
			}

			// Check in-flight tasks
			if (!hasOtherReferences) {
				for (AssetLoadingTask task : tasks) {
					if (task.assetDesc.fileName.equals(parentFileName) || task.assetDesc.fileName.equals(depFileName)) continue;
					Array<String> taskDeps = assetDependencies.get(task.assetDesc.fileName);
					if (taskDeps != null && taskDeps.contains(depFileName, true)) {
						hasOtherReferences = true;
						break;
					}
				}
			}

			if (!hasOtherReferences) {
				log.debug("Unloading unreferenced dependency: " + depFileName);
				forceUnload(depFileName);
			} else {
				log.debug("Keeping dependency (still referenced): " + depFileName);
				// Restore ref count since someone else still needs it
				depRef.refCount = Math.max(1, depRef.refCount);
			}
		}

		// Remove this parent->dep edge from the dependency graph
		Array<String> parentDeps = assetDependencies.get(parentFileName);
		if (parentDeps != null) {
			parentDeps.removeValue(depFileName, true);
			if (parentDeps.size == 0) {
				assetDependencies.remove(parentFileName);
			}
		}
	}

	/** Decrements ref counts for all transitive dependencies of the given asset.
	 * @deprecated Use rollbackDependencyRefCount for proper cancellation handling */
	@Deprecated
	private void decrementRefCountedDependencies (String parent) {
		Array<String> dependencies = assetDependencies.get(parent);
		if (dependencies == null) return;

		for (String dependency : dependencies) {
			if (isLoaded(dependency)) {
				Class depType = assetTypes.get(dependency);
				if (depType != null) {
					RefCountedContainer depRef = assets.get(depType).get(dependency);
					if (depRef != null) {
						depRef.refCount--;
						decrementRefCountedDependencies(dependency);
					}
				}
			}
		}
	}

	/** Unloads an asset immediately without checking reference counts (for internal cleanup only). */
	private void forceUnload (String fileName) {
		Class type = assetTypes.get(fileName);
		if (type == null) return;

		RefCountedContainer assetRef = assets.get(type).get(fileName);
		if (assetRef != null) {
			if (assetRef.object instanceof Disposable) {
				((Disposable)assetRef.object).dispose();
			}
			assets.get(type).remove(fileName);
		}
		assetTypes.remove(fileName);
		assetDependencies.remove(fileName);
	}

	/** Checks if an asset is referenced by any loaded or queued asset other than those with the specified exclude tag.
	 * @param fileName the asset to check
	 * @param excludeTag optional tag to exclude from the check (null to check all)
	 * @return true if the asset is referenced by other assets */
	public synchronized boolean isAssetReferencedByOthers (String fileName, @Null String excludeTag) {
		for (Entry<String, Class> entry : assetTypes.entries()) {
			String parentName = entry.key;
			if (parentName.equals(fileName)) continue;

			Array<String> deps = assetDependencies.get(parentName);
			if (deps != null && deps.contains(fileName, true)) {
				if (excludeTag == null || !assetHasTag(parentName, excludeTag)) {
					return true;
				}
			}
		}

		for (AssetDescriptor desc : loadQueue) {
			if (desc.fileName.equals(fileName)) continue;
			Array<String> deps = assetDependencies.get(desc.fileName);
			if (deps != null && deps.contains(fileName, true)) {
				if (excludeTag == null || !desc.hasTag(excludeTag)) {
					return true;
				}
			}
		}

		for (AssetLoadingTask task : tasks) {
			if (task.assetDesc.fileName.equals(fileName)) continue;
			Array<String> deps = assetDependencies.get(task.assetDesc.fileName);
			if (deps != null && deps.contains(fileName, true)) {
				if (excludeTag == null || !task.assetDesc.hasTag(excludeTag)) {
					return true;
				}
			}
		}

		return false;
	}

	/** Checks if a loaded asset has the specified tag. */
	private boolean assetHasTag (String fileName, String tag) {
		Array<AssetDescriptor> taggedAssets = tagToAssets.get(tag);
		if (taggedAssets == null) return false;
		for (AssetDescriptor desc : taggedAssets) {
			if (desc.fileName.equals(fileName)) return true;
		}
		return false;
	}

	/** Returns all parent assets that depend on the specified asset. */
	public synchronized Array<String> getDependentAssets (String fileName) {
		Array<String> result = new Array<String>();
		for (Entry<String, Class> entry : assetTypes.entries()) {
			String parentName = entry.key;
			Array<String> deps = assetDependencies.get(parentName);
			if (deps != null && deps.contains(fileName, true)) {
				result.add(parentName);
			}
		}
		return result;
	}

	/** Removes an asset from the load queue, handling complete dependency rollback and state consistency.
	 * Queued assets (not yet started) can be safely removed immediately.
	 * @return true if the asset was found and removed from the queue */
	private boolean removeFromLoadQueue (String fileName) {
		// First try to remove from loadQueue (pending assets not yet started)
		for (int i = 0; i < loadQueue.size; i++) {
			AssetDescriptor desc = loadQueue.get(i);
			if (desc.fileName.equals(fileName)) {
				loadQueue.removeIndex(i);
				unregisterTags(desc);
				toLoad--;

				// Rollback all dependencies that were already injected
				Array<String> deps = assetDependencies.remove(fileName);
				if (deps != null) {
					// Make a copy to avoid concurrent modification during rollback
					Array<String> depsCopy = new Array<String>(deps);
					for (String dep : depsCopy) {
						rollbackDependencyRefCount(fileName, dep);
					}
				}

				// Also cancel any tasks for this asset that might have been added to the stack
				// (edge case: asset moved from queue to stack between check and remove)
				for (int j = tasks.size - 1; j >= 0; j--) {
					AssetLoadingTask task = tasks.get(j);
					if (task.assetDesc.fileName.equals(fileName)) {
						task.cancel = true;
						log.debug("Also marked task for cancellation: " + fileName);
					}
				}

				log.info("Cancelled from queue: " + fileName);
				return true;
			}
		}
		return false;
	}

	/** Cancels a task that is currently in the task stack (in-flight).
	 * @return true if the task was found and cancelled */
	private boolean cancelTaskInStack (String fileName) {
		for (int i = 0; i < tasks.size; i++) {
			AssetLoadingTask task = tasks.get(i);
			if (task.assetDesc.fileName.equals(fileName)) {
				task.cancel = true;
				log.info("Marked for cancellation: " + fileName);
				return true;
			}
		}
		return false;
	}

	/** Collects all asset file names recursively that are tagged with the specified tag,
	 * but only those not referenced by untagged or differently-tagged assets. */
	private Array<String> collectCancellableAssetsByTag (String tag) {
		Array<String> result = new Array<String>();
		Array<AssetDescriptor> taggedDescs = tagToAssets.get(tag);
		if (taggedDescs == null) return result;

		for (AssetDescriptor desc : taggedDescs) {
			if (!isAssetReferencedByOthers(desc.fileName, tag)) {
				result.add(desc.fileName);
			}
		}
		return result;
	}

	/** Collects all asset file names recursively that have priority below the specified threshold,
	 * but only those not referenced by higher-priority assets. */
	private Array<String> collectCancellableAssetsByPriority (int minPriority) {
		Array<String> result = new Array<String>();

		for (int i = loadQueue.size - 1; i >= 0; i--) {
			AssetDescriptor desc = loadQueue.get(i);
			if (desc.priority < minPriority && !isAssetReferencedByHigherPriority(desc.fileName, minPriority)) {
				result.add(desc.fileName);
			}
		}

		for (AssetLoadingTask task : tasks) {
			AssetDescriptor desc = task.assetDesc;
			if (desc.priority < minPriority && !isAssetReferencedByHigherPriority(desc.fileName, minPriority)) {
				result.add(desc.fileName);
			}
		}

		return result;
	}

	/** Checks if an asset is referenced by any asset with priority >= minPriority. */
	private boolean isAssetReferencedByHigherPriority (String fileName, int minPriority) {
		for (Entry<String, Class> entry : assetTypes.entries()) {
			String parentName = entry.key;
			if (parentName.equals(fileName)) continue;
			Array<String> deps = assetDependencies.get(parentName);
			if (deps != null && deps.contains(fileName, true)) {
				if (getAssetPriority(parentName) >= minPriority) return true;
			}
		}

		for (AssetDescriptor desc : loadQueue) {
			if (desc.fileName.equals(fileName)) continue;
			Array<String> deps = assetDependencies.get(desc.fileName);
			if (deps != null && deps.contains(fileName, true)) {
				if (desc.priority >= minPriority) return true;
			}
		}

		for (AssetLoadingTask task : tasks) {
			if (task.assetDesc.fileName.equals(fileName)) continue;
			Array<String> deps = assetDependencies.get(task.assetDesc.fileName);
			if (deps != null && deps.contains(fileName, true)) {
				if (task.assetDesc.priority >= minPriority) return true;
			}
		}

		return false;
	}

	/** Gets the priority of an asset, checking queue and tasks. */
	private int getAssetPriority (String fileName) {
		for (AssetDescriptor desc : loadQueue) {
			if (desc.fileName.equals(fileName)) return desc.priority;
		}
		for (AssetLoadingTask task : tasks) {
			if (task.assetDesc.fileName.equals(fileName)) return task.assetDesc.priority;
		}
		return Integer.MAX_VALUE;
	}

	private void registerTags (AssetDescriptor desc) {
		if (desc.tags == null || desc.tags.size == 0) return;
		for (Object tagObj : desc.tags) {
			String tag = (String)tagObj;
			Array<AssetDescriptor> taggedAssets = tagToAssets.get(tag);
			if (taggedAssets == null) {
				taggedAssets = new Array<AssetDescriptor>();
				tagToAssets.put(tag, taggedAssets);
			}
			taggedAssets.add(desc);
		}
	}

	private void unregisterTags (AssetDescriptor desc) {
		if (desc.tags == null || desc.tags.size == 0) return;
		for (Object tagObj : desc.tags) {
			String tag = (String)tagObj;
			Array<AssetDescriptor> taggedAssets = tagToAssets.get(tag);
			if (taggedAssets != null) {
				taggedAssets.removeValue(desc, true);
				if (taggedAssets.size == 0) {
					tagToAssets.remove(tag);
				}
			}
		}
	}

	/** Cancels loading of all queued assets with the specified tag.
	 * Assets that are currently being loaded will also be cancelled if they are not
	 * referenced by other untagged assets. Dependencies are properly rolled back.
	 * @param tag the tag to cancel loading for
	 * @return the number of assets that were cancelled */
	public synchronized int cancelLoadingByTag (String tag) {
		int cancelled = 0;
		Array<String> toCancel = collectCancellableAssetsByTag(tag);
		if (toCancel.size == 0) return 0;

		for (String fileName : toCancel) {
			if (cancelLoading(fileName)) {
				cancelled++;
			}
		}
		return cancelled;
	}

	/** Cancels loading of all queued assets with the specified tags.
	 * Assets that are currently being loaded will also be cancelled if they are not
	 * referenced by other assets outside these tags. Dependencies are properly rolled back.
	 * @param tags the tags to cancel loading for
	 * @return the number of assets that were cancelled */
	public synchronized int cancelLoadingByTags (ObjectSet<String> tags) {
		int cancelled = 0;
		ObjectSet<String> allCancellable = new ObjectSet<String>();

		for (Object tagObj : tags) {
			String tag = (String)tagObj;
			Array<String> toCancel = collectCancellableAssetsByTag(tag);
			for (String fileName : toCancel) {
				allCancellable.add(fileName);
			}
		}

		for (String fileName : allCancellable) {
			if (cancelLoading(fileName)) {
				cancelled++;
			}
		}
		return cancelled;
	}

	/** Cancels loading of all queued assets with priority below the specified priority.
	 * Assets that are currently being loaded will also be cancelled if they are not
	 * referenced by higher-priority assets. Dependencies are properly rolled back.
	 * @param priority the minimum priority to keep (inclusive)
	 * @return the number of assets that were cancelled */
	public synchronized int cancelLoadingByPriorityBelow (int priority) {
		int cancelled = 0;
		Array<String> toCancel = collectCancellableAssetsByPriority(priority);
		if (toCancel.size == 0) return 0;

		for (String fileName : toCancel) {
			if (cancelLoading(fileName)) {
				cancelled++;
			}
		}
		return cancelled;
	}

	/** Cancels loading of a specific asset by file name.
	 * Handles both queued assets and assets currently being loaded (in task stack).
	 * Dependencies are properly rolled back if they are no longer referenced.
	 * @param fileName the file name of the asset to cancel
	 * @return true if the asset was found and cancelled, false otherwise */
	public synchronized boolean cancelLoading (String fileName) {
		if (removeFromLoadQueue(fileName)) {
			return true;
		}

		if (cancelTaskInStack(fileName)) {
			return true;
		}

		log.debug("Asset not found for cancellation: " + fileName);
		return false;
	}

	/** Returns all queued asset descriptors with the specified tag.
	 * @param tag the tag to search for
	 * @return array of asset descriptors with the tag */
	public synchronized Array<AssetDescriptor> getQueuedAssetsByTag (String tag) {
		Array<AssetDescriptor> result = new Array<AssetDescriptor>();
		Array<AssetDescriptor> taggedAssets = tagToAssets.get(tag);
		if (taggedAssets != null) {
			for (AssetDescriptor desc : taggedAssets) {
				boolean inQueue = false;
				for (AssetDescriptor queued : loadQueue) {
					if (queued.fileName.equals(desc.fileName)) {
						inQueue = true;
						break;
					}
				}
				if (inQueue) {
					result.add(desc);
				}
			}
		}
		return result;
	}

	/** Returns all loaded asset file names with the specified tag.
	 * Note: This only returns assets that were loaded with tags specified during load.
	 * @param tag the tag to search for
	 * @return array of asset file names with the tag */
	public synchronized Array<String> getLoadedAssetsByTag (String tag) {
		Array<String> result = new Array<String>();
		Array<AssetDescriptor> taggedAssets = tagToAssets.get(tag);
		if (taggedAssets == null) return result;

		for (AssetDescriptor desc : taggedAssets) {
			if (isLoaded(desc.fileName)) {
				result.add(desc.fileName);
			}
		}
		return result;
	}

	/** Unloads all loaded assets with the specified tag.
	 * Only assets with reference count <= 1 (not referenced by other untagged assets)
	 * will be unloaded. This prevents accidentally unloading shared resources like
	 * common textures, fonts, or audio clips.
	 * @param tag the tag to unload assets for
	 * @return the number of assets that were unloaded */
	public synchronized int unloadByTag (String tag) {
		int unloaded = 0;
		Array<String> loadedWithTag = getLoadedAssetsByTag(tag);
		if (loadedWithTag.size == 0) return 0;

		ObjectIntMap<String> depCount = new ObjectIntMap<String>();
		for (String fileName : loadedWithTag) {
			Array<String> deps = assetDependencies.get(fileName);
			if (deps != null) {
				for (String dep : deps) {
					depCount.getAndIncrement(dep, 0, 1);
				}
			}
		}

		Array<String> sortedAssets = loadedWithTag;
		for (int i = sortedAssets.size - 1; i >= 0; i--) {
			String fileName = sortedAssets.get(i);
			if (!isLoaded(fileName)) continue;

			if (isAssetReferencedByOthers(fileName, tag)) {
				log.debug("Skipping unload (referenced by others): " + fileName);
				continue;
			}

			int refCount = getReferenceCount(fileName);
			if (refCount > 1) {
				log.debug("Skipping unload (refCount > 1): " + fileName + ", refCount: " + refCount);
				continue;
			}

			try {
				unload(fileName);
				unregisterTagsForLoadedAsset(fileName);
				unloaded++;
				log.debug("Unloaded by tag: " + fileName);
			} catch (Exception e) {
				log.error("Failed to unload: " + fileName, e);
			}
		}

		return unloaded;
	}

	/** Unregisters tags for a loaded asset when it is unloaded. */
	private void unregisterTagsForLoadedAsset (String fileName) {
		for (String tag : tagToAssets.keys().toArray()) {
			Array<AssetDescriptor> taggedAssets = tagToAssets.get(tag);
			if (taggedAssets != null) {
				for (int i = taggedAssets.size - 1; i >= 0; i--) {
					if (taggedAssets.get(i).fileName.equals(fileName)) {
						taggedAssets.removeIndex(i);
					}
				}
				if (taggedAssets.size == 0) {
					tagToAssets.remove(tag);
				}
			}
		}
	}

	/** Returns all tags currently in use.
	 * @return set of all tags */
	public synchronized ObjectSet<String> getAllTags () {
		ObjectSet<String> result = new ObjectSet<String>();
		for (String tag : tagToAssets.keys()) {
			result.add(tag);
		}
		return result;
	}

	/** Changes the priority of a queued or in-flight asset.
	 * @param fileName the file name of the asset
	 * @param priority the new priority
	 * @return true if the asset was found and priority was updated, false otherwise */
	public synchronized boolean setPriority (String fileName, int priority) {
		for (int i = 0; i < loadQueue.size; i++) {
			AssetDescriptor desc = loadQueue.get(i);
			if (desc.fileName.equals(fileName)) {
				desc.priority = priority;
				return true;
			}
		}

		for (AssetLoadingTask task : tasks) {
			if (task.assetDesc.fileName.equals(fileName)) {
				task.assetDesc.priority = priority;
				return true;
			}
		}
		return false;
	}

	/** Adds a tag to a queued or in-flight asset.
	 * @param fileName the file name of the asset
	 * @param tag the tag to add
	 * @return true if the asset was found and tag was added, false otherwise */
	public synchronized boolean addTag (String fileName, String tag) {
		for (int i = 0; i < loadQueue.size; i++) {
			AssetDescriptor desc = loadQueue.get(i);
			if (desc.fileName.equals(fileName)) {
				desc.addTag(tag);
				registerTags(desc);
				return true;
			}
		}

		for (AssetLoadingTask task : tasks) {
			if (task.assetDesc.fileName.equals(fileName)) {
				task.assetDesc.addTag(tag);
				registerTags(task.assetDesc);
				return true;
			}
		}
		return false;
	}

	/** Disposes all assets in the manager and stops all asynchronous loading. */
	@Override
	public void dispose () {
		log.debug("Disposing.");
		clear();
		executor.dispose();
	}

	/** Clears and disposes all assets and the preloading queue. */
	public void clear () {
		synchronized (this) {
			loadQueue.clear();
		}

		// Lock is temporarily released to yield to blocked executor threads
		// A pending async task can cause a deadlock if we do not release

		finishLoading();

		synchronized (this) {
			ObjectIntMap<String> dependencyCount = new ObjectIntMap<String>();
			while (assetTypes.size > 0) {
				// for each asset, figure out how often it was referenced
				dependencyCount.clear(51);
				Array<String> assets = assetTypes.keys().toArray();
				for (String asset : assets) {
					Array<String> dependencies = assetDependencies.get(asset);
					if (dependencies == null) continue;
					for (String dependency : dependencies)
						dependencyCount.getAndIncrement(dependency, 0, 1);
				}

				// only dispose of assets that are root assets (not referenced)
				for (String asset : assets)
					if (dependencyCount.get(asset, 0) == 0) unload(asset);
			}

			this.assets.clear(51);
			this.assetTypes.clear(51);
			this.assetDependencies.clear(51);
			this.tagToAssets.clear();
			this.loaded = 0;
			this.toLoad = 0;
			this.peakTasks = 0;
			this.loadQueue.clear();
			this.tasks.clear();
		}
	}

	/** @return the {@link Logger} used by the {@link AssetManager} */
	public Logger getLogger () {
		return log;
	}

	public void setLogger (Logger logger) {
		log = logger;
	}

	/** Returns the reference count of an asset.
	 * @param fileName */
	public synchronized int getReferenceCount (String fileName) {
		Class type = assetTypes.get(fileName);
		if (type == null) throw new GdxRuntimeException("Asset not loaded: " + fileName);
		return assets.get(type).get(fileName).refCount;
	}

	/** Sets the reference count of an asset.
	 * @param fileName */
	public synchronized void setReferenceCount (String fileName, int refCount) {
		Class type = assetTypes.get(fileName);
		if (type == null) throw new GdxRuntimeException("Asset not loaded: " + fileName);
		assets.get(type).get(fileName).refCount = refCount;
	}

	/** @return a string containing ref count and dependency information for all assets. */
	public synchronized String getDiagnostics () {
		StringBuilder buffer = new StringBuilder(256);
		for (Entry<String, Class> entry : assetTypes) {
			String fileName = entry.key;
			Class type = entry.value;

			if (buffer.length() > 0) buffer.append('\n');
			buffer.append(fileName);
			buffer.append(", ");
			buffer.append(ClassReflection.getSimpleName(type));
			buffer.append(", refs: ");
			buffer.append(assets.get(type).get(fileName).refCount);

			Array<String> dependencies = assetDependencies.get(fileName);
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

	/** @return the file names of all loaded assets. */
	public synchronized Array<String> getAssetNames () {
		return assetTypes.keys().toArray();
	}

	/** @return the dependencies of an asset or null if the asset has no dependencies. */
	public synchronized Array<String> getDependencies (String fileName) {
		return assetDependencies.get(fileName);
	}

	/** @return the type of a loaded asset. */
	public synchronized Class getAssetType (String fileName) {
		return assetTypes.get(fileName);
	}

	static class RefCountedContainer {
		Object object;
		int refCount = 1;
	}
}
