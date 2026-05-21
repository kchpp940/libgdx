/*******************************************************************************
 * Copyright 2014 See AUTHORS file.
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

import static com.badlogic.gdx.graphics.g2d.Batch.*;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteCache;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.MapGroupLayer;
import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapLayers;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapImageLayer;
import com.badlogic.gdx.maps.tiled.TiledMapRenderer;
import com.badlogic.gdx.maps.tiled.TiledMapTile;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer.Cell;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.IdentityMap;

/** Renders ortho tiles by caching geometry on the GPU. How much is cached is controlled by {@link #setOverCache(float)}. When the
 * view reaches the edge of the cached tiles, the cache is rebuilt at the new view position.
 * <p>
 * This class supports dynamic layer properties (opacity, z-index, visibility) with per-layer cache invalidation. Only layers with
 * changed state are re-cached, not the entire map. Group layers are automatically flattened.
 * @author Justin Shapcott
 * @author Nathan Sweet */
public class OrthoCachedTiledMapRenderer implements TiledMapRenderer, Disposable {
	static private final float tolerance = 0.00001f;
	static protected final int NUM_VERTICES = 20;

	protected final TiledMap map;
	protected final SpriteCache spriteCache;

	protected final float[] vertices = new float[20];
	protected boolean blending;

	protected float unitScale;
	protected final Rectangle viewBounds = new Rectangle();
	protected final Rectangle cacheBounds = new Rectangle();

	protected float overCache = 0.50f;
	protected float maxTileWidth, maxTileHeight;
	protected boolean viewCached;
	protected int count;
	protected boolean canCacheMoreN, canCacheMoreE, canCacheMoreW, canCacheMoreS;

	protected boolean zIndexSorting = false;

	/** Holds per-layer cache state */
	protected static class LayerCacheEntry {
		int cacheId = -1;
		boolean needsRebuild = true;
		final MapLayer layer;

		LayerCacheEntry (MapLayer layer) {
			this.layer = layer;
		}
	}

	/** Flattened list of all layers (including children from group layers) in natural order */
	protected final Array<MapLayer> flattenedLayers = new Array<MapLayer>();
	/** Maps layer identity to its cache entry for O(1) lookup */
	protected final IdentityMap<MapLayer, LayerCacheEntry> layerCacheMap = new IdentityMap<MapLayer, LayerCacheEntry>();
	/** Layers sorted by z-index (lazy initialized, rebuilt when z-index changes) */
	protected final Array<MapLayer> sortedLayers = new Array<MapLayer>();
	protected boolean sortedLayersDirty = true;

	/** Creates a renderer with a unit scale of 1 and cache size of 2000. */
	public OrthoCachedTiledMapRenderer (TiledMap map) {
		this(map, 1, 2000);
	}

	/** Creates a renderer with a cache size of 2000. */
	public OrthoCachedTiledMapRenderer (TiledMap map, float unitScale) {
		this(map, unitScale, 2000);
	}

	/** @param cacheSize The maximum number of tiles that can be cached. */
	public OrthoCachedTiledMapRenderer (TiledMap map, float unitScale, int cacheSize) {
		this.map = map;
		this.unitScale = unitScale;
		spriteCache = new SpriteCache(cacheSize, true);
		rebuildLayerList();
	}

	/** Recursively flattens all layers including group layer children and rebuilds cache mappings.
	 * This is called whenever the layer structure changes. */
	protected void rebuildLayerList () {
		flattenedLayers.clear();
		layerCacheMap.clear();
		sortedLayersDirty = true;
		flattenLayers(map.getLayers(), flattenedLayers);
		for (MapLayer layer : flattenedLayers) {
			LayerCacheEntry entry = new LayerCacheEntry(layer);
			layerCacheMap.put(layer, entry);
		}
		invalidateViewCache();
	}

	/** Recursively flattens all layers including group layer children.
	 * @param layers The layers to flatten
	 * @param out The output array to collect flattened layers */
	protected void flattenLayers (Iterable<MapLayer> layers, Array<MapLayer> out) {
		for (MapLayer layer : layers) {
			if (layer instanceof MapGroupLayer) {
				MapGroupLayer group = (MapGroupLayer)layer;
				flattenLayers(group.getLayers(), out);
			} else {
				out.add(layer);
			}
		}
	}

	/** Recursively collects layers from the given original indices, expanding group layers.
	 * @param layerIndices original layer indices from the map
	 * @param out the output array to collect layers */
	protected void collectLayersForIndices (int[] layerIndices, Array<MapLayer> out) {
		MapLayers mapLayers = map.getLayers();
		for (int idx : layerIndices) {
			if (idx >= 0 && idx < mapLayers.getCount()) {
				MapLayer layer = mapLayers.get(idx);
				if (layer instanceof MapGroupLayer) {
					flattenLayers(((MapGroupLayer)layer).getLayers(), out);
				} else {
					out.add(layer);
				}
			}
		}
	}

	/** Returns layers sorted by z-index. Rebuilds the sorted list if dirty.
	 * @return array of all layers sorted by z-index */
	protected Array<MapLayer> getSortedLayers () {
		if (sortedLayersDirty) {
			sortedLayers.clear();
			sortedLayers.addAll(flattenedLayers);
			sortedLayers.sort(new java.util.Comparator<MapLayer>() {
				@Override
				public int compare (MapLayer a, MapLayer b) {
					return Float.compare(a.getZIndex(), b.getZIndex());
				}
			});
			sortedLayersDirty = false;
		}
		return sortedLayers;
	}

	/** Checks all layers for dirty state and marks them for rebuild.
	 * @return true if any layer needs rebuilding */
	protected boolean checkLayersDirty () {
		boolean anyDirty = false;
		for (LayerCacheEntry entry : layerCacheMap.values()) {
			if (entry.layer.isDirty()) {
				entry.needsRebuild = true;
				entry.layer.clearDirty();
				anyDirty = true;
			}
		}
		return anyDirty;
	}

	/** Invalidates the entire view cache, requiring a full rebuild. */
	public void invalidateViewCache () {
		viewCached = false;
		for (LayerCacheEntry entry : layerCacheMap.values()) {
			entry.needsRebuild = true;
		}
	}

	/** Invalidates the cache for a specific layer only.
	 * @param layer the layer to invalidate */
	public void invalidateCache (MapLayer layer) {
		LayerCacheEntry entry = layerCacheMap.get(layer);
		if (entry != null) {
			entry.needsRebuild = true;
		}
	}

	/** Causes all caches to be rebuilt the next time they are rendered. */
	public void invalidateCache () {
		invalidateViewCache();
	}

	@Override
	public void setView (OrthographicCamera camera) {
		spriteCache.setProjectionMatrix(camera.combined);
		float width = camera.viewportWidth * camera.zoom + maxTileWidth * 2 * unitScale;
		float height = camera.viewportHeight * camera.zoom + maxTileHeight * 2 * unitScale;
		viewBounds.set(camera.position.x - width / 2, camera.position.y - height / 2, width, height);

		if ((canCacheMoreW && viewBounds.x < cacheBounds.x - tolerance) || //
			(canCacheMoreS && viewBounds.y < cacheBounds.y - tolerance) || //
			(canCacheMoreE && viewBounds.x + viewBounds.width > cacheBounds.x + cacheBounds.width + tolerance) || //
			(canCacheMoreN && viewBounds.y + viewBounds.height > cacheBounds.y + cacheBounds.height + tolerance) //
		) invalidateViewCache();
	}

	@Override
	public void setView (Matrix4 projection, float x, float y, float width, float height) {
		spriteCache.setProjectionMatrix(projection);
		x -= maxTileWidth * unitScale;
		y -= maxTileHeight * unitScale;
		width += maxTileWidth * 2 * unitScale;
		height += maxTileHeight * 2 * unitScale;
		viewBounds.set(x, y, width, height);

		if ((canCacheMoreW && viewBounds.x < cacheBounds.x - tolerance) || //
			(canCacheMoreS && viewBounds.y < cacheBounds.y - tolerance) || //
			(canCacheMoreE && viewBounds.x + viewBounds.width > cacheBounds.x + cacheBounds.width + tolerance) || //
			(canCacheMoreN && viewBounds.y + viewBounds.height > cacheBounds.y + cacheBounds.height + tolerance) //
		) invalidateViewCache();
	}

	/** @return whether layers are rendered sorted by z-index */
	public boolean isZIndexSorting () {
		return zIndexSorting;
	}

	/** @param zIndexSorting whether to render layers sorted by z-index instead of natural order */
	public void setZIndexSorting (boolean zIndexSorting) {
		this.zIndexSorting = zIndexSorting;
	}

	/** Updates all layer opacity transitions. Should be called once per frame before render().
	 * Any layer with an active transition will be marked dirty for cache rebuild.
	 * @param deltaSeconds time elapsed since last update in seconds */
	public void updateTransitions (float deltaSeconds) {
		for (MapLayer layer : flattenedLayers) {
			if (layer.updateTransition(deltaSeconds)) {
				// Transition still in progress - mark for rebuild
				LayerCacheEntry entry = layerCacheMap.get(layer);
				if (entry != null) {
					entry.needsRebuild = true;
				}
			}
		}
	}

	/** Rebuilds cache entries for dirty layers and the view area if needed. */
	protected void rebuildDirtyCaches () {
		boolean viewNeedsRebuild = !viewCached;
		boolean layersNeedRebuild = checkLayersDirty();

		// If view moved, full rebuild required
		if (viewNeedsRebuild) {
			viewCached = true;
			count = 0;
			spriteCache.clear();

			final float extraWidth = viewBounds.width * overCache;
			final float extraHeight = viewBounds.height * overCache;
			cacheBounds.x = viewBounds.x - extraWidth;
			cacheBounds.y = viewBounds.y - extraHeight;
			cacheBounds.width = viewBounds.width + extraWidth * 2;
			cacheBounds.height = viewBounds.height + extraHeight * 2;

			// Mark all layers for rebuild since view changed
			for (LayerCacheEntry entry : layerCacheMap.values()) {
				entry.needsRebuild = true;
			}
		}

		// Rebuild only dirty layers
		for (MapLayer layer : flattenedLayers) {
			LayerCacheEntry entry = layerCacheMap.get(layer);
			if (entry != null && entry.needsRebuild) {
				spriteCache.beginCache();
				if (layer instanceof TiledMapTileLayer) {
					renderTileLayer((TiledMapTileLayer)layer);
				} else if (layer instanceof TiledMapImageLayer) {
					renderImageLayer((TiledMapImageLayer)layer);
				}
				entry.cacheId = spriteCache.endCache();
				entry.needsRebuild = false;
			}
		}
	}

	@Override
	public void render () {
		// Rebuild any dirty caches first
		rebuildDirtyCaches();

		if (blending) {
			Gdx.gl.glEnable(GL20.GL_BLEND);
			Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		}
		spriteCache.begin();

		// Choose layer order based on z-index sorting flag
		Array<MapLayer> layersToRender = zIndexSorting ? getSortedLayers() : flattenedLayers;

		// Render each visible layer
		for (MapLayer layer : layersToRender) {
			if (!layer.isVisible()) continue;

			LayerCacheEntry entry = layerCacheMap.get(layer);
			if (entry != null && entry.cacheId >= 0) {
				spriteCache.draw(entry.cacheId);
				renderObjects(layer);
			}
		}

		spriteCache.end();
		if (blending) Gdx.gl.glDisable(GL20.GL_BLEND);
	}

	@Override
	public void render (int[] layers) {
		// Rebuild any dirty caches first
		rebuildDirtyCaches();

		if (blending) {
			Gdx.gl.glEnable(GL20.GL_BLEND);
			Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		}
		spriteCache.begin();

		// Collect and optionally sort layers for the given indices
		Array<MapLayer> layersToRender = new Array<MapLayer>();
		collectLayersForIndices(layers, layersToRender);

		if (zIndexSorting) {
			layersToRender.sort(new java.util.Comparator<MapLayer>() {
				@Override
				public int compare (MapLayer a, MapLayer b) {
					return Float.compare(a.getZIndex(), b.getZIndex());
				}
			});
		}

		// Render each visible layer
		for (MapLayer layer : layersToRender) {
			if (!layer.isVisible()) continue;

			LayerCacheEntry entry = layerCacheMap.get(layer);
			if (entry != null && entry.cacheId >= 0) {
				spriteCache.draw(entry.cacheId);
				renderObjects(layer);
			}
		}

		spriteCache.end();
		if (blending) Gdx.gl.glDisable(GL20.GL_BLEND);
	}

	@Override
	public void renderObjects (MapLayer layer) {
		for (MapObject object : layer.getObjects()) {
			if (object.isVisible()) {
				renderObject(object);
			}
		}
	}

	@Override
	public void renderObject (MapObject object) {
	}

	@Override
	public void renderTileLayer (TiledMapTileLayer layer) {

		final float color = Color.toFloatBits(layer.getCombinedTintColor().r, layer.getCombinedTintColor().g,
			layer.getCombinedTintColor().b, layer.getOpacity() * layer.getCombinedTintColor().a);

		final int layerWidth = layer.getWidth();
		final int layerHeight = layer.getHeight();

		final float layerTileWidth = layer.getTileWidth() * unitScale;
		final float layerTileHeight = layer.getTileHeight() * unitScale;

		final float layerOffsetX = layer.getRenderOffsetX() * unitScale - viewBounds.x * (layer.getParallaxX() - 1);
		// offset in tiled is y down, so we flip it
		final float layerOffsetY = -layer.getRenderOffsetY() * unitScale - viewBounds.y * (layer.getParallaxY() - 1);

		final int col1 = Math.max(0, (int)((cacheBounds.x - layerOffsetX) / layerTileWidth));
		final int col2 = Math.min(layerWidth,
			(int)((cacheBounds.x + cacheBounds.width + layerTileWidth - layerOffsetX) / layerTileWidth));

		final int row1 = Math.max(0, (int)((cacheBounds.y - layerOffsetY) / layerTileHeight));
		final int row2 = Math.min(layerHeight,
			(int)((cacheBounds.y + cacheBounds.height + layerTileHeight - layerOffsetY) / layerTileHeight));

		canCacheMoreN = row2 < layerHeight;
		canCacheMoreE = col2 < layerWidth;
		canCacheMoreW = col1 > 0;
		canCacheMoreS = row1 > 0;

		float[] vertices = this.vertices;
		for (int row = row2; row >= row1; row--) {
			for (int col = col1; col < col2; col++) {
				final TiledMapTileLayer.Cell cell = layer.getCell(col, row);
				if (cell == null) continue;

				final TiledMapTile tile = cell.getTile();
				if (tile == null) continue;

				count++;
				final boolean flipX = cell.getFlipHorizontally();
				final boolean flipY = cell.getFlipVertically();
				final int rotations = cell.getRotation();

				final TextureRegion region = tile.getTextureRegion();
				final Texture texture = region.getTexture();

				final float x1 = col * layerTileWidth + tile.getOffsetX() * unitScale + layerOffsetX;
				final float y1 = row * layerTileHeight + tile.getOffsetY() * unitScale + layerOffsetY;
				final float x2 = x1 + region.getRegionWidth() * unitScale;
				final float y2 = y1 + region.getRegionHeight() * unitScale;

				final float adjustX = 0.5f / texture.getWidth();
				final float adjustY = 0.5f / texture.getHeight();
				final float u1 = region.getU() + adjustX;
				final float v1 = region.getV2() - adjustY;
				final float u2 = region.getU2() - adjustX;
				final float v2 = region.getV() + adjustY;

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
					case Cell.ROTATE_90: {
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
					case Cell.ROTATE_180: {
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
					case Cell.ROTATE_270: {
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
				spriteCache.add(texture, vertices, 0, NUM_VERTICES);
			}
		}
	}

	protected Rectangle imageBounds = new Rectangle();

	@Override
	public void renderImageLayer (TiledMapImageLayer layer) {

		final Color combinedTint = layer.getCombinedTintColor();
		// Check if layer supports transparency
		boolean supportsTransparency = layer.supportsTransparency();

		// If the Image Layer supports transparency we do not want to modify the combined tint during rendering
		// and if the Image Layer does not support transparency, we want to multiply the combined tint values, by its alpha
		float alphaMultiplier = supportsTransparency ? 1f : combinedTint.a;
		// Only modify opacity by combinedTint.b if Image Layer supports transparency
		float opacityMultiplier = supportsTransparency ? combinedTint.a : 1f;

		// For image layer rendering multiply all by alpha
		// except for opacity when image layer does not support transparency
		final float color = Color.toFloatBits(combinedTint.r * alphaMultiplier, combinedTint.g * alphaMultiplier,
			combinedTint.b * alphaMultiplier, layer.getOpacity() * opacityMultiplier);

		final float[] vertices = this.vertices;

		TextureRegion region = layer.getTextureRegion();

		if (region == null) {
			return;
		}

		final float x = layer.getX();
		final float y = layer.getY();
		final float x1 = x * unitScale - viewBounds.x * (layer.getParallaxX() - 1);
		final float y1 = y * unitScale - viewBounds.y * (layer.getParallaxY() - 1);
		final float x2 = x1 + region.getRegionWidth() * unitScale;
		final float y2 = y1 + region.getRegionHeight() * unitScale;

		imageBounds.set(x1, y1, x2 - x1, y2 - y1);
		if (!layer.isRepeatX() && !layer.isRepeatY()) {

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

			spriteCache.add(region.getTexture(), vertices, 0, NUM_VERTICES);

		} else {

			// Determine number of times to repeat image across X and Y, + 4 for padding to avoid pop in/out
			int repeatX = layer.isRepeatX() ? (int)Math.ceil((cacheBounds.width / imageBounds.width) + 4) : 0;
			int repeatY = layer.isRepeatY() ? (int)Math.ceil((cacheBounds.height / imageBounds.height) + 4) : 0;

			// Calculate the offset of the first image to align with the camera
			float startX = cacheBounds.x;
			float startY = cacheBounds.y;
			startX = startX - (startX % imageBounds.width);
			startY = startY - (startY % imageBounds.height);

			for (int i = 0; i <= repeatX; i++) {
				for (int j = 0; j <= repeatY; j++) {
					float rx1 = x1;
					float ry1 = y1;
					float rx2 = x2;
					float ry2 = y2;

					// Use (i -2)/(j-2) to begin placing our repeating images outside the camera.
					// In case the image is offset, we must negate this using + (x1% imageBounds.width)
					// It's a way to get the remainder of how many images would fit between its starting position and 0
					if (layer.isRepeatX()) {
						rx1 = startX + ((i - 2) * imageBounds.width) + (x1 % imageBounds.width);
						rx2 = rx1 + imageBounds.width;
					}

					if (layer.isRepeatY()) {
						ry1 = startY + ((j - 2) * imageBounds.height) + (y1 % imageBounds.height);
						ry2 = ry1 + imageBounds.height;
					}

					final float ru1 = region.getU();
					final float rv1 = region.getV2();
					final float ru2 = region.getU2();
					final float rv2 = region.getV();

					vertices[X1] = rx1;
					vertices[Y1] = ry1;
					vertices[C1] = color;
					vertices[U1] = ru1;
					vertices[V1] = rv1;

					vertices[X2] = rx1;
					vertices[Y2] = ry2;
					vertices[C2] = color;
					vertices[U2] = ru1;
					vertices[V2] = rv2;

					vertices[X3] = rx2;
					vertices[Y3] = ry2;
					vertices[C3] = color;
					vertices[U3] = ru2;
					vertices[V3] = rv2;

					vertices[X4] = rx2;
					vertices[Y4] = ry1;
					vertices[C4] = color;
					vertices[U4] = ru2;
					vertices[V4] = rv1;

					spriteCache.add(region.getTexture(), vertices, 0, NUM_VERTICES);
				}
			}
		}
	}

	/** Returns true if tiles are currently cached. */
	public boolean isCached () {
		return viewCached;
	}

	/** Sets the percentage of the view that is cached in each direction. Default is 0.5.
	 * <p>
	 * Eg, 0.75 will cache 75% of the width of the view to the left and right of the view, and 75% of the height of the view above
	 * and below the view. */
	public void setOverCache (float overCache) {
		this.overCache = overCache;
	}

	/** Expands the view size in each direction, ensuring that tiles of this size or smaller are never culled from the visible
	 * portion of the view. Default is 0,0.
	 * <p>
	 * The amount of tiles cached is computed using <code>(view size + max tile size) * overCache</code>, meaning the max tile size
	 * increases the amount cached and possibly {@link #setOverCache(float)} can be reduced.
	 * <p>
	 * If the view size and {@link #setOverCache(float)} are configured so the size of the cached tiles is always larger than the
	 * largest tile size, this setting is not needed. */
	public void setMaxTileSize (float maxPixelWidth, float maxPixelHeight) {
		this.maxTileWidth = maxPixelWidth;
		this.maxTileHeight = maxPixelHeight;
	}

	public void setBlending (boolean blending) {
		this.blending = blending;
	}

	public SpriteCache getSpriteCache () {
		return spriteCache;
	}

	@Override
	public void dispose () {
		spriteCache.dispose();
	}
}
