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

import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.GdxRuntimeException;
import com.badlogic.gdx.utils.Logger;

interface UnloadCallback {
	void unload (String fileName);
}

class AssetRollbackManager {
	private final AssetStorage storage;
	private final AssetTaskScheduler taskScheduler;
	private final UnloadCallback unloadCallback;
	private final Logger log;
	private AssetErrorListener errorListener;

	AssetRollbackManager (AssetStorage storage, AssetTaskScheduler taskScheduler, UnloadCallback unloadCallback, Logger log) {
		this.storage = storage;
		this.taskScheduler = taskScheduler;
		this.unloadCallback = unloadCallback;
		this.log = log;
	}

	void setErrorListener (AssetErrorListener listener) {
		this.errorListener = listener;
	}

	void handleTaskError (Throwable t) {
		log.error("Error loading asset.", t);

		if (taskScheduler.tasks.isEmpty()) throw new GdxRuntimeException(t);

		AssetLoadingTask task = taskScheduler.popTask();
		AssetDescriptor assetDesc = task.assetDesc;

		rollbackDependencies(task);

		taskScheduler.clearTasks();

		notifyErrorListener(assetDesc, t);
	}

	private void rollbackDependencies (AssetLoadingTask task) {
		if (task.dependenciesLoaded && task.dependencies != null) {
			for (AssetDescriptor desc : task.dependencies) {
				unloadCallback.unload(desc.fileName);
			}
		}
	}

	private void notifyErrorListener (AssetDescriptor assetDesc, Throwable t) {
		if (errorListener != null)
			errorListener.error(assetDesc, t);
		else
			throw new GdxRuntimeException(t);
	}

	void disposeAsset (Object asset) {
		if (asset instanceof Disposable) {
			((Disposable)asset).dispose();
		}
	}
}
