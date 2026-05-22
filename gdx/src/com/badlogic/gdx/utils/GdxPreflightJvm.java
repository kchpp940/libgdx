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

import java.io.File;

/** JVM-only extension of {@link GdxPreflight} that adds file-system, Java version, and system property
 * checks. Not available on GWT. Use {@link #checker(String)} to create a checker that also supports the
 * base methods from {@link GdxPreflight}.
 *
 * @see GdxPreflight
 */
public class GdxPreflightJvm extends GdxPreflight {

	protected GdxPreflightJvm (String backendTag) {
		super(backendTag);
	}

	/** Creates a new preflight checker with JVM-only capabilities for the given backend tag. */
	public static GdxPreflightJvm checker (String backendTag) {
		return new GdxPreflightJvm(backendTag);
	}

	// --------------------------------------------------------------------------
	// JVM-only check builders
	// --------------------------------------------------------------------------

	/** Requires that the current JVM is at least {@code minMajor} (e.g. 8 for Java 8). */
	public GdxPreflightJvm requireJavaVersion (final int minMajor) {
		checks.add(new Check("Java version >= " + minMajor) {
			@Override
			public String verify () {
				String javaVersion = System.getProperty("java.specification.version");
				int major;
				try {
					major = Integer.parseInt(javaVersion.startsWith("1.") ? javaVersion.substring(2) : javaVersion);
				} catch (NumberFormatException e) {
					return "无法解析 Java 版本 \"" + javaVersion + "\"。建议：使用 Java " + minMajor
						+ " 或更高版本的 JDK 启动应用。";
				}
				if (major < minMajor) {
					return "Java 版本过低（当前: " + major + "）。libGDX " + backendTag + " 后端要求 Java "
						+ minMajor + "+。建议：升级 JDK 并更新 JAVA_HOME。";
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that the system property {@code key} is set and non-empty. */
	public GdxPreflightJvm requireSystemProperty (final String key) {
		checks.add(new Check("system property " + key) {
			@Override
			public String verify () {
				String value = System.getProperty(key);
				if (value == null || value.isEmpty()) {
					return "系统属性 " + key + " 未设置。建议：确保通过标准 JRE/JDK 启动，或显式设置该属性。";
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that the system property {@code key} points to an existing, readable directory. */
	public GdxPreflightJvm requireReadableDirectory (final String key, final String description) {
		checks.add(new Check("readable directory " + key) {
			@Override
			public String verify () {
				String value = System.getProperty(key);
				if (value == null || value.isEmpty()) {
					return description + " 未设置。建议：从一个已知的工作目录启动应用。";
				}
				File dir = new File(value);
				if (!dir.isDirectory() || !dir.canRead()) {
					return description + " 不存在或不可读: " + value
						+ "。建议：切换到可读的工作目录或调整文件系统权限。";
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that the given path is an existing file. Relative paths are resolved against {@code user.dir}. */
	public GdxPreflightJvm requireFileExists (final String path, final String description) {
		checks.add(new Check("file exists " + path) {
			@Override
			public String verify () {
				File f = new File(path);
				if (!f.isAbsolute()) f = new File(System.getProperty("user.dir"), path);
				if (!f.isFile()) {
					return description + " 不存在: " + f.getAbsolutePath() + "。建议：检查路径配置或把文件放到正确位置。";
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that the given path is a writable directory (only checked if the directory exists). */
	public GdxPreflightJvm requireWritableDirectory (final String path, final String description) {
		checks.add(new Check("writable directory " + path) {
			@Override
			public String verify () {
				File dir = new File(path);
				if (!dir.isAbsolute()) dir = new File(System.getProperty("user.dir"), path);
				if (dir.exists()) {
					if (!dir.isDirectory() || !dir.canWrite()) {
						return description + " 不可写: " + dir.getAbsolutePath() + "。建议：修正路径或提升目录写权限。";
					}
				}
				return null;
			}
		});
		return this;
	}

	/** Requires that a native library can be located on the classpath. The check looks for the
	 * platform-mapped library name via {@link System#mapLibraryName(String)} under the standard
	 * native-library resource paths and reports a clear failure if it is missing, instead of
	 * letting the application fail later with a scattered UnsatisfiedLinkError.
	 * <p>
	 * The library name should be the base name (e.g. {@code "gdx"}, {@code "lwjgl3"}). */
	public GdxPreflightJvm requireNativeLibrary (final String libraryName) {
		checks.add(new Check("native library " + libraryName) {
			@Override
			public String verify () {
				try {
					String mapped = System.mapLibraryName(libraryName);
					String[] candidates = new String[] {
						"",
						"lib/",
						"lib/" + getPlatformPrefix() + "/",
					};
					boolean found = false;
					for (String prefix : candidates) {
						String path = prefix + mapped;
						if (GdxPreflightJvm.class.getResource("/" + path) != null) {
							found = true;
							break;
						}
					}
					if (!found) {
						return "原生库 " + libraryName + " 不在 classpath 中（期望文件: " + mapped
							+ "）。建议：确保包含该原生库的 jar 已加入依赖。";
					}
				} catch (Exception e) {
					return "原生库 " + libraryName + " 检查失败（" + e.getMessage()
						+ "）。建议：确保包含该原生库的 jar 已加入依赖。";
				}
				return null;
			}
		});
		return this;
	}

	private static String getPlatformPrefix () {
		String osName = System.getProperty("os.name", "").toLowerCase();
		String arch = System.getProperty("os.arch", "").toLowerCase();
		String os;
		if (osName.contains("win")) os = "windows";
		else if (osName.contains("mac") || osName.contains("darwin")) os = "macosx";
		else if (osName.contains("linux") || osName.contains("nix") || osName.contains("nux")) os = "linux";
		else os = osName;
		boolean is64 = arch.contains("64") || arch.contains("amd64") || arch.contains("aarch64");
		return os + (is64 ? "64" : "");
	}

	// --------------------------------------------------------------------------
	// Override base builders to return GdxPreflightJvm for fluency
	// --------------------------------------------------------------------------

	@Override
	public GdxPreflightJvm requirePositive (int value, String name, String suggestion) {
		super.requirePositive(value, name, suggestion);
		return this;
	}

	@Override
	public GdxPreflightJvm requireNonNegative (int value, String name, String suggestion) {
		super.requireNonNegative(value, name, suggestion);
		return this;
	}

	@Override
	public GdxPreflightJvm requirePositive (float value, String name, String suggestion) {
		super.requirePositive(value, name, suggestion);
		return this;
	}

	@Override
	public GdxPreflightJvm requireNonNegative (float value, String name, String suggestion) {
		super.requireNonNegative(value, name, suggestion);
		return this;
	}

	@Override
	public GdxPreflightJvm require (boolean condition, String description, String suggestion) {
		super.require(condition, description, suggestion);
		return this;
	}

	// --------------------------------------------------------------------------
	// JVM-specific skip support
	// --------------------------------------------------------------------------

	/** Additionally consults the JVM system property
	 * {@code com.badlogic.gdx.preflight.skip.<backendTag>}. */
	@Override
	protected boolean isSkipped (String tag) {
		if (super.isSkipped(tag)) return true;
		try {
			return Boolean.getBoolean("com.badlogic.gdx.preflight.skip." + tag.toLowerCase());
		} catch (Exception e) {
			return false;
		}
	}

	// --------------------------------------------------------------------------
	// JVM-specific skip hint
	// --------------------------------------------------------------------------

	@Override
	protected void appendSkipHint (StringBuilder sb) {
		sb.append("如确认环境已就绪，可通过 GdxPreflight.skip(\"")
			.append(backendTag).append("\") 或 JVM 参数 -Dcom.badlogic.gdx.preflight.skip.")
			.append(backendTag.toLowerCase()).append("=true 跳过检查。");
	}
}
