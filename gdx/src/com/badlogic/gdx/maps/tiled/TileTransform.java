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

package com.badlogic.gdx.maps.tiled;

import com.badlogic.gdx.maps.tiled.renderers.BatchTiledMapRenderer;
import com.badlogic.gdx.math.Vector2;

public class TileTransform {
	public static final int FLAG_FLIP_HORIZONTALLY = 0x80000000;
	public static final int FLAG_FLIP_VERTICALLY = 0x40000000;
	public static final int FLAG_FLIP_DIAGONALLY = 0x20000000;
	public static final int MASK_CLEAR = 0xE0000000;

	public static final int ROTATE_0 = 0;
	public static final int ROTATE_90 = 1;
	public static final int ROTATE_180 = 2;
	public static final int ROTATE_270 = 3;

	private boolean flipHorizontally;
	private boolean flipVertically;
	private boolean flipDiagonally;
	private int rotation;

	public TileTransform () {
		this.flipHorizontally = false;
		this.flipVertically = false;
		this.flipDiagonally = false;
		this.rotation = ROTATE_0;
	}

	public TileTransform (boolean flipHorizontally, boolean flipVertically, int rotation) {
		this.flipHorizontally = flipHorizontally;
		this.flipVertically = flipVertically;
		this.flipDiagonally = false;
		this.rotation = rotation;
	}

	public TileTransform (TileTransform other) {
		this.flipHorizontally = other.flipHorizontally;
		this.flipVertically = other.flipVertically;
		this.flipDiagonally = other.flipDiagonally;
		this.rotation = other.rotation;
	}

	public static TileTransform fromTiledGid (int gid) {
		boolean flipHorizontally = ((gid & FLAG_FLIP_HORIZONTALLY) != 0);
		boolean flipVertically = ((gid & FLAG_FLIP_VERTICALLY) != 0);
		boolean flipDiagonally = ((gid & FLAG_FLIP_DIAGONALLY) != 0);

		TileTransform transform = new TileTransform();
		transform.flipDiagonally = flipDiagonally;
		if (flipDiagonally) {
			if (flipHorizontally && flipVertically) {
				transform.flipHorizontally = true;
				transform.rotation = ROTATE_90;
			} else if (flipHorizontally) {
				transform.rotation = ROTATE_270;
			} else if (flipVertically) {
				transform.rotation = ROTATE_90;
			} else {
				transform.flipVertically = true;
				transform.rotation = ROTATE_90;
			}
		} else {
			transform.flipHorizontally = flipHorizontally;
			transform.flipVertically = flipVertically;
		}
		return transform;
	}

	public boolean getFlipHorizontally () {
		return flipHorizontally;
	}

	public void setFlipHorizontally (boolean flipHorizontally) {
		this.flipHorizontally = flipHorizontally;
	}

	public boolean getFlipVertically () {
		return flipVertically;
	}

	public void setFlipVertically (boolean flipVertically) {
		this.flipVertically = flipVertically;
	}

	public boolean getFlipDiagonally () {
		return flipDiagonally;
	}

	public void setFlipDiagonally (boolean flipDiagonally) {
		this.flipDiagonally = flipDiagonally;
	}

	public int getRotation () {
		return rotation;
	}

	public void setRotation (int rotation) {
		this.rotation = rotation;
	}

	public void set (boolean flipHorizontally, boolean flipVertically, int rotation) {
		this.flipHorizontally = flipHorizontally;
		this.flipVertically = flipVertically;
		this.rotation = rotation;
	}

	public void set (TileTransform other) {
		this.flipHorizontally = other.flipHorizontally;
		this.flipVertically = other.flipVertically;
		this.flipDiagonally = other.flipDiagonally;
		this.rotation = other.rotation;
	}

	public void setFromTiledGid (int gid) {
		boolean flipH = ((gid & FLAG_FLIP_HORIZONTALLY) != 0);
		boolean flipV = ((gid & FLAG_FLIP_VERTICALLY) != 0);
		boolean flipD = ((gid & FLAG_FLIP_DIAGONALLY) != 0);

		this.flipHorizontally = false;
		this.flipVertically = false;
		this.flipDiagonally = flipD;
		this.rotation = ROTATE_0;

		if (flipD) {
			if (flipH && flipV) {
				this.flipHorizontally = true;
				this.rotation = ROTATE_90;
			} else if (flipH) {
				this.rotation = ROTATE_270;
			} else if (flipV) {
				this.rotation = ROTATE_90;
			} else {
				this.flipVertically = true;
				this.rotation = ROTATE_90;
			}
		} else {
			this.flipHorizontally = flipH;
			this.flipVertically = flipV;
		}
	}

	public Vector2 transformPosition (Vector2 position, float tileWidth, float tileHeight) {
		float x = position.x;
		float y = position.y;

		switch (rotation) {
		case ROTATE_90:
			position.x = tileHeight - y;
			position.y = x;
			if (flipHorizontally) {
				position.x = tileWidth - position.x;
			}
			if (flipVertically) {
				position.y = tileHeight - position.y;
			}
			break;
		case ROTATE_180:
			position.x = tileWidth - x;
			position.y = tileHeight - y;
			if (flipHorizontally) {
				position.x = tileWidth - position.x;
			}
			if (flipVertically) {
				position.y = tileHeight - position.y;
			}
			break;
		case ROTATE_270:
			position.x = y;
			position.y = tileWidth - x;
			if (flipHorizontally) {
				position.x = tileWidth - position.x;
			}
			if (flipVertically) {
				position.y = tileHeight - position.y;
			}
			break;
		default:
			if (flipHorizontally) {
				position.x = tileWidth - position.x;
			}
			if (flipVertically) {
				position.y = tileHeight - position.y;
			}
			break;
		}

		return position;
	}

	public Vector2 transformSize (Vector2 size) {
		if (rotation == ROTATE_90 || rotation == ROTATE_270) {
			float temp = size.x;
			size.x = size.y;
			size.y = temp;
		}
		return size;
	}

	public float getTransformedOffsetX (float offsetX, float offsetY, float tileWidth, float tileHeight) {
		switch (rotation) {
		case ROTATE_90:
			return tileHeight - offsetY;
		case ROTATE_180:
			return tileWidth - offsetX;
		case ROTATE_270:
			return offsetY;
		default:
			return offsetX;
		}
	}

	public float getTransformedOffsetY (float offsetX, float offsetY, float tileWidth, float tileHeight) {
		switch (rotation) {
		case ROTATE_90:
			return offsetX;
		case ROTATE_180:
			return tileHeight - offsetY;
		case ROTATE_270:
			return tileWidth - offsetX;
		default:
			return offsetY;
		}
	}

	public float getRotationAngle () {
		switch (rotation) {
		case ROTATE_90:
			return 90f;
		case ROTATE_180:
			return 180f;
		case ROTATE_270:
			return 270f;
		default:
			return 0f;
		}
	}

	public boolean isSizeSwapped () {
		return rotation == ROTATE_90 || rotation == ROTATE_270;
	}

	public void applyToVertices (float[] vertices, float u1, float v1, float u2, float v2) {
		vertices[BatchTiledMapRenderer.U1] = u1;
		vertices[BatchTiledMapRenderer.V1] = v1;
		vertices[BatchTiledMapRenderer.U2] = u1;
		vertices[BatchTiledMapRenderer.V2] = v2;
		vertices[BatchTiledMapRenderer.U3] = u2;
		vertices[BatchTiledMapRenderer.V3] = v2;
		vertices[BatchTiledMapRenderer.U4] = u2;
		vertices[BatchTiledMapRenderer.V4] = v1;

		if (flipHorizontally) {
			float temp = vertices[BatchTiledMapRenderer.U1];
			vertices[BatchTiledMapRenderer.U1] = vertices[BatchTiledMapRenderer.U3];
			vertices[BatchTiledMapRenderer.U3] = temp;
			temp = vertices[BatchTiledMapRenderer.U2];
			vertices[BatchTiledMapRenderer.U2] = vertices[BatchTiledMapRenderer.U4];
			vertices[BatchTiledMapRenderer.U4] = temp;
		}
		if (flipVertically) {
			float temp = vertices[BatchTiledMapRenderer.V1];
			vertices[BatchTiledMapRenderer.V1] = vertices[BatchTiledMapRenderer.V3];
			vertices[BatchTiledMapRenderer.V3] = temp;
			temp = vertices[BatchTiledMapRenderer.V2];
			vertices[BatchTiledMapRenderer.V2] = vertices[BatchTiledMapRenderer.V4];
			vertices[BatchTiledMapRenderer.V4] = temp;
		}
		if (rotation != 0) {
			switch (rotation) {
			case ROTATE_90: {
				float tempV = vertices[BatchTiledMapRenderer.V1];
				vertices[BatchTiledMapRenderer.V1] = vertices[BatchTiledMapRenderer.V2];
				vertices[BatchTiledMapRenderer.V2] = vertices[BatchTiledMapRenderer.V3];
				vertices[BatchTiledMapRenderer.V3] = vertices[BatchTiledMapRenderer.V4];
				vertices[BatchTiledMapRenderer.V4] = tempV;

				float tempU = vertices[BatchTiledMapRenderer.U1];
				vertices[BatchTiledMapRenderer.U1] = vertices[BatchTiledMapRenderer.U2];
				vertices[BatchTiledMapRenderer.U2] = vertices[BatchTiledMapRenderer.U3];
				vertices[BatchTiledMapRenderer.U3] = vertices[BatchTiledMapRenderer.U4];
				vertices[BatchTiledMapRenderer.U4] = tempU;
				break;
			}
			case ROTATE_180: {
				float tempU = vertices[BatchTiledMapRenderer.U1];
				vertices[BatchTiledMapRenderer.U1] = vertices[BatchTiledMapRenderer.U3];
				vertices[BatchTiledMapRenderer.U3] = tempU;
				tempU = vertices[BatchTiledMapRenderer.U2];
				vertices[BatchTiledMapRenderer.U2] = vertices[BatchTiledMapRenderer.U4];
				vertices[BatchTiledMapRenderer.U4] = tempU;
				float tempV = vertices[BatchTiledMapRenderer.V1];
				vertices[BatchTiledMapRenderer.V1] = vertices[BatchTiledMapRenderer.V3];
				vertices[BatchTiledMapRenderer.V3] = tempV;
				tempV = vertices[BatchTiledMapRenderer.V2];
				vertices[BatchTiledMapRenderer.V2] = vertices[BatchTiledMapRenderer.V4];
				vertices[BatchTiledMapRenderer.V4] = tempV;
				break;
			}
			case ROTATE_270: {
				float tempV = vertices[BatchTiledMapRenderer.V1];
				vertices[BatchTiledMapRenderer.V1] = vertices[BatchTiledMapRenderer.V4];
				vertices[BatchTiledMapRenderer.V4] = vertices[BatchTiledMapRenderer.V3];
				vertices[BatchTiledMapRenderer.V3] = vertices[BatchTiledMapRenderer.V2];
				vertices[BatchTiledMapRenderer.V2] = tempV;

				float tempU = vertices[BatchTiledMapRenderer.U1];
				vertices[BatchTiledMapRenderer.U1] = vertices[BatchTiledMapRenderer.U4];
				vertices[BatchTiledMapRenderer.U4] = vertices[BatchTiledMapRenderer.U3];
				vertices[BatchTiledMapRenderer.U3] = vertices[BatchTiledMapRenderer.U2];
				vertices[BatchTiledMapRenderer.U2] = tempU;
				break;
			}
			}
		}
	}

	@Override
	public boolean equals (Object obj) {
		if (this == obj) return true;
		if (obj == null || getClass() != obj.getClass()) return false;
		TileTransform other = (TileTransform)obj;
		return flipHorizontally == other.flipHorizontally && flipVertically == other.flipVertically
			&& flipDiagonally == other.flipDiagonally && rotation == other.rotation;
	}

	@Override
	public int hashCode () {
		int result = (flipHorizontally ? 1 : 0);
		result = 31 * result + (flipVertically ? 1 : 0);
		result = 31 * result + (flipDiagonally ? 1 : 0);
		result = 31 * result + rotation;
		return result;
	}

	@Override
	public String toString () {
		return "TileTransform{" + "flipH=" + flipHorizontally + ", flipV=" + flipVertically + ", flipD=" + flipDiagonally
			+ ", rotation=" + rotation + '}';
	}
}
