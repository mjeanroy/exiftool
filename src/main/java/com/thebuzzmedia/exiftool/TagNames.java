/*
 * Copyright 2011 The Buzz Media, LLC
 * Copyright 2015-2026 Mickael Jeanroy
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
 */

package com.thebuzzmedia.exiftool;

import java.util.regex.Pattern;

/// Validation of tag names, before they are sent to `exiftool`.
///
/// A tag is sent to `exiftool` as a `-TAG` (read) or `-TAG=VALUE` (write) argument. `exiftool` gives a
/// special meaning to many arguments of this form, so a tag name is only accepted if `exiftool` reads it
/// as a tag name, and nothing else:
///
/// - It must use the tag name syntax: letters, digits, `_`, the `*` and `?` wildcards, `-` and `:`
///   (group and language separators, not as first or last character), and an optional `#` suffix
///   (numeric value). This rejects, for example, `<` and `=` (tag copy and assignment), `$` (advanced
///   formatting expressions, evaluated as Perl code), white spaces, or a leading `-`.
/// - It must not be read by `exiftool` as one of its options (such as `if`, `o` or `w`): a single
///   character (except `*`) is always read as an option, and option names are listed below.
///
/// The option names come from the `exiftool` command line parser (version 13.68), with the same case
/// sensitivity: a name matching one of them has always been read as an option, never as a tag.
final class TagNames {

	/// Tag name syntax.
	private static final Pattern SYNTAX = Pattern.compile(
			"[A-Za-z0-9_*?](?:[A-Za-z0-9_*?:-]*[A-Za-z0-9_*?])?#?"
	);

	/// Options of the `exiftool` command line, matched without case sensitivity.
	private static final Pattern OPTIONS = Pattern.compile(String.join("|",
			"list(?:[wfrdx]|wf|g\\d*|geo)?",
			"ver",
			"(?:all|add)?tagsfromfile",
			"duplicates",
			"api",
			"arg(?:s|format)",
			"b(?:inary)?",
			"c(?:oordformat)?",
			"charset",
			"config",
			"csv",
			"j(?:son)?",
			"csvdelim",
			"dateformat",
			"decimal",
			"diff",
			"delete_original",
			"list_dir",
			"composite",
			"escapehtml",
			"eh",
			"ec",
			"escapec",
			"ex",
			"escapexml",
			"echo\\d?",
			"(?:ee|extractembedded)\\d*",
			"efile\\d*",
			"ext(?:ension)?",
			"forceprint",
			"fixbase[-+]?\\d*",
			"fast\\d*",
			"file\\d+",
			"fileorder\\d*",
			"globaltimeshift",
			"g(?:roupheadings|roupnames)?[\\d:]*",
			"geotag",
			"htmlformat",
			"hex",
			"htmldump(?:[-+]?\\d+)?",
			"i(?:gnore)?",
			"if\\d*",
			"k",
			"pause",
			"long",
			"latin",
			"lang",
			"listitem",
			"m",
			"ignoreminorerrors",
			"n",
			"printconv",
			"nop",
			"o(?:ut)?-?",
			"overwrite_original",
			"overwrite_original_in_place",
			"plot",
			"printformat-?",
			"preserve",
			"password",
			"progress\\d*(?::.*)?",
			"purge\\d*",
			"q(?:uiet)?",
			"r(?:ecurse)?",
			"require",
			"restore_original",
			"veryshort",
			"s(?:hort)?\\d*",
			"scanforxmp",
			"sep(?:arator)?",
			"sort",
			"srcfile",
			"stay_open",
			"struct",
			"table",
			"u(?:nknown2?)?",
			"use",
			"userparam",
			"v(?:erbose)?\\d*",
			"w",
			"textout",
			"tagout",
			"wext",
			"tagoutext",
			"wm",
			"writemode",
			"exclude",
			"xmlformat",
			"php",
			"z(?:ip)?",
			"execute\\d*",
			"common_args"
	), Pattern.CASE_INSENSITIVE);

	/// Options of the `exiftool` command line, matched with case sensitivity.
	private static final Pattern CASE_SENSITIVE_OPTIONS = Pattern.compile(String.join("|",
			"F[-+]?\\d*",
			"p-?",
			"t(?:ab)?"
	));

	// Ensure non instantiation.
	private TagNames() {
	}

	/// Check if given tag name can be safely sent to `exiftool`.
	///
	/// @param name Tag name.
	/// @return `true` if the tag name is valid, `false` otherwise.
	static boolean isValid(String name) {
		if (name == null || !SYNTAX.matcher(name).matches()) {
			return false;
		}

		// A single character, other than "*", is always read as an option by exiftool.
		if (name.length() == 1) {
			return name.equals("*");
		}

		return !OPTIONS.matcher(name).matches() && !CASE_SENSITIVE_OPTIONS.matcher(name).matches();
	}

	/// Get the name of given tag, ensuring it can be safely sent to `exiftool`.
	///
	/// @param tag The tag.
	/// @return The tag name.
	/// @throws IllegalArgumentException If the tag name is not valid.
	static String checkName(Tag tag) {
		String name = tag.getName();
		if (!isValid(name)) {
			// Do not add the name to the message: it may come from untrusted input.
			throw new IllegalArgumentException(
					"Invalid tag name: a tag name may only contain letters, digits, '_', '*', '?', " +
					"'-' and ':' (not as first or last character), and an optional '#' suffix, " +
					"and must not be an exiftool option"
			);
		}

		return name;
	}
}
