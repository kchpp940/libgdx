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

package com.badlogic.gdx.backends.lwjgl3;

public enum Lwjgl3FocusPolicy {

	/** 主窗口优先：子窗口获得焦点时自动将焦点切回主窗口。适用于子窗口仅用于显示预览，不需要交互的场景。 */
	MAIN_WINDOW_FIRST,

	/** 允许子窗口交互：子窗口获得焦点时保持焦点，同步更新 currentWindow 和 Gdx.* 静态变量。适用于子窗口需要用户交互的场景。 */
	ALLOW_CHILD_INTERACTION,

	/** 手动切换：焦点切换完全由应用程序代码控制，框架不自动切换焦点。适用于需要完全控制焦点行为的复杂场景。 */
	MANUAL

}