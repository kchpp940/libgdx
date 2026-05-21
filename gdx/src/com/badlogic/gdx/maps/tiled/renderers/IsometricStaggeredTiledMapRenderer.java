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
import com.badlogic.gdx.graphics.g2d.Batch;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.maps.tiled.TiledMapImageLayer;
import com.badlogic.gdx.maps.tiled.TiledMapTileLayer;

public class IsometricStaggeredTiledMapRenderer extends BatchTiledMapRenderer {

	public IsometricStaggeredTiledMapRenderer (TiledMap map) {
		super(map);
	}

	public IsometricStaggeredTiledMapRenderer (TiledMap map, Batch batch) {
		super(map, batch);
	}

	public IsometricStaggeredTiledMapRenderer (TiledMap map, float unitScale) {
		super(map, unitScale);
	}

	public IsometricStaggeredTiledMapRenderer (TiledMap map, float unitScale, Batch batch) {
		super(map, unitScale, batch);
	}

	@Override
	public void renderTileLayer (TiledMapTileLayer layer) {
		final Color batchColor = batch.getColor();
		final float color = getTileLayerColor(layer, batchColor);

		final int layerWidth = layer.getWidth();
		final int layerHeight = layer.getHeight();

		final float layerOffsetX = layer.getRenderOffsetX() * unitScale - viewBounds.x * (layer.getParallaxX() - 1);
		final float layerOffsetY = -layer.getRenderOffsetY() * unitScale - viewBounds.y * (layer.getParallaxY() - 1);

		final float layerTileWidth = layer.getTileWidth() * unitScale;
		final float layerTileHeight = layer.getTileHeight() * unitScale;

		final float layerTileWidth50 = layerTileWidth * 0.50f;
		final float layerTileHeight50 = layerTileHeight * 0.50f;

		final int minX = Math.max(0, (int)(((viewBounds.x - layerTileWidth50 - layerOffsetX) / layerTileWidth)));
		final int maxX = Math.min(layerWidth,
			(int)((viewBounds.x + viewBounds.width + layerTileWidth + layerTileWidth50 - layerOffsetX) / layerTileWidth));

		final int minY = Math.max(0, (int)(((viewBounds.y - layerTileHeight - layerOffsetY) / layerTileHeight)));
		final int maxY = Math.min(layerHeight,
			(int)((viewBounds.y + viewBounds.height + layerTileHeight - layerOffsetY) / layerTileHeight50));

		for (int y = maxY - 1; y >= minY; y--) {
			float offsetX = (y % 2 == 1) ? layerTileWidth50 : 0;
			for (int x = maxX - 1; x >= minX; x--) {
				float renderX = x * layerTileWidth - offsetX + layerOffsetX;
				float renderY = y * layerTileHeight50 + layerOffsetY;
				renderCell(layer.getCell(x, y), renderX, renderY, color);
			}
		}
	}

	@Override
	public void renderImageLayer (TiledMapImageLayer layer) {
		int tileWidth = getMap().getProperties().get("tilewidth", Integer.class);
		float halfTileWidth = (tileWidth * 0.5f) * unitScale;

		final float x = layer.getX();
		final float y = layer.getY();
		final float x1 = x * unitScale - viewBounds.x * (layer.getParallaxX() - 1) - halfTileWidth;
		final float y1 = y * unitScale - viewBounds.y * (layer.getParallaxY() - 1);
		final float x2 = x1 + layer.getTextureRegion().getRegionWidth() * unitScale;
		final float y2 = y1 + layer.getTextureRegion().getRegionHeight() * unitScale;
		renderImageLayerAt(layer, x1, y1, x2, y2);
	}
}
