/*******************************************************************************
 * Copyright 2013 See AUTHORS file.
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

package com.badlogic.gdx.maps.tiled.renderers;

import static com.badlogic.gdx.graphics.g2d.Batch.C1;
import static com.badlogic.gdx.graphics.g2d.Batch.C2;
import static com.badlogic.gdx.graphics.g2d.Batch.C3;
import static com.badlogic.gdx.graphics.g2d.Batch.C4;
import static com.badlogic.gdx.graphics.g2d.Batch.U1;
import static com.badlogic.gdx.graphics.g2d.Batch.U2;
import static com.badlogic.gdx.graphics.g2d.Batch.U3;
import static com.badlogic.gdx.graphics.g2d.Batch.U4;
import static com.badlogic.gdx.graphics.g2d.Batch.V1;
import static com.badlogic.gdx.graphics.g2d.Batch.V2;
import static com.badlogic.gdx.graphics.g2d.Batch.V3;
import static com.badlogic.gdx.graphics.g2d.Batch.V4;
import static com.badlogic.gdx.graphics.g2d.Batch.X1;
import static com.badlogic.gdx.graphics.g2d.Batch.X2;
import static com.badlogic.gdx.graphics.g2d.Batch.X3;
import static com.badlogic.gdx.graphics.g2d.Batch.X4;
import static com.badlogic.gdx.graphics.g2d.Batch.Y1;
import static com.badlogic.gdx.graphics.g2d.Batch.Y2;
import static com.badlogic.gdx.graphics.g2d.Batch.Y3;
import static com.badlogic.gdx.graphics.g2d.Batch.Y4;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.MapGroupLayer;
import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapLayers;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapImageLayer;
import com.badlogic.gdx.maps.tiled.TiledMapTile;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;

/** Package-private helper containing stateless rendering logic shared by all TiledMap renderers.
 * This avoids exposing implementation details through the public BatchTiledMapRenderer API.
 * @author libGDX contributors */
final class TiledMapRendererHelper {

	/** Visitor interface for layer traversal. Implementations define what to do with each layer type.
	 * The layer index is the top-level index in the map's layer list, used by cache renderers. */
	interface LayerVisitor {
		/** Called for each visible tile layer.
		 * @param layer The tile layer
		 * @param layerIndex The top-level index of the layer in the map's layer list */
		void visitTileLayer (TiledMapTileLayer layer, int layerIndex);

		/** Called for each visible image layer.
		 * @param layer The image layer
		 * @param layerIndex The top-level index of the layer in the map's layer list */
		void visitImageLayer (TiledMapImageLayer layer, int layerIndex);

		/** Called for each visible object layer (non-tile, non-image layer).
		 * @param layer The object layer
		 * @param layerIndex The top-level index of the layer in the map's layer list */
		void visitObjectLayer (MapLayer layer, int layerIndex);
	}

	static final int NUM_VERTICES = 20;

	private TiledMapRendererHelper () {
	}

	/** Fills the vertices array for a single tile with the given position, texture region, color, flip, and rotation settings.
	 * @param vertices The vertices array to fill (must be at least NUM_VERTICES in length)
	 * @param x The x position to render the tile at
	 * @param y The y position to render the tile at
	 * @param unitScale The unit scale factor
	 * @param tile The tile to render
	 * @param region The texture region of the tile
	 * @param color The color to use for rendering
	 * @param flipX Whether to flip horizontally
	 * @param flipY Whether to flip vertically
	 * @param rotations The rotation value (0, 1, 2, 3 for 0°, 90°, 180°, 270°)
	 * @param uAdjust UV adjustment for U coordinates (e.g. 0.5f / textureWidth for cache rendering)
	 * @param vAdjust UV adjustment for V coordinates (e.g. 0.5f / textureHeight for cache rendering) */
	static void fillTileVertices (float[] vertices, float x, float y, float unitScale, TiledMapTile tile,
		TextureRegion region, float color, boolean flipX, boolean flipY, int rotations, float uAdjust, float vAdjust) {

		float x1 = x + tile.getOffsetX() * unitScale;
		float y1 = y + tile.getOffsetY() * unitScale;
		float x2 = x1 + region.getRegionWidth() * unitScale;
		float y2 = y1 + region.getRegionHeight() * unitScale;

		float u1 = region.getU() + uAdjust;
		float v1 = region.getV2() - vAdjust;
		float u2 = region.getU2() - uAdjust;
		float v2 = region.getV() + vAdjust;

		vertices[X1] = x1;
		vertices[Y1] = y1;
		vertices[C1] = color;
		vertices[U1] = u1;
		vertices[V1] = v1;

		vertices[X2] = x1;
		vertices[Y2] = y2;
		vertices[C2] = color;
		vertices[U2] = u1;
		vertices[V2] = v2;

		vertices[X3] = x2;
		vertices[Y3] = y2;
		vertices[C3] = color;
		vertices[U3] = u2;
		vertices[V3] = v2;

		vertices[X4] = x2;
		vertices[Y4] = y1;
		vertices[C4] = color;
		vertices[U4] = u2;
		vertices[V4] = v1;

		applyFlipAndRotation(vertices, flipX, flipY, rotations);
	}

	/** Fills the vertices array for a single image quad with the given position, texture region, and color.
	 * @param vertices The vertices array to fill (must be at least NUM_VERTICES in length)
	 * @param x1 The left x coordinate
	 * @param y1 The bottom y coordinate
	 * @param x2 The right x coordinate
	 * @param y2 The top y coordinate
	 * @param region The texture region
	 * @param color The color to use for rendering */
	static void fillImageVertices (float[] vertices, float x1, float y1, float x2, float y2, TextureRegion region,
		float color) {

		final float u1 = region.getU();
		final float v1 = region.getV2();
		final float u2 = region.getU2();
		final float v2 = region.getV();

		vertices[X1] = x1;
		vertices[Y1] = y1;
		vertices[C1] = color;
		vertices[U1] = u1;
		vertices[V1] = v1;

		vertices[X2] = x1;
		vertices[Y2] = y2;
		vertices[C2] = color;
		vertices[U2] = u1;
		vertices[V2] = v2;

		vertices[X3] = x2;
		vertices[Y3] = y2;
		vertices[C3] = color;
		vertices[U3] = u2;
		vertices[V3] = v2;

		vertices[X4] = x2;
		vertices[Y4] = y1;
		vertices[C4] = color;
		vertices[U4] = u2;
		vertices[V4] = v1;
	}

	/** Applies horizontal/vertical flip and rotation to the UV coordinates in the vertices array.
	 * @param vertices The vertices array containing UV coordinates
	 * @param flipX Whether to flip horizontally
	 * @param flipY Whether to flip vertically
	 * @param rotations The rotation value (0, 1, 2, 3 for 0°, 90°, 180°, 270°) */
	static void applyFlipAndRotation (float[] vertices, boolean flipX, boolean flipY, int rotations) {
		if (flipX) {
			float temp = vertices[U1];
			vertices[U1] = vertices[U3];
			vertices[U3] = temp;
			temp = vertices[U2];
			vertices[U2] = vertices[U4];
			vertices[U4] = temp;
		}
		if (flipY) {
			float temp = vertices[V1];
			vertices[V1] = vertices[V3];
			vertices[V3] = temp;
			temp = vertices[V2];
			vertices[V2] = vertices[V4];
			vertices[V4] = temp;
		}
		if (rotations != 0) {
			switch (rotations) {
			case TiledMapTileLayer.Cell.ROTATE_90: {
				float tempV = vertices[V1];
				vertices[V1] = vertices[V2];
				vertices[V2] = vertices[V3];
				vertices[V3] = vertices[V4];
				vertices[V4] = tempV;

				float tempU = vertices[U1];
				vertices[U1] = vertices[U2];
				vertices[U2] = vertices[U3];
				vertices[U3] = vertices[U4];
				vertices[U4] = tempU;
				break;
			}
			case TiledMapTileLayer.Cell.ROTATE_180: {
				float tempU = vertices[U1];
				vertices[U1] = vertices[U3];
				vertices[U3] = tempU;
				tempU = vertices[U2];
				vertices[U2] = vertices[U4];
				vertices[U4] = tempU;
				float tempV = vertices[V1];
				vertices[V1] = vertices[V3];
				vertices[V3] = tempV;
				tempV = vertices[V2];
				vertices[V2] = vertices[V4];
				vertices[V4] = tempV;
				break;
			}
			case TiledMapTileLayer.Cell.ROTATE_270: {
				float tempV = vertices[V1];
				vertices[V1] = vertices[V4];
				vertices[V4] = vertices[V3];
				vertices[V3] = vertices[V2];
				vertices[V2] = tempV;

				float tempU = vertices[U1];
				vertices[U1] = vertices[U4];
				vertices[U4] = vertices[U3];
				vertices[U3] = vertices[U2];
				vertices[U2] = tempU;
				break;
			}
			}
		}
	}

	/** Calculates the float color for rendering a tile layer, taking into account the layer's tint color and opacity,
	 * then multiplying it against the batchColor.
	 * @param layer The tile layer to render.
	 * @param batchColor The current color of the batch or WHITE for cache rendering.
	 * @return The float color value to use for rendering. */
	static float getTileLayerColor (TiledMapTileLayer layer, Color batchColor) {
		return Color.toFloatBits(batchColor.r * layer.getCombinedTintColor().r,
			batchColor.g * layer.getCombinedTintColor().g, batchColor.b * layer.getCombinedTintColor().b,
			batchColor.a * layer.getCombinedTintColor().a * layer.getOpacity());
	}

	/** Calculates the float color for rendering an image layer, taking into account the layer's tint color, opacity,
	 * and whether the image format supports transparency, then multiplying it against the batchColor.
	 * @param layer The layer to render.
	 * @param batchColor The current color of the batch or WHITE for cache rendering.
	 * @return The float color value to use for rendering. */
	static float getImageLayerColor (TiledMapImageLayer layer, Color batchColor) {
		final Color combinedTint = layer.getCombinedTintColor();
		boolean supportsTransparency = layer.supportsTransparency();

		float alphaMultiplier = supportsTransparency ? 1f : combinedTint.a;
		float opacityMultiplier = supportsTransparency ? combinedTint.a : 1f;

		return Color.toFloatBits(batchColor.r * (combinedTint.r * alphaMultiplier),
			batchColor.g * (combinedTint.g * alphaMultiplier),
			batchColor.b * (combinedTint.b * alphaMultiplier),
			batchColor.a * (layer.getOpacity() * opacityMultiplier));
	}

	/** Calculates the repeated coordinates for image layer rendering.
	 * @param baseX1 Original left x coordinate
	 * @param baseY1 Original bottom y coordinate
	 * @param baseX2 Original right x coordinate
	 * @param baseY2 Original top y coordinate
	 * @param imageWidth Width of the image
	 * @param imageHeight Height of the image
	 * @param repeatX Whether repeating on X axis
	 * @param repeatY Whether repeating on Y axis
	 * @param startX Starting X position for repetition
	 * @param startY Starting Y position for repetition
	 * @param i Repetition index on X axis
	 * @param j Repetition index on Y axis
	 * @return A 4-element array containing [rx1, ry1, rx2, ry2] */
	static float[] calculateRepeatedImageCoords (float baseX1, float baseY1, float baseX2, float baseY2,
		float imageWidth, float imageHeight, boolean repeatX, boolean repeatY,
		float startX, float startY, int i, int j) {

		float rx1 = baseX1;
		float ry1 = baseY1;
		float rx2 = baseX2;
		float ry2 = baseY2;

		if (repeatX) {
			rx1 = startX + ((i - 2) * imageWidth) + (baseX1 % imageWidth);
			rx2 = rx1 + imageWidth;
		}

		if (repeatY) {
			ry1 = startY + ((j - 2) * imageHeight) + (baseY1 % imageHeight);
			ry2 = ry1 + imageHeight;
		}

		return new float[] {rx1, ry1, rx2, ry2};
	}

	/** Calculates the number of times to repeat an image across X and Y axes, + 4 for padding to avoid pop in/out.
	 * @param viewWidth Width of the view bounds (viewBounds for batch, cacheBounds for cache)
	 * @param viewHeight Height of the view bounds
	 * @param imageWidth Width of the image
	 * @param imageHeight Height of the image
	 * @param repeatX Whether repeating on X axis
	 * @param repeatY Whether repeating on Y axis
	 * @return A 2-element array containing [repeatX, repeatY] */
	static int[] calculateRepeatCounts (float viewWidth, float viewHeight, float imageWidth, float imageHeight,
		boolean repeatX, boolean repeatY) {

		int countX = repeatX ? (int)Math.ceil((viewWidth / imageWidth) + 4) : 0;
		int countY = repeatY ? (int)Math.ceil((viewHeight / imageHeight) + 4) : 0;
		return new int[] {countX, countY};
	}

	/** Calculates the starting position for repeating image alignment.
	 * @param viewX X position of the view bounds
	 * @param viewY Y position of the view bounds
	 * @param imageWidth Width of the image
	 * @param imageHeight Height of the image
	 * @return A 2-element array containing [startX, startY] */
	static float[] calculateRepeatStart (float viewX, float viewY, float imageWidth, float imageHeight) {
		float startX = viewX - (viewX % imageWidth);
		float startY = viewY - (viewY % imageHeight);
		return new float[] {startX, startY};
	}

	/** Traverses all layers in the map, checking visibility and dispatching to the visitor.
	 * Handles MapGroupLayer by first rendering group's own objects then recursing children.
	 * Each top-level layer's index is passed to the visitor.
	 * @param map The tiled map containing the layers
	 * @param visitor The visitor to dispatch to for each visible layer */
	static void visitLayers (TiledMap map, LayerVisitor visitor) {
		MapLayers layers = map.getLayers();
		for (int i = 0, n = layers.getCount(); i < n; i++) {
			MapLayer layer = layers.get(i);
			visitLayerWithGroupObjects(layer, i, visitor);
		}
	}

	/** Traverses specific layers by index, checking visibility and dispatching to the visitor.
	 * Handles MapGroupLayer by first rendering group's own objects then recursing children.
	 * Each layer's original index is passed to the visitor.
	 * @param map The tiled map containing the layers
	 * @param layerIndices The indices of the layers to traverse
	 * @param visitor The visitor to dispatch to for each visible layer */
	static void visitLayers (TiledMap map, int[] layerIndices, LayerVisitor visitor) {
		MapLayers layers = map.getLayers();
		for (int layerIdx : layerIndices) {
			MapLayer layer = layers.get(layerIdx);
			visitLayerWithGroupObjects(layer, layerIdx, visitor);
		}
	}

	/** Traverses all top-level layers for cache building, in order, ensuring cache id matches layer index.
	 * For tile/image layers, the corresponding visit method is called. For other layer types,
	 * visitObjectLayer is called (usually an empty placeholder to maintain cache id alignment).
	 * Does NOT check visibility - caching is done for all layers, visibility is checked at draw time.
	 * @param map The tiled map containing the layers
	 * @param visitor The visitor to dispatch to for each layer */
	static void visitLayersForCacheBuild (TiledMap map, LayerVisitor visitor) {
		MapLayers layers = map.getLayers();
		for (int i = 0, n = layers.getCount(); i < n; i++) {
			MapLayer layer = layers.get(i);
			if (layer instanceof TiledMapTileLayer) {
				visitor.visitTileLayer((TiledMapTileLayer)layer, i);
			} else if (layer instanceof TiledMapImageLayer) {
				visitor.visitImageLayer((TiledMapImageLayer)layer, i);
			} else {
				visitor.visitObjectLayer(layer, i);
			}
		}
	}

	/** Traverses layers for cache drawing and object rendering (used by OrthoCached).
	 * For each visible layer, dispatches to the visitor. Group layers first render their own objects
	 * then recurse into children, ensuring the group's own objects are not lost.
	 * @param map The tiled map containing the layers
	 * @param visitor The visitor to dispatch to for each visible layer */
	static void visitLayersForCacheDraw (TiledMap map, LayerVisitor visitor) {
		MapLayers layers = map.getLayers();
		for (int i = 0, n = layers.getCount(); i < n; i++) {
			MapLayer layer = layers.get(i);
			if (!layer.isVisible()) continue;
			visitLayerWithGroupObjects(layer, i, visitor);
		}
	}

	/** Traverses specific layers for cache drawing and object rendering (used by OrthoCached).
	 * Group layers first render their own objects then recurse into children.
	 * @param map The tiled map containing the layers
	 * @param layerIndices The indices of the layers to traverse
	 * @param visitor The visitor to dispatch to for each visible layer */
	static void visitLayersForCacheDraw (TiledMap map, int[] layerIndices, LayerVisitor visitor) {
		MapLayers layers = map.getLayers();
		for (int layerIdx : layerIndices) {
			MapLayer layer = layers.get(layerIdx);
			if (!layer.isVisible()) continue;
			visitLayerWithGroupObjects(layer, layerIdx, visitor);
		}
	}

	/** Visits a layer and ensures GroupLayer's own objects are rendered before children.
	 * For GroupLayers: first visitObjectLayer (group's own objects) → then recurse children.
	 * For other layers: normal type dispatch.
	 * @param layer The layer to visit
	 * @param layerIndex The top-level index of the layer
	 * @param visitor The visitor to dispatch to */
	private static void visitLayerWithGroupObjects (MapLayer layer, int layerIndex, LayerVisitor visitor) {
		if (!layer.isVisible()) return;
		if (layer instanceof MapGroupLayer) {
			visitor.visitObjectLayer(layer, layerIndex);
			MapLayers childLayers = ((MapGroupLayer)layer).getLayers();
			for (int i = 0; i < childLayers.size(); i++) {
				MapLayer childLayer = childLayers.get(i);
				visitLayerWithGroupObjects(childLayer, layerIndex, visitor);
			}
		} else if (layer instanceof TiledMapTileLayer) {
			visitor.visitTileLayer((TiledMapTileLayer)layer, layerIndex);
		} else if (layer instanceof TiledMapImageLayer) {
			visitor.visitImageLayer((TiledMapImageLayer)layer, layerIndex);
		} else {
			visitor.visitObjectLayer(layer, layerIndex);
		}
	}

}
