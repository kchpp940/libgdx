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
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.Logger;
import com.badlogic.gdx.utils.TimeUtils;
import com.badlogic.gdx.utils.async.AsyncExecutor;

interface TaskCompletionListener {
	void onTaskCompleted (AssetLoadingTask task);

	void onTaskFailed (AssetDescriptor assetDesc, RuntimeException ex);
}

class AssetTaskScheduler {
	final Array<AssetDescriptor> loadQueue = new Array();
	final Array<AssetLoadingTask> tasks = new Array();
	final AsyncExecutor executor;

	int loaded;
	int toLoad;
	int peakTasks;

	private final AssetTaskFactory taskFactory;
	private final AssetCallbackInvoker callbackInvoker;
	private final AssetStorage storage;
	private final AssetReferenceCounter referenceCounter;
	private final AssetDependencyResolver dependencyResolver;
	private final TaskCompletionListener completionListener;
	private final Logger log;

	AssetTaskScheduler (AssetTaskFactory taskFactory, AssetCallbackInvoker callbackInvoker, AsyncExecutor executor,
		AssetStorage storage, AssetReferenceCounter referenceCounter, AssetDependencyResolver dependencyResolver,
		TaskCompletionListener completionListener, Logger log) {
		this.taskFactory = taskFactory;
		this.callbackInvoker = callbackInvoker;
		this.executor = executor;
		this.storage = storage;
		this.referenceCounter = referenceCounter;
		this.dependencyResolver = dependencyResolver;
		this.completionListener = completionListener;
		this.log = log;
	}

	void resetStats () {
		if (loadQueue.size == 0) {
			loaded = 0;
			toLoad = 0;
			peakTasks = 0;
		}
	}

	void addToQueue (AssetDescriptor assetDesc) {
		toLoad++;
		loadQueue.add(assetDesc);
		log.debug("Queued: " + assetDesc);
	}

	int removeFromQueue (String fileName) {
		int foundIndex = -1;
		for (int i = 0; i < loadQueue.size; i++) {
			if (loadQueue.get(i).fileName.equals(fileName)) {
				foundIndex = i;
				break;
			}
		}
		if (foundIndex != -1) {
			toLoad--;
			loadQueue.removeIndex(foundIndex);
		}
		return foundIndex;
	}

	boolean isInQueue (String fileName) {
		for (int i = 0; i < loadQueue.size; i++)
			if (loadQueue.get(i).fileName.equals(fileName)) return true;
		return false;
	}

	boolean isInQueue (String fileName, Class type) {
		for (int i = 0; i < loadQueue.size; i++) {
			AssetDescriptor assetDesc = loadQueue.get(i);
			if (assetDesc.type == type && assetDesc.fileName.equals(fileName)) return true;
		}
		return false;
	}

	AssetLoadingTask getCurrentTask () {
		if (tasks.size == 0) return null;
		return tasks.first();
	}

	boolean isCurrentTask (String fileName) {
		if (tasks.size > 0 && tasks.first().assetDesc.fileName.equals(fileName)) return true;
		return false;
	}

	boolean isInTaskList (String fileName, Class type) {
		for (int i = 0; i < tasks.size; i++) {
			AssetDescriptor desc = tasks.get(i).assetDesc;
			if (desc.fileName.equals(fileName) && !desc.type.equals(type)) return true;
		}
		return false;
	}

	Class getTaskType (String fileName) {
		for (int i = 0; i < tasks.size; i++) {
			AssetDescriptor desc = tasks.get(i).assetDesc;
			if (desc.fileName.equals(fileName)) return desc.type;
		}
		return null;
	}

	void nextTask () {
		AssetDescriptor assetDesc = loadQueue.removeIndex(0);

		if (storage.isAssetLoaded(assetDesc.fileName)) {
			log.debug("Already loaded: " + assetDesc);
			referenceCounter.incrementReferenceCount(assetDesc.fileName);
			referenceCounter.incrementRefCountedDependencies(assetDesc.fileName);
			if (assetDesc.params != null && assetDesc.params.loadedCallback != null)
				callbackInvoker.invokeLoadedCallback(assetDesc.params.loadedCallback, assetDesc.fileName, assetDesc.type);
			loaded++;
		} else {
			log.info("Loading: " + assetDesc);
			addTask(assetDesc);
		}
	}

	private void addTask (AssetDescriptor assetDesc) {
		AssetLoader loader = dependencyResolver.getLoader(assetDesc.type, assetDesc.fileName);
		if (loader == null) throw new GdxRuntimeException("No loader for type: " + assetDesc.type.getSimpleName());
		tasks.add(taskFactory.createTask(assetDesc, loader));
		peakTasks++;
	}

	void injectTask (AssetDescriptor assetDesc) {
		addTask(assetDesc);
	}

	boolean updateTask () {
		AssetLoadingTask task = tasks.peek();

		boolean complete = true;
		try {
			complete = task.cancel || task.update();
		} catch (RuntimeException ex) {
			task.cancel = true;
			completionListener.onTaskFailed(task.assetDesc, ex);
		}

		if (complete) {
			if (tasks.size == 1) {
				loaded++;
				peakTasks = 0;
			}
			tasks.pop();

			if (task.cancel) return true;

			storage.addAsset(task.assetDesc.fileName, task.assetDesc.type, task.asset);

			if (task.assetDesc.params != null && task.assetDesc.params.loadedCallback != null)
				callbackInvoker.invokeLoadedCallback(task.assetDesc.params.loadedCallback, task.assetDesc.fileName,
					task.assetDesc.type);

			long endTime = TimeUtils.nanoTime();
			log.debug("Loaded: " + (endTime - task.startTime) / 1000000f + "ms " + task.assetDesc);

			return true;
		}
		return false;
	}

	AssetLoadingTask popTask () {
		return tasks.pop();
	}

	void clearTasks () {
		tasks.clear();
	}

	boolean hasTasks () {
		return tasks.size > 0;
	}

	boolean hasQueuedItems () {
		return loadQueue.size > 0;
	}

	boolean isFinished () {
		return loadQueue.size == 0 && tasks.size == 0;
	}

	int getQueuedAssetCount () {
		return loadQueue.size + tasks.size;
	}

	float getProgress () {
		if (toLoad == 0) return 1;
		float fractionalLoaded = loaded;
		if (peakTasks > 0) {
			fractionalLoaded += ((peakTasks - tasks.size) / (float)peakTasks);
		}
		return Math.min(1, fractionalLoaded / toLoad);
	}

	void clearQueue () {
		loadQueue.clear();
	}

	void resetCounters () {
		loaded = 0;
		toLoad = 0;
		peakTasks = 0;
	}
}
