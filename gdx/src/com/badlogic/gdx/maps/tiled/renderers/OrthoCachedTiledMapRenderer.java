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

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteCache;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapLayers;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapImageLayer;
import com.badlogic.gdx.maps.tiled.TiledMapRenderer;
import com.badlogic.gdx.maps.tiled.TiledMapTile;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.IdentityMap;

/** Renders ortho tiles by caching geometry on the GPU. How much is cached is controlled by {@link #setOverCache(float)}. When the
 * view reaches the edge of the cached tiles, the cache is rebuilt at the new view position.
 * <p>
 * This class may have poor performance when tiles are often changed dynamically, since the cache must be rebuilt after each
 * change.
 * @author Justin Shapcott
 * @author Nathan Sweet */
public class OrthoCachedTiledMapRenderer implements TiledMapRenderer, Disposable {
	static private final float tolerance = 0.00001f;
	static protected final int NUM_VERTICES = TiledMapRendererHelper.NUM_VERTICES;

	protected final TiledMap map;
	protected final SpriteCache spriteCache;

	protected final float[] vertices = new float[20];
	protected boolean blending;

	protected float unitScale;
	protected final Rectangle viewBounds = new Rectangle();
	protected final Rectangle cacheBounds = new Rectangle();

	protected float overCache = 0.50f;
	protected float maxTileWidth, maxTileHeight;
	protected boolean cached;
	protected int count;
	protected boolean canCacheMoreN, canCacheMoreE, canCacheMoreW, canCacheMoreS;

	/** Explicit mapping from MapLayer to SpriteCache cacheId. Built during buildCache()
	 * and used consistently by both render() and render(int[]). */
	protected final IdentityMap<MapLayer, Integer> layerToCacheId = new IdentityMap<>();

	/** Counter for allocating sequential cacheIds during buildCache(). */
	protected int nextCacheId;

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
		) cached = false;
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
		) cached = false;
	}

	@Override
	public void render () {
		if (!cached) {
			buildCache();
		}
		drawCacheAndObjects();
	}

	@Override
	public void render (int[] layers) {
		if (!cached) {
			buildCache();
		}
		drawCacheAndObjects(layers);
	}

	/** Builds the sprite cache for all layers.
	 * Creates explicit mapping from MapLayer → cacheId, used consistently by both render() and render(int[]).
	 * Every layer (including invisible and object layers) gets a cache slot for consistent ordering. */
	private void buildCache () {
		cached = true;
		count = 0;
		spriteCache.clear();
		layerToCacheId.clear();
		nextCacheId = 0;

		final float extraWidth = viewBounds.width * overCache;
		final float extraHeight = viewBounds.height * overCache;
		cacheBounds.x = viewBounds.x - extraWidth;
		cacheBounds.y = viewBounds.y - extraHeight;
		cacheBounds.width = viewBounds.width + extraWidth * 2;
		cacheBounds.height = viewBounds.height + extraHeight * 2;

		TiledMapRendererHelper.visitLayersForCacheBuild(map, cacheBuildVisitor);
	}

	/** Visitor for cache building: begins/ends cache for EVERY layer and records explicit cacheId mapping.
	 * Tile/image layers have content rendered, other layers create an empty cache slot.
	 * Cache ids are allocated sequentially and stored in layerToCacheId map. */
	private final TiledMapRendererHelper.LayerVisitor cacheBuildVisitor = new TiledMapRendererHelper.LayerVisitor() {
		@Override
		public void visitTileLayer (TiledMapTileLayer layer, int layerIndex) {
			spriteCache.beginCache();
			renderTileLayer(layer);
			int cacheId = spriteCache.endCache();
			layerToCacheId.put(layer, cacheId);
			nextCacheId++;
		}

		@Override
		public void visitImageLayer (TiledMapImageLayer layer, int layerIndex) {
			spriteCache.beginCache();
			renderImageLayer(layer);
			int cacheId = spriteCache.endCache();
			layerToCacheId.put(layer, cacheId);
			nextCacheId++;
		}

		@Override
		public void visitObjectLayer (MapLayer layer, int layerIndex) {
			spriteCache.beginCache();
			int cacheId = spriteCache.endCache();
			layerToCacheId.put(layer, cacheId);
			nextCacheId++;
		}
	};

	/** Draws the cached layers and renders objects for all visible layers.
	 * Uses explicit layerToCacheId mapping instead of assuming cacheId == layerIndex. */
	private void drawCacheAndObjects () {
		if (blending) {
			Gdx.gl.glEnable(GL20.GL_BLEND);
			Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		}
		spriteCache.begin();
		TiledMapRendererHelper.visitLayersForCacheDraw(map, cacheDrawVisitor);
		spriteCache.end();
		if (blending) Gdx.gl.glDisable(GL20.GL_BLEND);
	}

	/** Draws the cached layers and renders objects for specific visible layers.
	 * Uses explicit layerToCacheId mapping instead of assuming cacheId == layerIndex. */
	private void drawCacheAndObjects (int[] layers) {
		if (blending) {
			Gdx.gl.glEnable(GL20.GL_BLEND);
			Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		}
		spriteCache.begin();
		TiledMapRendererHelper.visitLayersForCacheDraw(map, layers, cacheDrawVisitor);
		spriteCache.end();
		if (blending) Gdx.gl.glDisable(GL20.GL_BLEND);
	}

	/** Draws cached content for a layer using the explicit layerToCacheId mapping.
	 * Safely handles layers not in the cache. */
	private void drawCacheForLayer (MapLayer layer) {
		Integer cacheId = layerToCacheId.get(layer);
		if (cacheId != null) {
			spriteCache.draw(cacheId);
		}
	}

	/** Visitor for cache drawing: draws cached content via explicit layerToCacheId mapping.
	 * Does NOT use layerIndex parameter - uses the layer object itself as key for cache lookup. */
	private final TiledMapRendererHelper.LayerVisitor cacheDrawVisitor = new TiledMapRendererHelper.LayerVisitor() {
		@Override
		public void visitTileLayer (TiledMapTileLayer layer, int layerIndex) {
			drawCacheForLayer(layer);
			renderObjects(layer);
		}

		@Override
		public void visitImageLayer (TiledMapImageLayer layer, int layerIndex) {
			drawCacheForLayer(layer);
			renderObjects(layer);
		}

		@Override
		public void visitObjectLayer (MapLayer layer, int layerIndex) {
			drawCacheForLayer(layer);
			renderObjects(layer);
		}
	};

	@Override
	public void renderObjects (MapLayer layer) {
		for (MapObject object : layer.getObjects()) {
			renderObject(object);
		}
	}

	@Override
	public void renderObject (MapObject object) {
	}

	@Override
	public void renderTileLayer (TiledMapTileLayer layer) {
		final Color batchColor = Color.WHITE;
		final float color = TiledMapRendererHelper.getTileLayerColor(layer, batchColor);

		final int layerWidth = layer.getWidth();
		final int layerHeight = layer.getHeight();

		final float layerTileWidth = layer.getTileWidth() * unitScale;
		final float layerTileHeight = layer.getTileHeight() * unitScale;

		final float layerOffsetX = layer.getRenderOffsetX() * unitScale - viewBounds.x * (layer.getParallaxX() - 1);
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

				final float x = col * layerTileWidth + layerOffsetX;
				final float y = row * layerTileHeight + layerOffsetY;

				final float adjustX = 0.5f / texture.getWidth();
				final float adjustY = 0.5f / texture.getHeight();

				TiledMapRendererHelper.fillTileVertices(vertices, x, y, unitScale, tile, region, color, flipX, flipY, rotations,
					adjustX, adjustY);
				spriteCache.add(texture, vertices, 0, NUM_VERTICES);
			}
		}
	}

	protected Rectangle imageBounds = new Rectangle();

	@Override
	public void renderImageLayer (TiledMapImageLayer layer) {
		final Color batchColor = Color.WHITE;
		final float color = TiledMapRendererHelper.getImageLayerColor(layer, batchColor);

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
			TiledMapRendererHelper.fillImageVertices(vertices, x1, y1, x2, y2, region, color);
			spriteCache.add(region.getTexture(), vertices, 0, NUM_VERTICES);
		} else {
			final float imageWidth = imageBounds.width;
			final float imageHeight = imageBounds.height;

			int[] repeatCounts = TiledMapRendererHelper.calculateRepeatCounts(
				cacheBounds.width, cacheBounds.height, imageWidth, imageHeight,
				layer.isRepeatX(), layer.isRepeatY());
			int repeatX = repeatCounts[0];
			int repeatY = repeatCounts[1];

			float[] repeatStart = TiledMapRendererHelper.calculateRepeatStart(
				cacheBounds.x, cacheBounds.y, imageWidth, imageHeight);
			float startX = repeatStart[0];
			float startY = repeatStart[1];

			for (int i = 0; i <= repeatX; i++) {
				for (int j = 0; j <= repeatY; j++) {
					float[] coords = TiledMapRendererHelper.calculateRepeatedImageCoords(
						x1, y1, x2, y2, imageWidth, imageHeight,
						layer.isRepeatX(), layer.isRepeatY(),
						startX, startY, i, j);
					float rx1 = coords[0];
					float ry1 = coords[1];
					float rx2 = coords[2];
					float ry2 = coords[3];

					TiledMapRendererHelper.fillImageVertices(vertices, rx1, ry1, rx2, ry2, region, color);
					spriteCache.add(region.getTexture(), vertices, 0, NUM_VERTICES);
				}
			}
		}
	}

	/** Causes the cache to be rebuilt the next time it is rendered. */
	public void invalidateCache () {
		cached = false;
	}

	/** Returns true if tiles are currently cached. */
	public boolean isCached () {
		return cached;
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
