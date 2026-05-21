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
import com.badlogic.gdx.maps.tiled.tiles.AnimatedTiledMapTile;

public class HexagonalTiledMapRenderer extends BatchTiledMapRenderer {

	/** true for X-Axis, false for Y-Axis */
	private boolean staggerAxisX = true;
	/** true for even StaggerIndex, false for odd */
	private boolean staggerIndexEven = false;
	/** the parameter defining the shape of the hexagon from tiled. more specifically it represents the length of the sides that
	 * are parallel to the stagger axis. e.g. with respect to the stagger axis a value of 0 results in a rhombus shape, while a
	 * value equal to the tile length/height represents a square shape and a value of 0.5 represents a regular hexagon if tile
	 * length equals tile height */
	private float hexSideLength = 0f;

	public HexagonalTiledMapRenderer (TiledMap map) {
		super(map);
		init(map);
	}

	public HexagonalTiledMapRenderer (TiledMap map, float unitScale) {
		super(map, unitScale);
		init(map);
	}

	public HexagonalTiledMapRenderer (TiledMap map, Batch batch) {
		super(map, batch);
		init(map);
	}

	public HexagonalTiledMapRenderer (TiledMap map, float unitScale, Batch batch) {
		super(map, unitScale, batch);
		init(map);
	}

	private void init (TiledMap map) {
		String axis = map.getProperties().get("staggeraxis", String.class);
		if (axis != null) {
			if (axis.equals("x")) {
				staggerAxisX = true;
			} else {
				staggerAxisX = false;
			}
		}

		String index = map.getProperties().get("staggerindex", String.class);
		if (index != null) {
			if (index.equals("even")) {
				staggerIndexEven = true;
			} else {
				staggerIndexEven = false;
			}
		}

		// due to y-axis being different we need to change stagger index in even map height situations as else it would render
		// differently.
		if (!staggerAxisX && map.getProperties().get("height", Integer.class) % 2 == 0) staggerIndexEven = !staggerIndexEven;

		Integer length = map.getProperties().get("hexsidelength", Integer.class);
		if (length != null) {
			hexSideLength = length.intValue();
		} else {
			if (staggerAxisX) {
				length = map.getProperties().get("tilewidth", Integer.class);
				if (length != null) {
					hexSideLength = 0.5f * length.intValue();
				} else if (map.getLayers().size() > 0) {
					TiledMapTileLayer tmtl = (TiledMapTileLayer)map.getLayers().get(0);
					hexSideLength = 0.5f * tmtl.getTileWidth();
				} else {
					hexSideLength = 0f;
				}
			} else {
				length = map.getProperties().get("tileheight", Integer.class);
				if (length != null) {
					hexSideLength = 0.5f * length.intValue();
				} else if (map.getLayers().size() > 0) {
					TiledMapTileLayer tmtl = (TiledMapTileLayer)map.getLayers().get(0);
					hexSideLength = 0.5f * tmtl.getTileHeight();
				} else {
					hexSideLength = 0f;
				}
			}
		}
	}

	@Override
	public void renderTileLayer (TiledMapTileLayer layer) {
		final Color batchColor = batch.getColor();
		final float color = getTileLayerColor(layer, batchColor);

		final int layerWidth = layer.getWidth();
		final int layerHeight = layer.getHeight();

		final float layerTileWidth = layer.getTileWidth() * unitScale;
		final float layerTileHeight = layer.getTileHeight() * unitScale;

		final float layerOffsetX = layer.getRenderOffsetX() * unitScale - viewBounds.x * (layer.getParallaxX() - 1);
		final float layerOffsetY = -layer.getRenderOffsetY() * unitScale - viewBounds.y * (layer.getParallaxY() - 1);

		final float layerHexLength = hexSideLength * unitScale;

		if (staggerAxisX) {
			final float tileWidthLowerCorner = (layerTileWidth - layerHexLength) / 2;
			final float tileWidthUpperCorner = (layerTileWidth + layerHexLength) / 2;
			final float layerTileHeight50 = layerTileHeight * 0.50f;

			final int row1 = Math.max(0, (int)((viewBounds.y - layerTileHeight50 - layerOffsetY) / layerTileHeight));
			final int row2 = Math.min(layerHeight,
				(int)((viewBounds.y + viewBounds.height + layerTileHeight - layerOffsetY) / layerTileHeight));

			final int col1 = Math.max(0, (int)(((viewBounds.x - tileWidthLowerCorner - layerOffsetX) / tileWidthUpperCorner)));
			final int col2 = Math.min(layerWidth,
				(int)((viewBounds.x + viewBounds.width + tileWidthUpperCorner - layerOffsetX) / tileWidthUpperCorner));

			final int colA = (staggerIndexEven == (col1 % 2 == 0)) ? col1 + 1 : col1;
			final int colB = (staggerIndexEven == (col1 % 2 == 0)) ? col1 : col1 + 1;

			for (int row = row2 - 1; row >= row1; row--) {
				for (int col = colA; col < col2; col += 2) {
					renderHexCell(layer.getCell(col, row), tileWidthUpperCorner * col + layerOffsetX,
						layerTileHeight50 + (layerTileHeight * row) + layerOffsetY, color);
				}
				for (int col = colB; col < col2; col += 2) {
					renderHexCell(layer.getCell(col, row), tileWidthUpperCorner * col + layerOffsetX,
						layerTileHeight * row + layerOffsetY, color);
				}
			}
		} else {
			final float tileHeightLowerCorner = (layerTileHeight - layerHexLength) / 2;
			final float tileHeightUpperCorner = (layerTileHeight + layerHexLength) / 2;
			final float layerTileWidth50 = layerTileWidth * 0.50f;

			final int row1 = Math.max(0, (int)(((viewBounds.y - tileHeightLowerCorner - layerOffsetY) / tileHeightUpperCorner)));
			final int row2 = Math.min(layerHeight,
				(int)((viewBounds.y + viewBounds.height + tileHeightUpperCorner - layerOffsetY) / tileHeightUpperCorner));

			final int col1 = Math.max(0, (int)(((viewBounds.x - layerTileWidth50 - layerOffsetX) / layerTileWidth)));
			final int col2 = Math.min(layerWidth,
				(int)((viewBounds.x + viewBounds.width + layerTileWidth - layerOffsetX) / layerTileWidth));

			float shiftX = 0;
			for (int row = row2 - 1; row >= row1; row--) {
				if ((row % 2 == 0) == staggerIndexEven)
					shiftX = layerTileWidth50;
				else
					shiftX = 0;
				for (int col = col1; col < col2; col++) {
					renderHexCell(layer.getCell(col, row), layerTileWidth * col + shiftX + layerOffsetX,
						tileHeightUpperCorner * row + layerOffsetY, color);
				}
			}
		}
	}

	/** Renders a hex cell, skipping animated tiles as per hexagonal renderer behavior. */
	private void renderHexCell (final TiledMapTileLayer.Cell cell, final float x, final float y, final float color) {
		if (cell != null && cell.getTile() != null && !(cell.getTile() instanceof AnimatedTiledMapTile)) {
			renderCell(cell, x, y, color);
		}
	}

	@Override
	public void renderImageLayer (TiledMapImageLayer layer) {
		int tileHeight = getMap().getProperties().get("tileheight", Integer.class);
		int mapHeight = getMap().getProperties().get("height", Integer.class);
		float layerHexLength = hexSideLength;
		float totalHeightPixels = (mapHeight * tileHeight) * unitScale;
		float hexMapHeightPixels = ((mapHeight * tileHeight * (3f / 4f)) + (layerHexLength * 0.5f)) * unitScale;

		float imageLayerYOffset = 0;
		float layerTileHeight = tileHeight * unitScale;
		float halfTileHeight = layerTileHeight * 0.5f;

		if (staggerAxisX) {
			imageLayerYOffset = halfTileHeight;
		} else {
			imageLayerYOffset = -(totalHeightPixels - hexMapHeightPixels);
		}

		final float x = layer.getX();
		final float y = layer.getY();
		final float x1 = x * unitScale - viewBounds.x * (layer.getParallaxX() - 1);
		final float y1 = y * unitScale - viewBounds.y * (layer.getParallaxY() - 1) + imageLayerYOffset;
		final float x2 = x1 + layer.getTextureRegion().getRegionWidth() * unitScale;
		final float y2 = y1 + layer.getTextureRegion().getRegionHeight() * unitScale;
		renderImageLayerAt(layer, x1, y1, x2, y2);
	}

	public boolean isStaggerAxisX () {
		return staggerAxisX;
	}

	public void setStaggerAxisX (boolean staggerAxisX) {
		this.staggerAxisX = staggerAxisX;
	}

	public boolean isStaggerIndexEven () {
		return staggerIndexEven;
	}

	public void setStaggerIndexEven (boolean staggerIndexEven) {
		this.staggerIndexEven = staggerIndexEven;
	}

	public float getHexSideLength () {
		return hexSideLength;
	}

	public void setHexSideLength (float hexSideLength) {
		this.hexSideLength = hexSideLength;
	}

}
