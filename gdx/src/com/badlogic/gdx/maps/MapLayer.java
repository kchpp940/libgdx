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

package com.badlogic.gdx.maps;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.utils.GdxRuntimeException;

/** Map layer containing a set of objects and properties */
public class MapLayer {
	private String name = "";
	private float opacity = 1.0f;
	private float targetOpacity = 1.0f;
	private float transitionSpeed = 0.0f;
	private Color tintColor = new Color(Color.WHITE);
	private Color tempColor = new Color(Color.WHITE);
	private boolean visible = true;
	private boolean cullingEnabled = true;
	private float zIndex = 0;
	private float offsetX;
	private float offsetY;
	private float renderOffsetX;
	private float renderOffsetY;
	private float parallaxX = 1;
	private float parallaxY = 1;
	private boolean renderOffsetDirty = true;
	private boolean dirty = true;
	private MapLayer parent;
	private MapObjects objects = new MapObjects();
	private MapProperties properties = new MapProperties();

	/** @return layer's name */
	public String getName () {
		return name;
	}

	/** @param name new name for the layer */
	public void setName (String name) {
		this.name = name;
	}

	/** @return layer's opacity */
	public float getOpacity () {
		if (parent != null)
			return opacity * parent.getOpacity();
		else
			return opacity;
	}

	/** @param opacity new opacity for the layer */
	public void setOpacity (float opacity) {
		if (this.opacity != opacity) {
			this.opacity = opacity;
			markDirty();
		}
	}

	/** Returns a temporary color that is the combination of this layer's tint color and its parent's tint color. The returned
	 * color is reused internally, so it should not be held onto or modified.
	 * @return layer's tint color combined with the parent's tint color */
	public Color getCombinedTintColor () {
		if (parent != null) {
			return tempColor.set(tintColor).mul(parent.getCombinedTintColor());
		} else {
			return tempColor.set(tintColor);
		}
	}

	/** @return layer's tint color */
	public Color getTintColor () {
		return tintColor;
	}

	/** @param tintColor new tint color for the layer */
	public void setTintColor (Color tintColor) {
		if (!this.tintColor.equals(tintColor)) {
			this.tintColor.set(tintColor);
			markDirty();
		}
	}

	/** @return layer's x offset */
	public float getOffsetX () {
		return offsetX;
	}

	/** @param offsetX new x offset for the layer */
	public void setOffsetX (float offsetX) {
		if (this.offsetX != offsetX) {
			this.offsetX = offsetX;
			invalidateRenderOffset();
			markDirty();
		}
	}

	/** @return layer's y offset */
	public float getOffsetY () {
		return offsetY;
	}

	/** @param offsetY new y offset for the layer */
	public void setOffsetY (float offsetY) {
		if (this.offsetY != offsetY) {
			this.offsetY = offsetY;
			invalidateRenderOffset();
			markDirty();
		}
	}

	/** @return layer's parallax scrolling factor for x-axis */
	public float getParallaxX () {
		return parallaxX;
	}

	public void setParallaxX (float parallaxX) {
		if (this.parallaxX != parallaxX) {
			this.parallaxX = parallaxX;
			markDirty();
		}
	}

	/** @return layer's parallax scrolling factor for y-axis */
	public float getParallaxY () {
		return parallaxY;
	}

	public void setParallaxY (float parallaxY) {
		if (this.parallaxY != parallaxY) {
			this.parallaxY = parallaxY;
			markDirty();
		}
	}

	/** @return the layer's x render offset, this takes into consideration all parent layers' offsets */
	public float getRenderOffsetX () {
		if (renderOffsetDirty) calculateRenderOffsets();
		return renderOffsetX;
	}

	/** @return the layer's y render offset, this takes into consideration all parent layers' offsets */
	public float getRenderOffsetY () {
		if (renderOffsetDirty) calculateRenderOffsets();
		return renderOffsetY;
	}

	/** set the renderOffsetDirty state to true, when this layer or any parents' offset has changed **/
	public void invalidateRenderOffset () {
		renderOffsetDirty = true;
	}

	/** @return the layer's parent {@link MapLayer}, or null if the layer does not have a parent **/
	public MapLayer getParent () {
		return parent;
	}

	/** @param parent the layer's new parent {@MapLayer}, internal use only **/
	public void setParent (MapLayer parent) {
		if (parent == this) throw new GdxRuntimeException("Can't set self as the parent");
		this.parent = parent;
	}

	/** @return collection of objects contained in the layer */
	public MapObjects getObjects () {
		return objects;
	}

	/** @return whether the layer is visible or not */
	public boolean isVisible () {
		return visible;
	}

	/** @param visible toggles layer's visibility */
	public void setVisible (boolean visible) {
		if (this.visible != visible) {
			this.visible = visible;
			markDirty();
		}
	}

	/** @return layer's z-index, used for custom rendering order */
	public float getZIndex () {
		return zIndex;
	}

	/** @param zIndex the new z-index for the layer, higher values render on top */
	public void setZIndex (float zIndex) {
		if (this.zIndex != zIndex) {
			this.zIndex = zIndex;
			markDirty();
		}
	}

	/** @return whether view frustum culling is enabled for this layer */
	public boolean isCullingEnabled () {
		return cullingEnabled;
	}

	/** @param enabled whether to enable view frustum culling for this layer */
	public void setCullingEnabled (boolean enabled) {
		this.cullingEnabled = enabled;
	}

	/** @return whether the layer state has changed and needs re-caching */
	public boolean isDirty () {
		return dirty;
	}

	/** Marks the layer as dirty, indicating it needs to be re-cached. */
	public void markDirty () {
		this.dirty = true;
	}

	/** Clears the dirty flag, indicating the layer has been re-cached. */
	public void clearDirty () {
		this.dirty = false;
	}

	/** @return the target opacity for smooth transitions */
	public float getTargetOpacity () {
		return targetOpacity;
	}

	/** Sets the target opacity and starts a smooth transition.
	 * @param targetOpacity the desired opacity value (0 to 1)
	 * @param durationSeconds the duration of the transition in seconds */
	public void setTargetOpacity (float targetOpacity, float durationSeconds) {
		this.targetOpacity = Math.max(0, Math.min(1, targetOpacity));
		if (durationSeconds <= 0) {
			this.opacity = this.targetOpacity;
			this.transitionSpeed = 0;
		} else {
			this.transitionSpeed = Math.abs(this.targetOpacity - this.opacity) / durationSeconds;
		}
	}

	/** Smoothly transitions the layer's visible state.
	 * @param visible whether the layer should be visible
	 * @param durationSeconds the duration of the fade transition in seconds */
	public void setVisible (boolean visible, float durationSeconds) {
		if (durationSeconds <= 0) {
			this.visible = visible;
			this.opacity = visible ? 1.0f : 0.0f;
			this.targetOpacity = this.opacity;
			this.transitionSpeed = 0;
		} else {
			this.targetOpacity = visible ? 1.0f : 0.0f;
			this.transitionSpeed = Math.abs(this.targetOpacity - this.opacity) / durationSeconds;
			this.visible = true;
		}
	}

	/** Updates the layer's opacity transition.
	 * @param deltaSeconds time elapsed since last update in seconds
	 * @return true if the transition is still in progress */
	public boolean updateTransition (float deltaSeconds) {
		if (transitionSpeed <= 0 || opacity == targetOpacity) {
			opacity = targetOpacity;
			transitionSpeed = 0;
			if (targetOpacity <= 0) {
				visible = false;
			}
			return false;
		}

		float diff = targetOpacity - opacity;
		float step = transitionSpeed * deltaSeconds;

		if (Math.abs(diff) <= step) {
			opacity = targetOpacity;
			transitionSpeed = 0;
			if (targetOpacity <= 0) {
				visible = false;
			}
			return false;
		}

		opacity += Math.signum(diff) * step;
		return true;
	}

	/** @return layer's set of properties */
	public MapProperties getProperties () {
		return properties;
	}

	protected void calculateRenderOffsets () {
		if (parent != null) {
			parent.calculateRenderOffsets();
			renderOffsetX = parent.getRenderOffsetX() + offsetX;
			renderOffsetY = parent.getRenderOffsetY() + offsetY;
		} else {
			renderOffsetX = offsetX;
			renderOffsetY = offsetY;
		}
		renderOffsetDirty = false;
	}
}
