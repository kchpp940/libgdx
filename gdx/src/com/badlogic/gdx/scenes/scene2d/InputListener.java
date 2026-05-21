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

import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Null;

/** EventListener for low-level input events. Unpacks {@link InputEvent}s and calls the appropriate method. By default the methods
 * here do nothing with the event. Users are expected to override the methods they are interested in, like this:
 * 
 * <pre>
 * actor.addListener(new InputListener() {
 * 	public boolean touchDown (InputEvent event, float x, float y, int pointer, int button) {
 * 		Gdx.app.log(&quot;Example&quot;, &quot;touch started at (&quot; + x + &quot;, &quot; + y + &quot;)&quot;);
 * 		return false;
 * 	}
 * 
 * 	public void touchUp (InputEvent event, float x, float y, int pointer, int button) {
 * 		Gdx.app.log(&quot;Example&quot;, &quot;touch done at (&quot; + x + &quot;, &quot; + y + &quot;)&quot;);
 * 	}
 * });
 * </pre>
 */
public class InputListener implements EventListener {
	static private final Vector2 tmpCoords = new Vector2();

	/** Try to handle the given event, if it is an {@link InputEvent}.
	 * <p>
	 * If the input event is of type {@link InputEvent.Type#touchDown} and {@link InputEvent#getTouchFocus()} is true and
	 * {@link #touchDown(InputEvent, float, float, int, int)} returns true (indicating the event was handled) then this listener is
	 * added to the stage's {@link Stage#addTouchFocus(EventListener, Actor, Actor, int, int) touch focus} so it will receive all
	 * touch dragged events until the next touch up event. */
	public boolean handle (Event e) {
		if (!(e instanceof InputEvent)) return false;
		InputEvent event = (InputEvent)e;

		if (isKeyEvent(event)) return handleKeyEvent(event);
		if (event.isCancelled()) return handleCancelledEvent(event);

		event.toCoordinates(event.getListenerActor(), tmpCoords);
		return handlePositionedEvent(event, tmpCoords);
	}

	private boolean isKeyEvent (InputEvent event) {
		switch (event.getType()) {
		case keyDown:
		case keyUp:
		case keyTyped:
			return true;
		default:
			return false;
		}
	}

	private boolean handleKeyEvent (InputEvent event) {
		switch (event.getType()) {
		case keyDown:
			return keyDown(event, event.getKeyCode());
		case keyUp:
			return keyUp(event, event.getKeyCode());
		case keyTyped:
			return keyTyped(event, event.getCharacter());
		default:
			return false;
		}
	}

	private boolean handleCancelledEvent (InputEvent event) {
		if (event.getType() == InputEvent.Type.touchUp) {
			cancelled();
			return true;
		}
		return false;
	}

	private boolean handlePositionedEvent (InputEvent event, Vector2 coords) {
		switch (event.getType()) {
		case touchDown:
			return handleTouchDown(event, coords);
		case touchUp:
			touchUp(event, coords.x, coords.y, event.getPointer(), event.getButton());
			return true;
		case touchDragged:
			touchDragged(event, coords.x, coords.y, event.getPointer());
			return true;
		case mouseMoved:
			return mouseMoved(event, coords.x, coords.y);
		case scrolled:
			return scrolled(event, coords.x, coords.y, event.getScrollAmountX(), event.getScrollAmountY());
		case enter:
			enter(event, coords.x, coords.y, event.getPointer(), event.getRelatedActor());
			return false;
		case exit:
			exit(event, coords.x, coords.y, event.getPointer(), event.getRelatedActor());
			return false;
		default:
			return false;
		}
	}

	private boolean handleTouchDown (InputEvent event, Vector2 coords) {
		boolean handled = touchDown(event, coords.x, coords.y, event.getPointer(), event.getButton());
		if (handled && event.getTouchFocus()) {
			event.getStage().addTouchFocus(this, event.getListenerActor(), event.getTarget(), event.getPointer(),
				event.getButton());
		}
		return handled;
	}

	/** Called when a touch up event is cancelled due to touch focus cancellation. Subclasses can override to handle cleanup. */
	protected void cancelled () {
	}

	/** Called when a mouse button or a finger touch goes down on the actor. If true is returned, this listener will have
	 * {@link Stage#addTouchFocus(EventListener, Actor, Actor, int, int) touch focus}, so it will receive all touchDragged and
	 * touchUp events, even those not over this actor, until touchUp is received. Also when true is returned, the event is
	 * {@link Event#handle() handled}.
	 * @see InputEvent */
	public boolean touchDown (InputEvent event, float x, float y, int pointer, int button) {
		return false;
	}

	/** Called when a mouse button or a finger touch goes up anywhere, but only if touchDown previously returned true for the mouse
	 * button or touch. The touchUp event is always {@link Event#handle() handled}.
	 * @see InputEvent */
	public void touchUp (InputEvent event, float x, float y, int pointer, int button) {
	}

	/** Called when a mouse button or a finger touch is moved anywhere, but only if touchDown previously returned true for the
	 * mouse button or touch. The touchDragged event is always {@link Event#handle() handled}.
	 * @see InputEvent */
	public void touchDragged (InputEvent event, float x, float y, int pointer) {
	}

	/** Called any time the mouse is moved when a button is not down. This event only occurs on the desktop. When true is returned,
	 * the event is {@link Event#handle() handled}.
	 * @see InputEvent */
	public boolean mouseMoved (InputEvent event, float x, float y) {
		return false;
	}

	/** Called any time the mouse cursor or a finger touch is moved over an actor. On the desktop, this event occurs even when no
	 * mouse buttons are pressed (pointer will be -1).
	 * @param fromActor May be null.
	 * @see InputEvent */
	public void enter (InputEvent event, float x, float y, int pointer, @Null Actor fromActor) {
	}

	/** Called any time the mouse cursor or a finger touch is moved out of an actor. On the desktop, this event occurs even when no
	 * mouse buttons are pressed (pointer will be -1).
	 * @param toActor May be null.
	 * @see InputEvent */
	public void exit (InputEvent event, float x, float y, int pointer, @Null Actor toActor) {
	}

	/** Called when the mouse wheel has been scrolled. When true is returned, the event is {@link Event#handle() handled}. */
	public boolean scrolled (InputEvent event, float x, float y, float amountX, float amountY) {
		return false;
	}

	/** Called when a key goes down. When true is returned, the event is {@link Event#handle() handled}. */
	public boolean keyDown (InputEvent event, int keycode) {
		return false;
	}

	/** Called when a key goes up. When true is returned, the event is {@link Event#handle() handled}. */
	public boolean keyUp (InputEvent event, int keycode) {
		return false;
	}

	/** Called when a key is typed. When true is returned, the event is {@link Event#handle() handled}.
	 * @param character May be 0 for key typed events that don't map to a character (ctrl, shift, etc). */
	public boolean keyTyped (InputEvent event, char character) {
		return false;
	}
}
