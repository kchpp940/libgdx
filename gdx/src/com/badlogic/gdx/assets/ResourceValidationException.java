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

import com.badlogic.gdx.utils.Array;

/** Exception thrown when a resource fails pre-flight validation via {@link ResourceValidator}. This is distinct from runtime
 * loading exceptions such as {@code GdxRuntimeException} so that callers can distinguish between "asset is missing/corrupt" and
 * "asset failed to decode at load time". */
public class ResourceValidationException extends RuntimeException {
	private final Array<ResourceIssue> issues;

	public ResourceValidationException (Array<ResourceIssue> issues) {
		super(buildMessage(issues));
		this.issues = issues;
	}

	public ResourceValidationException (String message, Array<ResourceIssue> issues) {
		super(message);
		this.issues = issues;
	}

	public ResourceValidationException (String message, Throwable cause, Array<ResourceIssue> issues) {
		super(message, cause);
		this.issues = issues;
	}

	/** @return the full list of issues that triggered this exception. Never null. */
	public Array<ResourceIssue> getIssues () {
		return issues;
	}

	private static String buildMessage (Array<ResourceIssue> issues) {
		if (issues == null || issues.size == 0) return "Resource validation failed";
		StringBuilder sb = new StringBuilder();
		sb.append("Resource validation failed with ").append(issues.size).append(" issue(s):\n");
		for (int i = 0; i < issues.size; i++) {
			sb.append("  - ").append(issues.get(i)).append('\n');
		}
		return sb.toString();
	}
}
