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

package com.badlogic.gdx.utils;

import java.util.ArrayList;
import java.util.List;

/** Unified runtime preflight checker for all libGDX backends. Each backend registers its required
 * environment checks (JDK version, SDK paths, resource directories, native library availability,
 * startup parameters) via the fluent API, then calls {@link #run()} to execute them all at once.
 * <p>
 * Any failure is reported as a {@link GdxPreflightException} with a clear, actionable message
 * prefixed with the backend tag, instead of leaving the application to fail later with scattered
 * low-level exceptions.
 * <p>
 * <b>Skip mechanism (platform-agnostic):</b>
 * <ul>
 *   <li>Call {@link #skip(String)} with the backend tag before {@link #run()}.</li>
 *   <li>Or call {@link #skipAll()} to skip every backend.</li>
 *   <li>On JVM platforms, {@code -Dcom.badlogic.gdx.preflight.skip.<backendTag>=true} also works
 *       (as a convenience for LWJGL3).</li>
 * </ul>
 * <p>
 * JVM-only checks (file system, native libraries) are added via {@link GdxPreflightJvm}.
 * <p>
 * Example usage for LWJGL3:
 *
 * <pre>
 * GdxPreflightJvm.checker("LWJGL3")
 *     .requireJavaVersion(8)
 *     .requireSystemProperty("java.home")
 *     .requireReadableDirectory("user.dir", "工作目录")
 *     .requirePositive(config.windowWidth, "windowWidth", "设置正的窗口宽度")
 *     .requireNonNegative(config.idleFPS, "idleFPS", "使用 >=0 的 idleFPS 值")
 *     .run();
 * </pre>
 *
 * Example usage for GWT (no JVM-only methods):
 *
 * <pre>
 * GdxPreflight.checker("GWT")
 *     .require(config != null, "GwtApplicationConfiguration 不为 null", "实现 getConfig()")
 *     .requireNonNegative(config.padHorizontal, "padHorizontal", "使用 >=0 的值")
 *     .run();
 * </pre>
 *
 * @see GdxPreflightException
 * @see GdxPreflightJvm
 */
public class GdxPreflight {

	private static final List<String> skippedBackends = new ArrayList<String>();

	/** Skips all preflight checks for the given backend tag (case-insensitive).
	 * Call this before the backend's {@code runPreflightChecks} is invoked.
	 * <p>
	 * This is the platform-agnostic skip API; use it on Android/iOS/GWT where JVM system
	 * properties are not meaningful. */
	public static void skip (String backendTag) {
		skippedBackends.add(backendTag.toLowerCase());
	}

	/** Skips all preflight checks for every backend. */
	public static void skipAll () {
		skippedBackends.add("*");
	}

	final String backendTag;
	final List<Check> checks = new ArrayList<Check>();

	/** Creates a new preflight checker. Subclasses (backend-specific overrides) should call this
	 * constructor via {@code super(backendTag)} and may override {@link #isSkipped(String)}
	 * / {@link #appendSkipHint(StringBuilder)} to provide platform-specific behaviour. */
	protected GdxPreflight (String backendTag) {
		this.backendTag = backendTag;
	}

	/** Creates a new preflight checker for the given backend tag (e.g. {@code "GWT"}). */
	public static GdxPreflight checker (String backendTag) {
		return new GdxPreflight(backendTag);
	}

	// --------------------------------------------------------------------------
	// Built-in check builders (GWT-compatible)
	// --------------------------------------------------------------------------

	/** Requires that {@code value > 0}. */
	public GdxPreflight requirePositive (final int value, final String name, final String suggestion) {
		checks.add(new Check("positive " + name) {
			@Override
			public String verify () {
				if (value <= 0) {
					return name + " 必须为正（当前: " + value + "）。建议：" + suggestion + "。";
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that {@code value >= 0}. */
	public GdxPreflight requireNonNegative (final int value, final String name, final String suggestion) {
		checks.add(new Check("non-negative " + name) {
			@Override
			public String verify () {
				if (value < 0) {
					return name + " 不能为负（当前: " + value + "）。建议：" + suggestion + "。";
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that {@code value > 0}. Float variant for parameters that may be fractional. */
	public GdxPreflight requirePositive (final float value, final String name, final String suggestion) {
		checks.add(new Check("positive " + name) {
			@Override
			public String verify () {
				if (value <= 0f) {
					return name + " 必须为正（当前: " + value + "）。建议：" + suggestion + "。";
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that {@code value >= 0}. Float variant. */
	public GdxPreflight requireNonNegative (final float value, final String name, final String suggestion) {
		checks.add(new Check("non-negative " + name) {
			@Override
			public String verify () {
				if (value < 0f) {
					return name + " 不能为负（当前: " + value + "）。建议：" + suggestion + "。";
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that a custom condition holds, with a custom failure message and suggestion. */
	public GdxPreflight require (final boolean condition, final String description, final String suggestion) {
		checks.add(new Check(description) {
			@Override
			public String verify () {
				if (!condition) {
					return description + "。建议：" + suggestion + "。";
				}
				return null;
			}
		});
		return this;
	}

	// --------------------------------------------------------------------------
	// Execution
	// --------------------------------------------------------------------------

	/** Runs all registered checks. If any check fails, throws a {@link GdxPreflightException} with the
	 * backend tag, failed check name, and an actionable suggestion.
	 * <p>
	 * Checks are skipped if:
	 * <ul>
	 *   <li>{@link #skip(String)} or {@link #skipAll()} was called for this backend, or</li>
	 *   <li>the JVM system property {@code com.badlogic.gdx.preflight.skip.<backendTag>} is {@code true}
	 *       (JVM-only convenience), or</li>
	 *   <li>{@link #isSkipped(String)} returns true (overridable per platform).</li>
	 * </ul> */
	public void run () {
		if (isSkipped(backendTag)) return;

		List<String> failures = new ArrayList<String>();
		for (Check check : checks) {
			String result = check.verify();
			if (result != null) {
				failures.add("[" + backendTag + "] " + check.name + " 失败: " + result);
			}
		}
		if (!failures.isEmpty()) {
			StringBuilder sb = new StringBuilder();
			sb.append("启动前环境检查未通过 (").append(backendTag).append(")，共 ").append(failures.size())
				.append(" 项：\n");
			for (int i = 0; i < failures.size(); i++) {
				sb.append("  ").append(i + 1).append(". ").append(failures.get(i)).append('\n');
			}
			appendSkipHint(sb);
			throw new GdxPreflightException(sb.toString());
		}
	}

	/** Returns true if checks for the given backend tag should be skipped. Override this on platforms
	 * that have their own skip mechanism (e.g. GWT reading a URL parameter).
	 * <p>
	 * The default implementation only checks {@link #skip(String)} / {@link #skipAll()}.
	 * {@link GdxPreflightJvm} additionally consults the JVM system property
	 * {@code com.badlogic.gdx.preflight.skip.<backendTag>}. */
	protected boolean isSkipped (String tag) {
		if (skippedBackends.contains("*")) return true;
		if (skippedBackends.contains(tag.toLowerCase())) return true;
		return false;
	}

	/** Appends the skip-instruction hint to the failure message. Override on platforms where the
	 * JVM {@code -D} hint is not applicable. */
	protected void appendSkipHint (StringBuilder sb) {
		sb.append("如确认环境已就绪，可通过 GdxPreflight.skip(\"")
			.append(backendTag).append("\") 跳过检查。");
	}

	// --------------------------------------------------------------------------
	// Internal
	// --------------------------------------------------------------------------

	/** Base class for registered checks. Package-private; use the {@code require*} builders to
	 * add checks to a checker. */
	abstract static class Check {
		final String name;

		Check (String name) {
			this.name = name;
		}

		/** Returns null if the check passes, or a failure message (without backend prefix) if it fails. */
		abstract String verify ();
	}
}
