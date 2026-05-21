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

package com.badlogic.gdx.scenes.scene2d;

import com.badlogic.gdx.utils.Null;
import com.badlogic.gdx.utils.Pool.Poolable;
import com.badlogic.gdx.utils.PoolManager;
import com.badlogic.gdx.utils.SnapshotArray;

/** Manages touch focus for the stage. Touch focus allows a listener to receive all touch dragged and touch up events for a
 * specific pointer and button, even if the touch moves outside the actor.
 * @author Nathan Sweet
 * @author Modified for refactoring */
public class TouchFocusManager {
	private final Stage stage;
	private final PoolManager pools;
	private final SnapshotArray<TouchFocusManager.TouchFocus> touchFocuses;

	public TouchFocusManager (Stage stage, PoolManager pools, SnapshotArray<? extends TouchFocusManager.TouchFocus> touchFocuses) {
		this.stage = stage;
		this.pools = pools;
		this.touchFocuses = (SnapshotArray<TouchFocusManager.TouchFocus>)touchFocuses;
	}

	/** Adds the listener to be notified for all touchDragged and touchUp events for the specified pointer and button. Touch focus
	 * is added automatically when true is returned from
	 * {@link InputListener#touchDown(InputEvent, float, float, int, int) touchDown}. The specified actors will be used as the
	 * {@link Event#getListenerActor() listener actor} and {@link Event#getTarget() target} for the touchDragged and touchUp
	 * events. */
	public void addTouchFocus (EventListener listener, Actor listenerActor, Actor target, int pointer, int button) {
		Stage.TouchFocus focus = pools.obtain(Stage.TouchFocus.class);
		focus.listenerActor = listenerActor;
		focus.target = target;
		focus.listener = listener;
		focus.pointer = pointer;
		focus.button = button;
		touchFocuses.add(focus);
	}

	/** Removes touch focus for the specified listener, pointer, and button. Note the listener will not receive a touchUp event
	 * when this method is used. */
	public void removeTouchFocus (EventListener listener, Actor listenerActor, Actor target, int pointer, int button) {
		SnapshotArray<TouchFocus> touchFocuses = this.touchFocuses;
		for (int i = touchFocuses.size - 1; i >= 0; i--) {
			TouchFocus focus = touchFocuses.get(i);
			if (focus.listener == listener && focus.listenerActor == listenerActor && focus.target == target
				&& focus.pointer == pointer && focus.button == button) {
				touchFocuses.removeIndex(i);
				if (focus instanceof Stage.TouchFocus) {
					pools.free((Stage.TouchFocus)focus);
				} else {
					pools.free(focus);
				}
			}
		}
	}

	/** Cancels touch focus for all listeners with the specified listener actor.
	 * @see #cancelAll() */
	public void cancel (Actor listenerActor) {
		InputEvent event = null;
		SnapshotArray<TouchFocus> touchFocuses = this.touchFocuses;
		TouchFocus[] items = touchFocuses.begin();
		for (int i = 0, n = touchFocuses.size; i < n; i++) {
			TouchFocus focus = items[i];
			if (focus.listenerActor != listenerActor) continue;
			if (!touchFocuses.removeValue(focus, true)) continue;

			if (event == null) {
				event = pools.obtain(InputEvent.class);
				event.setType(InputEvent.Type.touchUp);
				event.setStage(stage);
				event.setCancelled(true);
				event.setStageX(Integer.MIN_VALUE);
				event.setStageY(Integer.MIN_VALUE);
			}

			event.setTarget(focus.target);
			event.setListenerActor(focus.listenerActor);
			event.setPointer(focus.pointer);
			event.setButton(focus.button);
			focus.listener.handle(event);
		}
		touchFocuses.end();

		if (event != null) pools.free(event);
	}

	/** Removes all touch focus listeners, sending a touchUp event to each listener. Listeners typically expect to receive a
	 * touchUp event when they have touch focus. The event is marked as cancelled so listeners can respond appropriately. */
	public void cancelAll () {
		cancelAllExcept(null, null);
	}

	/** Cancels touch focus for all listeners except the specified listener.
	 * @see #cancelAll() */
	public void cancelAllExcept (@Null EventListener exceptListener, @Null Actor exceptActor) {
		InputEvent event = pools.obtain(InputEvent.class);
		event.setType(InputEvent.Type.touchUp);
		event.setStage(stage);
		event.setCancelled(true);
		event.setStageX(Integer.MIN_VALUE);
		event.setStageY(Integer.MIN_VALUE);

		SnapshotArray<TouchFocus> touchFocuses = this.touchFocuses;
		TouchFocus[] items = touchFocuses.begin();
		for (int i = 0, n = touchFocuses.size; i < n; i++) {
			TouchFocus focus = items[i];
			if (focus.listener == exceptListener && focus.listenerActor == exceptActor) continue;
			if (!touchFocuses.removeValue(focus, true)) continue;
			event.setTarget(focus.target);
			event.setListenerActor(focus.listenerActor);
			event.setPointer(focus.pointer);
			event.setButton(focus.button);
			focus.listener.handle(event);
		}
		touchFocuses.end();

		pools.free(event);
	}

	/** Dispatches a touch dragged event to all touch focuses for the specified pointer.
	 * @return true if any touch focus handled the event. */
	public boolean dispatchTouchDragged (InputEvent event, int pointer) {
		SnapshotArray<TouchFocus> touchFocuses = this.touchFocuses;
		TouchFocus[] focuses = touchFocuses.begin();
		for (int i = 0, n = touchFocuses.size; i < n; i++) {
			TouchFocus focus = focuses[i];
			if (focus.pointer != pointer) continue;
			if (!touchFocuses.contains(focus, true)) continue;
			event.setTarget(focus.target);
			event.setListenerActor(focus.listenerActor);
			if (focus.listener.handle(event)) event.handle();
		}
		touchFocuses.end();
		return event.isHandled();
	}

	/** Dispatches a touch up event to all touch focuses for the specified pointer and button.
	 * @return true if any touch focus handled the event. */
	public boolean dispatchTouchUp (InputEvent event, int pointer, int button) {
		SnapshotArray<TouchFocus> touchFocuses = this.touchFocuses;
		TouchFocus[] focuses = touchFocuses.begin();
		for (int i = 0, n = touchFocuses.size; i < n; i++) {
			TouchFocus focus = focuses[i];
			if (focus.pointer != pointer || focus.button != button) continue;
			if (!touchFocuses.removeValue(focus, true)) continue;
			event.setTarget(focus.target);
			event.setListenerActor(focus.listenerActor);
			if (focus.listener.handle(event)) event.handle();
			if (focus instanceof Stage.TouchFocus) {
				pools.free((Stage.TouchFocus)focus);
			} else {
				pools.free(focus);
			}
		}
		touchFocuses.end();
		return event.isHandled();
	}

	/** Returns true if the specified actor is a target actor for any touch focus. */
	public boolean isTarget (Actor actor) {
		for (int i = 0, n = touchFocuses.size; i < n; i++)
			if (touchFocuses.get(i).target == actor) return true;
		return false;
	}

	/** Returns true if the specified actor is a listener actor for any touch focus. */
	public boolean isListener (Actor actor) {
		for (int i = 0, n = touchFocuses.size; i < n; i++)
			if (touchFocuses.get(i).listenerActor == actor) return true;
		return false;
	}

	/** Returns the number of active touch focuses. */
	public int size () {
		return touchFocuses.size;
	}

	/** Internal class for managing touch focus. Public only for GWT.
	 * @author Nathan Sweet */
	public static class TouchFocus implements Poolable {
		EventListener listener;
		Actor listenerActor, target;
		int pointer, button;

		public void reset () {
			listenerActor = null;
			listener = null;
			target = null;
		}
	}
}
