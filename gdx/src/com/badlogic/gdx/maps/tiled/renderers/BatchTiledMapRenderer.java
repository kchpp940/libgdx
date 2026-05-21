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

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.OrthographicCamera;
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.maps.MapGroupLayer;
import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapLayers;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.tiled.*;
import com.badlogic.gdx.maps.tiled.tiles.AnimatedTiledMapTile;
import com.badlogic.gdx.math.Matrix4;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.utils.Disposable;

public abstract class BatchTiledMapRenderer implements TiledMapRenderer, Disposable {
	static protected final int NUM_VERTICES = TiledMapRendererHelper.NUM_VERTICES;

	protected TiledMap map;

	protected float unitScale;

	protected Batch batch;

	protected Rectangle viewBounds;
	protected Rectangle imageBounds = new Rectangle();
	protected Rectangle repeatedImageBounds = new Rectangle();

	protected boolean ownsBatch;

	protected float vertices[] = new float[NUM_VERTICES];

	public TiledMap getMap () {
		return map;
	}

	public void setMap (TiledMap map) {
		this.map = map;
	}

	public float getUnitScale () {
		return unitScale;
	}

	public Batch getBatch () {
		return batch;
	}

	public Rectangle getViewBounds () {
		return viewBounds;
	}

	public BatchTiledMapRenderer (TiledMap map) {
		this(map, 1.0f);
	}

	public BatchTiledMapRenderer (TiledMap map, float unitScale) {
		this.map = map;
		this.unitScale = unitScale;
		this.viewBounds = new Rectangle();
		this.batch = new SpriteBatch();
		this.ownsBatch = true;
	}

	public BatchTiledMapRenderer (TiledMap map, Batch batch) {
		this(map, 1.0f, batch);
	}

	public BatchTiledMapRenderer (TiledMap map, float unitScale, Batch batch) {
		this.map = map;
		this.unitScale = unitScale;
		this.viewBounds = new Rectangle();
		this.batch = batch;
		this.ownsBatch = false;
	}

	@Override
	public void setView (OrthographicCamera camera) {
		batch.setProjectionMatrix(camera.combined);
		float width = camera.viewportWidth * camera.zoom;
		float height = camera.viewportHeight * camera.zoom;
		float w = width * Math.abs(camera.up.y) + height * Math.abs(camera.up.x);
		float h = height * Math.abs(camera.up.y) + width * Math.abs(camera.up.x);
		viewBounds.set(camera.position.x - w / 2, camera.position.y - h / 2, w, h);
	}

	@Override
	public void setView (Matrix4 projection, float x, float y, float width, float height) {
		batch.setProjectionMatrix(projection);
		viewBounds.set(x, y, width, height);
	}

	@Override
	public void render () {
		beginRender();
		TiledMapRendererHelper.visitLayers(map, renderVisitor);
		endRender();
	}

	@Override
	public void render (int[] layers) {
		beginRender();
		TiledMapRendererHelper.visitLayers(map, layers, renderVisitor);
		endRender();
	}

	/** Visitor for Batch rendering: dispatches to the appropriate render method for each layer type. */
	private final TiledMapRendererHelper.LayerVisitor renderVisitor = new TiledMapRendererHelper.LayerVisitor() {
		@Override
		public void visitTileLayer (TiledMapTileLayer layer, int layerIndex) {
			renderTileLayer(layer);
		}

		@Override
		public void visitImageLayer (TiledMapImageLayer layer, int layerIndex) {
			renderImageLayer(layer);
		}

		@Override
		public void visitObjectLayer (MapLayer layer, int layerIndex) {
			renderObjects(layer);
		}
	};

	public void renderMapLayer (MapLayer layer) {
		if (!layer.isVisible()) return;
		if (layer instanceof MapGroupLayer) {
			MapLayers childLayers = ((MapGroupLayer)layer).getLayers();
			for (int i = 0; i < childLayers.size(); i++) {
				MapLayer childLayer = childLayers.get(i);
				if (!childLayer.isVisible()) continue;
				renderMapLayer(childLayer);
			}
		} else {
			if (layer instanceof TiledMapTileLayer) {
				renderTileLayer((TiledMapTileLayer)layer);
			} else if (layer instanceof TiledMapImageLayer) {
				renderImageLayer((TiledMapImageLayer)layer);
			} else {
				renderObjects(layer);
			}
		}
	}

	@Override
	public void renderObjects (MapLayer layer) {
		for (MapObject object : layer.getObjects()) {
			renderObject(object);
		}
	}

	@Override
	public void renderObject (MapObject object) {

	}

	/** Calculates the float color for rendering a tile layer, taking into account the layer's tint color and opacity.
	 * @param layer The tile layer to render.
	 * @param batchColor The current color of the batch.
	 * @return The float color value to use for rendering. */
	protected float getTileLayerColor (TiledMapTileLayer layer, Color batchColor) {
		return TiledMapRendererHelper.getTileLayerColor(layer, batchColor);
	}

	/** Calculates the float color for rendering an image layer, taking into account the layer's tint color and opacity.
	 * @param layer The image layer to render.
	 * @param batchColor The current color of the batch.
	 * @return The float color value to use for rendering. */
	protected float getImageLayerColor (TiledMapImageLayer layer, Color batchColor) {
		return TiledMapRendererHelper.getImageLayerColor(layer, batchColor);
	}

	/** Called before the rendering of all layers starts. */
	protected void beginRender () {
		AnimatedTiledMapTile.updateAnimationBaseTime();
		batch.begin();
	}

	/** Called after the rendering of all layers ended. */
	protected void endRender () {
		batch.end();
	}

	/** Renders a single tile cell. Handles vertex assembly, texture coordinate flipping and rotations.
	 * @param cell The tile cell to render
	 * @param x The x position to render the tile at
	 * @param y The y position to render the tile at
	 * @param color The color to use for rendering
	 * @return true if the cell was rendered, false otherwise */
	protected boolean renderCell (TiledMapTileLayer.Cell cell, float x, float y, float color) {
		if (cell == null) return false;
		final TiledMapTile tile = cell.getTile();
		if (tile == null) return false;

		final boolean flipX = cell.getFlipHorizontally();
		final boolean flipY = cell.getFlipVertically();
		final int rotations = cell.getRotation();

		TextureRegion region = tile.getTextureRegion();

		TiledMapRendererHelper.fillTileVertices(vertices, x, y, unitScale, tile, region, color, flipX, flipY, rotations, 0, 0);
		batch.draw(region.getTexture(), vertices, 0, NUM_VERTICES);
		return true;
	}

	/** Renders an image layer at the given coordinates. Handles repeating, visibility checks, and vertex assembly.
	 * Subclasses should calculate the appropriate x1, y1, x2, y2 coordinates for their projection type and then
	 * call this method to handle the actual rendering.
	 * @param layer The image layer to render
	 * @param x1 The left x coordinate
	 * @param y1 The bottom y coordinate
	 * @param x2 The right x coordinate
	 * @param y2 The top y coordinate */
	protected void renderImageLayerAt (TiledMapImageLayer layer, float x1, float y1, float x2, float y2) {
		final Color batchColor = batch.getColor();
		final float color = TiledMapRendererHelper.getImageLayerColor(layer, batchColor);
		final float[] vertices = this.vertices;

		TextureRegion region = layer.getTextureRegion();
		if (region == null) {
			return;
		}

		imageBounds.set(x1, y1, x2 - x1, y2 - y1);

		if (!layer.isRepeatX() && !layer.isRepeatY()) {
			if (viewBounds.contains(imageBounds) || viewBounds.overlaps(imageBounds)) {
				TiledMapRendererHelper.fillImageVertices(vertices, x1, y1, x2, y2, region, color);
				batch.draw(region.getTexture(), vertices, 0, NUM_VERTICES);
			}
		} else {
			final float imageWidth = imageBounds.width;
			final float imageHeight = imageBounds.height;

			int[] repeatCounts = TiledMapRendererHelper.calculateRepeatCounts(
				viewBounds.width, viewBounds.height, imageWidth, imageHeight,
				layer.isRepeatX(), layer.isRepeatY());
			int repeatX = repeatCounts[0];
			int repeatY = repeatCounts[1];

			float[] repeatStart = TiledMapRendererHelper.calculateRepeatStart(
				viewBounds.x, viewBounds.y, imageWidth, imageHeight);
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

					repeatedImageBounds.set(rx1, ry1, rx2 - rx1, ry2 - ry1);

					if (viewBounds.contains(repeatedImageBounds) || viewBounds.overlaps(repeatedImageBounds)) {
						TiledMapRendererHelper.fillImageVertices(vertices, rx1, ry1, rx2, ry2, region, color);
						batch.draw(region.getTexture(), vertices, 0, NUM_VERTICES);
					}
				}
			}
		}
	}

	@Override
	public void renderImageLayer (TiledMapImageLayer layer) {
		final float x = layer.getX();
		final float y = layer.getY();
		final float x1 = x * unitScale - viewBounds.x * (layer.getParallaxX() - 1);
		final float y1 = y * unitScale - viewBounds.y * (layer.getParallaxY() - 1);
		final float x2 = x1 + layer.getTextureRegion().getRegionWidth() * unitScale;
		final float y2 = y1 + layer.getTextureRegion().getRegionHeight() * unitScale;
		renderImageLayerAt(layer, x1, y1, x2, y2);
	}

	@Override
	public void dispose () {
		if (ownsBatch) {
			batch.dispose();
		}
	}

}
