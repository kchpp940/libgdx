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

import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.badlogic.gdx.assets.loaders.FileHandleResolver;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.Null;
import com.badlogic.gdx.utils.ObjectSet;
import com.badlogic.gdx.utils.XmlReader;

/** Pre-flight resource validator that inspects asset files before they enter the runtime loading pipeline.
 * <p>
 * The validator works on plain {@link FileHandle}s so it can be invoked both at build time (via the {@link #main} entrypoint or a
 * Gradle task) and right before an {@link AssetManager} is asked to load an asset.
 * <p>
 * Currently supported formats:
 * <ul>
 * <li>Textures: PNG, JPEG, ETC1, ZKTX — magic bytes, file extension, file size.</li>
 * <li>BitmapFonts (.fnt): UTF-8/16 encoding check, referenced page images.</li>
 * <li>TextureAtlas (.atlas / .pack): UTF-8 check, referenced page images.</li>
 * <li>Tiled maps (.tmx): XML well-formedness, referenced tileset images and external tilesets.</li>
 * </ul>
 * 
 * Include/exclude patterns (Java regex) can be configured via {@link #setIncludePatterns(String...)} and
 * {@link #setExcludePatterns(String...)} to filter which paths are actually validated. A global allowlist of known-bad paths can
 * be provided via {@link #setAllowlist(String...)} so that legacy issues in shared test assets don't break the build.
 */
public class ResourceValidator {

	public static final String CODE_MISSING = "MISSING";
	public static final String CODE_ENCODING = "ENCODING";
	public static final String CODE_MAGIC = "MAGIC";
	public static final String CODE_MALFORMED = "MALFORMED";
	public static final String CODE_REF = "REF";

	private static final Pattern PNG_EXT = Pattern.compile("\\.png$", Pattern.CASE_INSENSITIVE);
	private static final Pattern JPEG_EXT = Pattern.compile("\\.(jpg|jpeg)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern ETC1_EXT = Pattern.compile("\\.etc1$", Pattern.CASE_INSENSITIVE);
	private static final Pattern ZKTX_EXT = Pattern.compile("\\.zktx$", Pattern.CASE_INSENSITIVE);

	private static final Pattern FNT_EXT = Pattern.compile("\\.fnt$", Pattern.CASE_INSENSITIVE);
	private static final Pattern ATLAS_EXT = Pattern.compile("\\.(atlas|pack)$", Pattern.CASE_INSENSITIVE);
	private static final Pattern TMX_EXT = Pattern.compile("\\.tmx$", Pattern.CASE_INSENSITIVE);

	private static final Pattern FNT_PAGE = Pattern.compile("page\\s+id=\\d+\\s+file=\"([^\"]+)\"");
	private static final Pattern ATLAS_PAGE = Pattern.compile("^\\s*([^\\s].*\\.(png|jpg|jpeg|etc1|zktx))\\s*$", Pattern.CASE_INSENSITIVE);

	private final FileHandleResolver resolver;

	private @Null Pattern[] includePatterns;
	private @Null Pattern[] excludePatterns;
	private @Null ObjectSet<String> allowlist;

	public ResourceValidator (FileHandleResolver resolver) {
		this.resolver = resolver;
	}

	/** Set patterns (Java regex) that paths must match to be validated. When {@code null} or empty, all paths are included. */
	public void setIncludePatterns (String... patterns) {
		if (patterns == null || patterns.length == 0) {
			this.includePatterns = null;
		} else {
			this.includePatterns = new Pattern[patterns.length];
			for (int i = 0; i < patterns.length; i++) {
				this.includePatterns[i] = Pattern.compile(patterns[i]);
			}
		}
	}

	/** Set patterns (Java regex) that will cause a path to be skipped. Exclusion takes precedence over inclusion. */
	public void setExcludePatterns (String... patterns) {
		if (patterns == null || patterns.length == 0) {
			this.excludePatterns = null;
		} else {
			this.excludePatterns = new Pattern[patterns.length];
			for (int i = 0; i < patterns.length; i++) {
				this.excludePatterns[i] = Pattern.compile(patterns[i]);
			}
		}
	}

	/** Set an allowlist of paths (exact matches) that are always skipped. Useful for legacy issues in shared test assets. */
	public void setAllowlist (String... paths) {
		if (paths == null || paths.length == 0) {
			this.allowlist = null;
		} else {
			this.allowlist = new ObjectSet<>();
			for (String p : paths) {
				allowlist.add(normalizePath(p));
			}
		}
	}

	private String normalizePath (String path) {
		return path.replace('\\', '/');
	}

	private boolean isPathExcluded (String path) {
		String normalized = normalizePath(path);
		if (allowlist != null && allowlist.contains(normalized)) return true;
		if (excludePatterns != null) {
			for (Pattern p : excludePatterns) {
				if (p.matcher(normalized).find()) return true;
			}
		}
		if (includePatterns != null) {
			for (Pattern p : includePatterns) {
				if (p.matcher(normalized).find()) return false;
			}
			return true;
		}
		return false;
	}

	public Array<ResourceIssue> validate (String path) {
		return validate(path, true);
	}

	/** Runs all available checks against the resource at {@code path}.
	 * @param path the resource path, resolved via the configured {@link FileHandleResolver}.
	 * @param failOnError when {@code true}, throws {@link GdxRuntimeException} on the first {@link ResourceIssue.Severity#ERROR}
	 *           encountered.
	 * @return every issue found, in order of discovery. */
	public Array<ResourceIssue> validate (String path, boolean failOnError) {
		Array<ResourceIssue> issues = new Array<>();
		if (isPathExcluded(path)) {
			return issues;
		}
		FileHandle file = resolver.resolve(path);
		if (file == null || !file.exists()) {
			issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_MISSING, "Resource does not exist", path));
			failIfNeeded(issues, failOnError);
			return issues;
		}
		String lower = path.toLowerCase();
		if (PNG_EXT.matcher(lower).find() || JPEG_EXT.matcher(lower).find() || ETC1_EXT.matcher(lower).find()
			|| ZKTX_EXT.matcher(lower).find()) {
			validateImage(file, path, issues);
		} else if (FNT_EXT.matcher(lower).find()) {
			validateBitmapFont(file, path, issues);
		} else if (ATLAS_EXT.matcher(lower).find()) {
			validateAtlas(file, path, issues);
		} else if (TMX_EXT.matcher(lower).find()) {
			validateTiledMap(file, path, issues);
		}
		failIfNeeded(issues, failOnError);
		return issues;
	}

	private void failIfNeeded (Array<ResourceIssue> issues, boolean failOnError) {
		if (!failOnError) return;
		boolean hasError = false;
		for (int i = 0; i < issues.size; i++) {
			if (issues.get(i).severity == ResourceIssue.Severity.ERROR) {
				hasError = true;
				break;
			}
		}
		if (hasError) throw new ResourceValidationException(issues);
	}

	// --- image validation ----------------------------------------------------

	private void validateImage (FileHandle file, String path, Array<ResourceIssue> issues) {
		if (file.length() == 0) {
			issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_MALFORMED, "Image file is empty", path));
			return;
		}
		byte[] header = readHeader(file, 16);
		if (header == null) {
			issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_MALFORMED, "Unable to read image header", path));
			return;
		}
		String lower = path.toLowerCase();
		if (PNG_EXT.matcher(lower).find()) {
			if (!(header[0] == (byte)0x89 && header[1] == 0x50 && header[2] == 0x4E && header[3] == 0x47))
				issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_MAGIC, "PNG magic bytes do not match", path));
		} else if (JPEG_EXT.matcher(lower).find()) {
			if (!(header[0] == (byte)0xFF && header[1] == (byte)0xD8))
				issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_MAGIC, "JPEG magic bytes do not match", path));
		} else if (ETC1_EXT.matcher(lower).find()) {
			boolean pkm = header.length >= 6 && header[0] == 'P' && header[1] == 'K' && header[2] == 'M' && header[3] == ' '
				&& header[4] == '1' && header[5] == '0';
			boolean gzip = header.length >= 2 && (header[0] & 0xFF) == 0x1F && (header[1] & 0xFF) == 0x8B;
			if (!pkm && !gzip)
				issues.add(new ResourceIssue(ResourceIssue.Severity.WARNING, CODE_MAGIC,
					"ETC1 header does not match known PKM or gzip-compressed layout", path));
		} else if (ZKTX_EXT.matcher(lower).find()) {
			if (!(header[0] == 0x1F && (header[1] & 0xFF) == 0x8B))
				issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_MAGIC,
					"ZKTX gzip magic bytes do not match", path));
		}
	}

	private @Null byte[] readHeader (FileHandle file, int length) {
		try (InputStream in = file.read()) {
			byte[] buf = new byte[length];
			int total = 0;
			while (total < length) {
				int r = in.read(buf, total, length - total);
				if (r < 0) break;
				total += r;
			}
			if (total == 0) return null;
			if (total < length) {
				byte[] smaller = new byte[total];
				System.arraycopy(buf, 0, smaller, 0, total);
				return smaller;
			}
			return buf;
		} catch (Throwable ignored) {
			return null;
		}
	}

	// --- bitmap font validation ----------------------------------------------

	private void validateBitmapFont (FileHandle file, String path, Array<ResourceIssue> issues) {
		String[] lines = readTextLinesAndValidateEncoding(file, path, issues);
		if (lines == null) return;
		for (int i = 0; i < lines.length; i++) {
			String line = lines[i];
			Matcher m = FNT_PAGE.matcher(line);
			if (m.find()) {
				String image = m.group(1);
				FileHandle page = file.sibling(image);
				if (!page.exists()) {
					String suggestion = suggestPath(file, image);
					issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_REF,
						"Bitmap font references missing page image '" + image + "' (line " + (i + 1) + "). Suggested: " + suggestion,
						path, image));
				} else {
					validateImage(page, page.path(), issues);
				}
			}
		}
	}

	// --- texture atlas validation --------------------------------------------

	private void validateAtlas (FileHandle file, String path, Array<ResourceIssue> issues) {
		String[] lines = readTextLinesAndValidateEncoding(file, path, issues);
		if (lines == null) return;
		for (int i = 0; i < lines.length; i++) {
			String line = lines[i];
			Matcher m = ATLAS_PAGE.matcher(line);
			if (m.matches()) {
				String pageName = m.group(1);
				FileHandle page = file.sibling(pageName);
				if (!page.exists()) {
					String suggestion = suggestPath(file, pageName);
					issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_REF,
						"Atlas references missing page image '" + pageName + "' (line " + (i + 1) + "). Suggested: " + suggestion,
						path, pageName));
				} else {
					validateImage(page, page.path(), issues);
				}
			}
		}
	}

	// --- tiled map validation ------------------------------------------------

	private void validateTiledMap (FileHandle file, String path, Array<ResourceIssue> issues) {
		String text = readTextAndValidateEncoding(file, path, issues);
		if (text == null) return;
		try {
			XmlReader xml = new XmlReader();
			XmlReader.Element root = xml.parse(text);
			Array<FileHandle> deps = new Array<>();
			Array<String> depSources = new Array<>();
			Array<Integer> depLines = new Array<>();
			collectTmxDeps(file, root, deps, depSources, depLines, text);
			for (int i = 0; i < deps.size; i++) {
				FileHandle dep = deps.get(i);
				String source = depSources.get(i);
				int line = depLines.get(i);
				if (!dep.exists()) {
					String suggestion = suggestPath(file, source);
					String msg = "Tiled map references missing dependency '" + source + "' (line " + line + "). Suggested: "
						+ suggestion;
					issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_REF, msg, path, source));
				} else if (dep.name().toLowerCase().endsWith(".tsx")) {
					String tsxText = readTextAndValidateEncoding(dep, dep.path(), issues);
					if (tsxText != null) {
						XmlReader.Element tsxRoot = xml.parse(tsxText);
						Array<FileHandle> tsxDeps = new Array<>();
						Array<String> tsxDepSources = new Array<>();
						Array<Integer> tsxDepLines = new Array<>();
						collectTmxDeps(dep, tsxRoot, tsxDeps, tsxDepSources, tsxDepLines, tsxText);
						for (int j = 0; j < tsxDeps.size; j++) {
							FileHandle tsxDep = tsxDeps.get(j);
							String tsxSource = tsxDepSources.get(j);
							int tsxLine = tsxDepLines.get(j);
							if (!tsxDep.exists()) {
								String suggestion = suggestPath(dep, tsxSource);
								String msg = "Tileset references missing image '" + tsxSource + "' (line " + tsxLine
									+ "). Suggested: " + suggestion;
								issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_REF, msg, dep.path(), tsxSource));
							}
						}
					}
				}
			}
		} catch (Throwable t) {
			issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_MALFORMED,
				"Unable to parse TMX: " + t.getMessage(), path));
		}
	}

	private static int findLineForSource (String text, String source) {
		int idx = text.indexOf("source=\"" + source + "\"");
		if (idx < 0) return -1;
		int line = 1;
		for (int i = 0; i < idx && i < text.length(); i++) {
			if (text.charAt(i) == '\n') line++;
		}
		return line;
	}

	private static void collectTmxDeps (FileHandle file, XmlReader.Element root, Array<FileHandle> deps,
		Array<String> depSources, Array<Integer> depLines, String rawText) {
		for (int i = 0, n = root.getChildCount(); i < n; i++) {
			XmlReader.Element child = root.getChild(i);
			String name = child.getName();
			if ("tileset".equals(name)) {
				String source = child.getAttribute("source", null);
				if (source != null) {
					deps.add(file.sibling(source));
					depSources.add(source);
					depLines.add(findLineForSource(rawText, source));
				}
			} else if ("image".equals(name)) {
				String source = child.getAttribute("source", null);
				if (source != null) {
					deps.add(file.sibling(source));
					depSources.add(source);
					depLines.add(findLineForSource(rawText, source));
				}
			}
			collectTmxDeps(file, child, deps, depSources, depLines, rawText);
		}
	}

	// --- text helpers --------------------------------------------------------

	private @Null String[] readTextLinesAndValidateEncoding (FileHandle file, String path, Array<ResourceIssue> issues) {
		String text = readTextAndValidateEncoding(file, path, issues);
		if (text == null) return null;
		return text.split("\\r?\\n");
	}

	private @Null String readTextAndValidateEncoding (FileHandle file, String path, Array<ResourceIssue> issues) {
		try (InputStream in = file.read()) {
			byte[] bytes = com.badlogic.gdx.utils.StreamUtils.copyStreamToByteArray(in);
			if (isStrictlyUtf8(bytes)) {
				return new String(bytes, StandardCharsets.UTF_8);
			}
			if (bytes.length >= 2) {
				Charset cs = (bytes[0] == (byte)0xFE && bytes[1] == (byte)0xFF) ? StandardCharsets.UTF_16BE
					: (bytes[0] == (byte)0xFF && bytes[1] == (byte)0xFE) ? StandardCharsets.UTF_16LE : StandardCharsets.UTF_16;
				try {
					String decoded = new String(bytes, cs);
					issues.add(new ResourceIssue(ResourceIssue.Severity.WARNING, CODE_ENCODING,
						"Resource is encoded in " + cs.name() + "; UTF-8 is recommended for cross-platform portability", path));
					return decoded;
				} catch (Throwable ignored) {
				}
			}
			issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_ENCODING,
				"Resource encoding is neither UTF-8 nor UTF-16; cannot validate contents", path));
			return null;
		} catch (Throwable t) {
			issues.add(new ResourceIssue(ResourceIssue.Severity.ERROR, CODE_MALFORMED,
				"Unable to read resource: " + t.getMessage(), path));
			return null;
		}
	}

	/** Best-effort UTF-8 conformance check equivalent to using a strict {@code UTF-8} decoder. */
	static boolean isStrictlyUtf8 (byte[] bytes) {
		int i = 0;
		while (i < bytes.length) {
			int b = bytes[i] & 0xFF;
			if (b < 0x80) {
				i++;
			} else if ((b & 0xE0) == 0xC0) {
				if (i + 1 >= bytes.length) return false;
				if ((bytes[i + 1] & 0xC0) != 0x80) return false;
				int cp = ((b & 0x1F) << 6) | (bytes[i + 1] & 0x3F);
				if (cp < 0x80) return false;
				i += 2;
			} else if ((b & 0xF0) == 0xE0) {
				if (i + 2 >= bytes.length) return false;
				if ((bytes[i + 1] & 0xC0) != 0x80) return false;
				if ((bytes[i + 2] & 0xC0) != 0x80) return false;
				int cp = ((b & 0x0F) << 12) | ((bytes[i + 1] & 0x3F) << 6) | (bytes[i + 2] & 0x3F);
				if (cp < 0x800) return false;
				if (cp >= 0xD800 && cp <= 0xDFFF) return false;
				i += 3;
			} else if ((b & 0xF8) == 0xF0) {
				if (i + 3 >= bytes.length) return false;
				if ((bytes[i + 1] & 0xC0) != 0x80) return false;
				if ((bytes[i + 2] & 0xC0) != 0x80) return false;
				if ((bytes[i + 3] & 0xC0) != 0x80) return false;
				int cp = ((b & 0x07) << 18) | ((bytes[i + 1] & 0x3F) << 12) | ((bytes[i + 2] & 0x3F) << 6) | (bytes[i + 3] & 0x3F);
				if (cp < 0x10000 || cp > 0x10FFFF) return false;
				i += 4;
			} else {
				return false;
			}
		}
		return true;
	}

	/** Produces a human-readable suggestion for where a missing dependency might be located, based on siblings and common
	 * subdirectories. */
	private String suggestPath (FileHandle referrer, String missing) {
		FileHandle parent = referrer.parent();
		if (parent != null) {
			for (FileHandle sib : parent.list()) {
				if (sib.isDirectory()) {
					FileHandle candidate = sib.child(missing);
					if (candidate.exists()) {
						return parent.name() + "/" + sib.name() + "/" + missing;
					}
				}
			}
		}
		return "check that '" + missing + "' exists alongside " + referrer.name();
	}

	// --- CLI entrypoint ------------------------------------------------------

	public static void main (String[] args) {
		if (args.length < 1) {
			System.err.println("Usage: ResourceValidator [--include regex] [--exclude regex] [--allowlist path] <assets-dir> [<assets-dir> ...]");
			System.exit(2);
		}
		ResourceValidator validator = new ResourceValidator(new FileHandleResolver() {
			@Override
			public FileHandle resolve (String fileName) {
				return new FileHandle(fileName);
			}
		});

		Array<String> roots = new Array<>();
		Array<String> includes = new Array<>();
		Array<String> excludes = new Array<>();
		Array<String> allowlist = new Array<>();

		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			if ("--include".equals(arg) && i + 1 < args.length) {
				includes.add(args[++i]);
			} else if ("--exclude".equals(arg) && i + 1 < args.length) {
				excludes.add(args[++i]);
			} else if ("--allowlist".equals(arg) && i + 1 < args.length) {
				allowlist.add(args[++i]);
			} else {
				roots.add(arg);
			}
		}
		if (roots.size == 0) {
			System.err.println("No asset directories provided.");
			System.exit(2);
		}
		if (includes.size > 0) validator.setIncludePatterns(includes.toArray(String.class));
		if (excludes.size > 0) validator.setExcludePatterns(excludes.toArray(String.class));
		if (allowlist.size > 0) validator.setAllowlist(allowlist.toArray(String.class));

		int errors = 0;
		for (String root : roots) {
			FileHandle rootHandle = new FileHandle(root);
			if (!rootHandle.exists() || !rootHandle.isDirectory()) {
				System.err.println("[ERROR] " + CODE_MISSING + ": directory not found: " + root);
				errors++;
				continue;
			}
			errors += scan(validator, rootHandle);
		}
		if (errors > 0) System.exit(1);
	}

	private static int scan (ResourceValidator validator, FileHandle current) {
		int errors = 0;
		for (FileHandle child : current.list()) {
			if (child.isDirectory()) {
				errors += scan(validator, child);
				continue;
			}
			String name = child.name().toLowerCase();
			if (!name.endsWith(".png") && !name.endsWith(".jpg") && !name.endsWith(".jpeg") && !name.endsWith(".etc1")
				&& !name.endsWith(".zktx") && !name.endsWith(".fnt") && !name.endsWith(".atlas") && !name.endsWith(".pack")
				&& !name.endsWith(".tmx")) {
				continue;
			}
			try {
				Array<ResourceIssue> issues = validator.validate(child.path(), false);
				for (ResourceIssue issue : issues) {
					System.out.println(issue);
					if (issue.severity == ResourceIssue.Severity.ERROR) errors++;
				}
			} catch (Throwable t) {
				System.out.println("[ERROR] " + CODE_MALFORMED + ": " + t.getMessage() + " (resource=" + child.path() + ")");
				errors++;
			}
		}
		return errors;
	}
}
