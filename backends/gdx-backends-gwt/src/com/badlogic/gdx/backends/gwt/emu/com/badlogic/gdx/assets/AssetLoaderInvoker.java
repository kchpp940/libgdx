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

import com.badlogic.gdx.assets.loaders.AsynchronousAssetLoader;
import com.badlogic.gdx.assets.loaders.SynchronousAssetLoader;
import com.badlogic.gdx.files.FileHandle;

interface AssetLoaderInvoker {
	<T, P extends AssetLoaderParameters<T>> void invokeLoadAsync (AsynchronousAssetLoader<T, P> loader, String fileName,
		FileHandle file, P parameter);

	<T, P extends AssetLoaderParameters<T>> T invokeLoadSync (AsynchronousAssetLoader<T, P> loader, String fileName,
		FileHandle file, P parameter);

	<T, P extends AssetLoaderParameters<T>> void invokeUnloadAsync (AsynchronousAssetLoader<T, P> loader, String fileName,
		FileHandle file, P parameter);

	<T, P extends AssetLoaderParameters<T>> T invokeSyncLoad (SynchronousAssetLoader<T, P> loader, String fileName,
		FileHandle file, P parameter);
}
