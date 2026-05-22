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

package com.badlogic.gdx.assets;

import com.badlogic.gdx.utils.Null;

/** A single issue discovered by {@link ResourceValidator}. Each issue carries a severity, a short code, a human readable message,
 * and the path of the resource that triggered it. */
public class ResourceIssue {
	/** How severe this issue is. Errors must be fixed before the asset can be safely loaded, warnings should be addressed but do
	 * not necessarily prevent loading. */
	public enum Severity {
		ERROR, WARNING
	}

	public final Severity severity;
	public final String code;
	public final String message;
	public final String resourcePath;
	public final @Null String referencePath;

	public ResourceIssue (Severity severity, String code, String message, String resourcePath) {
		this(severity, code, message, resourcePath, null);
	}

	public ResourceIssue (Severity severity, String code, String message, String resourcePath, @Null String referencePath) {
		this.severity = severity;
		this.code = code;
		this.message = message;
		this.resourcePath = resourcePath;
		this.referencePath = referencePath;
	}

	@Override
	public String toString () {
		StringBuilder sb = new StringBuilder();
		sb.append('[').append(severity).append("] ").append(code).append(": ").append(message).append(" (resource=")
			.append(resourcePath);
		if (referencePath != null) sb.append(", reference=").append(referencePath);
		sb.append(')');
		return sb.toString();
	}
}
