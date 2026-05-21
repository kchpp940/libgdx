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

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Application.ApplicationType;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.scenes.scene2d.InputEvent.Type;
import com.badlogic.gdx.utils.Null;
import com.badlogic.gdx.utils.PoolManager;

/** Central dispatcher for input events in the stage. Handles the creation, routing, and lifecycle of all input events.
 * <p>
 * This class unifies the event flow for:
 * <ul>
 * <li>Touch events (down, dragged, up, cancelled)</li>
 * <li>Mouse events (moved, scrolled)</li>
 * <li>Keyboard events (down, up, typed)</li>
 * <li>Enter/exit events</li>
 * </ul>
 * @author Modified for refactoring */
public class InputEventDispatcher {
	private final Stage stage;
	private final Group root;
	private final PoolManager pools;
	private final TouchFocusManager touchFocusManager;

	private final Vector2 tempCoords = new Vector2();
	private final Actor[] pointerOverActors = new Actor[20];
	private final boolean[] pointerTouched = new boolean[20];
	private final int[] pointerScreenX = new int[20], pointerScreenY = new int[20];
	private int mouseScreenX, mouseScreenY;
	private @Null Actor mouseOverActor;

	public InputEventDispatcher (Stage stage, Group root, PoolManager pools, TouchFocusManager touchFocusManager) {
		this.stage = stage;
		this.root = root;
		this.pools = pools;
		this.touchFocusManager = touchFocusManager;
	}

	/** Updates over actors. Done in act() because actors may change position, which can fire enter/exit without an input event. */
	public void updateOverActors () {
		for (int pointer = 0, n = pointerOverActors.length; pointer < n; pointer++) {
			Actor overLast = pointerOverActors[pointer];
			if (pointerTouched[pointer]) {
				pointerOverActors[pointer] = fireEnterAndExit(overLast, pointerScreenX[pointer], pointerScreenY[pointer], pointer);
			} else if (overLast != null) {
				pointerOverActors[pointer] = null;
				fireExit(overLast, pointerScreenX[pointer], pointerScreenY[pointer], pointer);
			}
		}

		ApplicationType type = Gdx.app.getType();
		if (type == ApplicationType.Desktop || type == ApplicationType.Applet || type == ApplicationType.WebGL)
			mouseOverActor = fireEnterAndExit(mouseOverActor, mouseScreenX, mouseScreenY, -1);
	}

	private @Null Actor fireEnterAndExit (@Null Actor overLast, int screenX, int screenY, int pointer) {
		stage.screenToStageCoordinates(tempCoords.set(screenX, screenY));
		Actor over = stage.hit(tempCoords.x, tempCoords.y, true);
		if (over == overLast) return overLast;

		if (overLast != null) {
			InputEvent event = createInputEvent(Type.exit, screenX, screenY);
			event.setPointer(pointer);
			event.setRelatedActor(over);
			overLast.fire(event);
			pools.free(event);
		}

		if (over != null) {
			InputEvent event = createInputEvent(Type.enter, screenX, screenY);
			event.setPointer(pointer);
			event.setRelatedActor(overLast);
			over.fire(event);
			pools.free(event);
		}
		return over;
	}

	private void fireExit (Actor actor, int screenX, int screenY, int pointer) {
		stage.screenToStageCoordinates(tempCoords.set(screenX, screenY));
		InputEvent event = createInputEvent(Type.exit, tempCoords.x, tempCoords.y);
		event.setPointer(pointer);
		event.setRelatedActor(actor);
		actor.fire(event);
		pools.free(event);
	}

	/** Called when an actor is removed from the stage. */
	public void actorRemoved (Actor actor) {
		for (int pointer = 0, n = pointerOverActors.length; pointer < n; pointer++) {
			if (actor == pointerOverActors[pointer]) {
				pointerOverActors[pointer] = null;
				fireExit(actor, pointerScreenX[pointer], pointerScreenY[pointer], pointer);
			}
		}

		if (actor == mouseOverActor) {
			mouseOverActor = null;
			fireExit(actor, mouseScreenX, mouseScreenY, -1);
		}
	}

	/** Dispatches a touch down event. */
	public boolean dispatchTouchDown (int screenX, int screenY, int pointer, int button) {
		if (!stage.isInsideViewport(screenX, screenY)) return false;

		pointerTouched[pointer] = true;
		pointerScreenX[pointer] = screenX;
		pointerScreenY[pointer] = screenY;

		stage.screenToStageCoordinates(tempCoords.set(screenX, screenY));
		InputEvent event = createInputEvent(Type.touchDown, tempCoords.x, tempCoords.y);
		event.setPointer(pointer);
		event.setButton(button);

		Actor target = stage.hit(tempCoords.x, tempCoords.y, true);
		if (target == null) {
			if (root.getTouchable() == Touchable.enabled) root.fire(event);
		} else
			target.fire(event);

		boolean handled = event.isHandled();
		pools.free(event);
		return handled;
	}

	/** Dispatches a touch dragged event. */
	public boolean dispatchTouchDragged (int screenX, int screenY, int pointer) {
		pointerScreenX[pointer] = screenX;
		pointerScreenY[pointer] = screenY;
		mouseScreenX = screenX;
		mouseScreenY = screenY;

		if (touchFocusManager.size() == 0) return false;

		stage.screenToStageCoordinates(tempCoords.set(screenX, screenY));
		InputEvent event = createInputEvent(Type.touchDragged, tempCoords.x, tempCoords.y);
		event.setPointer(pointer);

		boolean handled = touchFocusManager.dispatchTouchDragged(event, pointer);
		pools.free(event);
		return handled;
	}

	/** Dispatches a touch up event. */
	public boolean dispatchTouchUp (int screenX, int screenY, int pointer, int button) {
		pointerTouched[pointer] = false;
		pointerScreenX[pointer] = screenX;
		pointerScreenY[pointer] = screenY;

		if (touchFocusManager.size() == 0) return false;

		stage.screenToStageCoordinates(tempCoords.set(screenX, screenY));
		InputEvent event = createInputEvent(Type.touchUp, tempCoords.x, tempCoords.y);
		event.setPointer(pointer);
		event.setButton(button);

		boolean handled = touchFocusManager.dispatchTouchUp(event, pointer, button);
		pools.free(event);
		return handled;
	}

	/** Dispatches a touch cancelled event. */
	public boolean dispatchTouchCancelled (int screenX, int screenY, int pointer, int button) {
		touchFocusManager.cancelAll();
		return false;
	}

	/** Dispatches a mouse moved event. */
	public boolean dispatchMouseMoved (int screenX, int screenY) {
		mouseScreenX = screenX;
		mouseScreenY = screenY;

		if (!stage.isInsideViewport(screenX, screenY)) return false;

		stage.screenToStageCoordinates(tempCoords.set(screenX, screenY));
		InputEvent event = createInputEvent(Type.mouseMoved, tempCoords.x, tempCoords.y);

		Actor target = stage.hit(tempCoords.x, tempCoords.y, true);
		if (target == null) target = root;

		target.fire(event);
		boolean handled = event.isHandled();
		pools.free(event);
		return handled;
	}

	/** Dispatches a scrolled event. */
	public boolean dispatchScrolled (@Null Actor scrollFocus, float amountX, float amountY) {
		Actor target = scrollFocus == null ? root : scrollFocus;

		stage.screenToStageCoordinates(tempCoords.set(mouseScreenX, mouseScreenY));
		InputEvent event = createInputEvent(Type.scrolled, tempCoords.x, tempCoords.y);
		event.setScrollAmountX(amountX);
		event.setScrollAmountY(amountY);

		target.fire(event);
		boolean handled = event.isHandled();
		pools.free(event);
		return handled;
	}

	/** Dispatches a key down event. */
	public boolean dispatchKeyDown (@Null Actor keyboardFocus, int keyCode) {
		Actor target = keyboardFocus == null ? root : keyboardFocus;
		InputEvent event = pools.obtain(InputEvent.class);
		event.setType(Type.keyDown);
		event.setStage(stage);
		event.setKeyCode(keyCode);

		target.fire(event);
		boolean handled = event.isHandled();
		pools.free(event);
		return handled;
	}

	/** Dispatches a key up event. */
	public boolean dispatchKeyUp (@Null Actor keyboardFocus, int keyCode) {
		Actor target = keyboardFocus == null ? root : keyboardFocus;
		InputEvent event = pools.obtain(InputEvent.class);
		event.setType(Type.keyUp);
		event.setStage(stage);
		event.setKeyCode(keyCode);

		target.fire(event);
		boolean handled = event.isHandled();
		pools.free(event);
		return handled;
	}

	/** Dispatches a key typed event. */
	public boolean dispatchKeyTyped (@Null Actor keyboardFocus, char character) {
		Actor target = keyboardFocus == null ? root : keyboardFocus;
		InputEvent event = pools.obtain(InputEvent.class);
		event.setType(Type.keyTyped);
		event.setStage(stage);
		event.setCharacter(character);

		target.fire(event);
		boolean handled = event.isHandled();
		pools.free(event);
		return handled;
	}

	/** Creates a new InputEvent from the pool with common fields set. */
	private InputEvent createInputEvent (Type type, float stageX, float stageY) {
		InputEvent event = pools.obtain(InputEvent.class);
		event.setType(type);
		event.setStage(stage);
		event.setStageX(stageX);
		event.setStageY(stageY);
		return event;
	}

	/** Resets all internal state. */
	public void reset () {
		for (int i = 0; i < pointerOverActors.length; i++) {
			pointerOverActors[i] = null;
			pointerTouched[i] = false;
			pointerScreenX[i] = 0;
			pointerScreenY[i] = 0;
		}
		mouseOverActor = null;
		mouseScreenX = 0;
		mouseScreenY = 0;
	}
}
