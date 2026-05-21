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

import java.util.Iterator;

import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.reflect.ClassReflection;

/** Ordered list of {@link MapLayer} instances owned by a {@link Map} */
public class MapLayers implements Iterable<MapLayer> {
	private Array<MapLayer> layers = new Array<MapLayer>();

	/** @param index
	 * @return the MapLayer at the specified index */
	public MapLayer get (int index) {
		return layers.get(index);
	}

	/** @param name
	 * @return the first layer having the specified name, if one exists, otherwise null */
	public MapLayer get (String name) {
		for (int i = 0, n = layers.size; i < n; i++) {
			MapLayer layer = layers.get(i);
			if (name.equals(layer.getName())) {
				return layer;
			}
		}
		return null;
	}

	/** Get the index of the layer having the specified name, or -1 if no such layer exists. */
	public int getIndex (String name) {
		return getIndex(get(name));
	}

	/** Get the index of the layer in the collection, or -1 if no such layer exists. */
	public int getIndex (MapLayer layer) {
		return layers.indexOf(layer, true);
	}

	/** @return number of layers in the collection */
	public int getCount () {
		return layers.size;
	}

	/** @param layer layer to be added to the set */
	public void add (MapLayer layer) {
		this.layers.add(layer);
	}

	/** @param index removes layer at index */
	public void remove (int index) {
		layers.removeIndex(index);
	}

	/** @param layer layer to be removed */
	public void remove (MapLayer layer) {
		layers.removeValue(layer, true);
	}

	/** @return the number of map layers **/
	public int size () {
		return layers.size;
	}

	/** @param type
	 * @return array with all the layers matching type */
	public <T extends MapLayer> Array<T> getByType (Class<T> type) {
		return getByType(type, new Array<T>());
	}

	/** @param type
	 * @param fill array to be filled with the matching layers
	 * @return array with all the layers matching type */
	public <T extends MapLayer> Array<T> getByType (Class<T> type, Array<T> fill) {
		fill.clear();
		for (int i = 0, n = layers.size; i < n; i++) {
			MapLayer layer = layers.get(i);
			if (ClassReflection.isInstance(type, layer)) {
				fill.add((T)layer);
			}
		}
		return fill;
	}

	/** @return iterator to set of layers */
	@Override
	public Iterator<MapLayer> iterator () {
		return layers.iterator();
	}

	/** Swaps two layers at the specified indices.
	 * @param first index of the first layer
	 * @param second index of the second layer */
	public void swap (int first, int second) {
		MapLayer firstLayer = layers.get(first);
		MapLayer secondLayer = layers.get(second);
		layers.set(first, secondLayer);
		layers.set(second, firstLayer);
	}

	/** Swaps two layers.
	 * @param first the first layer
	 * @param second the second layer */
	public void swap (MapLayer first, MapLayer second) {
		int firstIndex = layers.indexOf(first, true);
		int secondIndex = layers.indexOf(second, true);
		if (firstIndex >= 0 && secondIndex >= 0) {
			swap(firstIndex, secondIndex);
		}
	}

	/** Moves the layer at the specified index up by one.
	 * @param index index of the layer to move up
	 * @return the new index of the layer */
	public int moveUp (int index) {
		if (index >= layers.size - 1) return index;
		swap(index, index + 1);
		return index + 1;
	}

	/** Moves the specified layer up by one.
	 * @param layer the layer to move up
	 * @return the new index of the layer, or -1 if the layer is not found */
	public int moveUp (MapLayer layer) {
		int index = layers.indexOf(layer, true);
		if (index < 0) return -1;
		return moveUp(index);
	}

	/** Moves the layer at the specified index down by one.
	 * @param index index of the layer to move down
	 * @return the new index of the layer */
	public int moveDown (int index) {
		if (index <= 0) return index;
		swap(index, index - 1);
		return index - 1;
	}

	/** Moves the specified layer down by one.
	 * @param layer the layer to move down
	 * @return the new index of the layer, or -1 if the layer is not found */
	public int moveDown (MapLayer layer) {
		int index = layers.indexOf(layer, true);
		if (index < 0) return -1;
		return moveDown(index);
	}

	/** Moves the layer at the specified index to a new position.
	 * @param index current index of the layer
	 * @param newIndex the new index for the layer */
	public void moveToIndex (int index, int newIndex) {
		if (index < 0 || index >= layers.size) return;
		if (newIndex < 0 || newIndex >= layers.size) return;
		if (index == newIndex) return;
		MapLayer layer = layers.removeIndex(index);
		layers.insert(newIndex, layer);
	}

	/** Moves the specified layer to a new position.
	 * @param layer the layer to move
	 * @param newIndex the new index for the layer */
	public void moveToIndex (MapLayer layer, int newIndex) {
		int index = layers.indexOf(layer, true);
		if (index >= 0) {
			moveToIndex(index, newIndex);
		}
	}

	/** Moves the layer at the specified index to the front (top of rendering order).
	 * @param index index of the layer to move to front */
	public void moveToFront (int index) {
		moveToIndex(index, layers.size - 1);
	}

	/** Moves the specified layer to the front (top of rendering order).
	 * @param layer the layer to move to front */
	public void moveToFront (MapLayer layer) {
		int index = layers.indexOf(layer, true);
		if (index >= 0) {
			moveToFront(index);
		}
	}

	/** Moves the layer at the specified index to the back (bottom of rendering order).
	 * @param index index of the layer to move to back */
	public void moveToBack (int index) {
		moveToIndex(index, 0);
	}

	/** Moves the specified layer to the back (bottom of rendering order).
	 * @param layer the layer to move to back */
	public void moveToBack (MapLayer layer) {
		int index = layers.indexOf(layer, true);
		if (index >= 0) {
			moveToBack(index);
		}
	}

	/** Inserts a layer at the specified index.
	 * @param index position to insert the layer at
	 * @param layer the layer to insert */
	public void insert (int index, MapLayer layer) {
		layers.insert(index, layer);
	}

	/** Returns an array of all layers sorted by their z-index.
	 * @return array of layers sorted by z-index */
	public Array<MapLayer> getSortedByZIndex () {
		Array<MapLayer> sorted = new Array<MapLayer>(layers);
		sorted.sort(new java.util.Comparator<MapLayer>() {
			@Override
			public int compare (MapLayer a, MapLayer b) {
				return Float.compare(a.getZIndex(), b.getZIndex());
			}
		});
		return sorted;
	}

}
