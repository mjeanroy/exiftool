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

package com.thebuzzmedia.exiftool.core.strategies;

import com.thebuzzmedia.exiftool.Version;

/// Encode arguments sent to an `exiftool` process started with `-stay_open True -@ -`.
///
/// In this mode, `exiftool` reads its arguments from standard input as an argument file:
/// each line is one argument. A plain line is not a safe container for any argument:
///
/// - A line break inside an argument would split it into several arguments, letting
///   the end of the argument be read as new `exiftool` options.
/// - Leading white space is removed, and an empty line, or a line starting with `#`,
///   is ignored: the following arguments would then shift by one position.
///
/// Such arguments are written with the `#[CSTR]` prefix: `exiftool` reads the rest of
/// the line as a C string, so that line breaks can be escaped and the whole value is
/// kept as a single argument.
final class StayOpenArguments {

	/// Prefix of an argument file line that must be read as a C string.
	private static final String CSTR_PREFIX = "#[CSTR]";

	/// Minimum version of `exiftool` with the current decoding of `#[CSTR]` lines.
	///
	/// The `#[CSTR]` prefix was added in 11.07 (and supported with `-stay_open` since 11.08),
	/// but the decoding of escaped characters changed in 12.26.
	private static final Version V12_26 = new Version("12.26");

	// Ensure non instantiation.
	private StayOpenArguments() {
	}

	/// Check if given argument must be escaped to be read by `exiftool` as exactly one argument,
	/// with its exact value.
	///
	/// @param argument Argument.
	/// @return `true` if the argument must be escaped, `false` otherwise.
	static boolean needsEscaping(String argument) {
		if (argument.isEmpty()) {
			return true;
		}

		char first = argument.charAt(0);
		if (first == '#' || first <= ' ' || Character.isWhitespace(first) || Character.isSpaceChar(first)) {
			return true;
		}

		return argument.indexOf('\n') >= 0 || argument.indexOf('\r') >= 0;
	}

	/// Check if given `exiftool` version can decode escaped arguments.
	///
	/// @param version The `exiftool` version.
	/// @return `true` if escaped arguments are supported, `false` otherwise.
	static boolean isEscapingSupported(Version version) {
		return V12_26.compareTo(version) <= 0;
	}

	/// Escape given argument as a `#[CSTR]` argument file line.
	///
	/// The returned value never contains a line break.
	///
	/// @param argument Argument.
	/// @return The escaped argument.
	static String escape(String argument) {
		StringBuilder sb = new StringBuilder(CSTR_PREFIX.length() + argument.length() + 8);
		sb.append(CSTR_PREFIX);

		for (int i = 0; i < argument.length(); i++) {
			char c = argument.charAt(i);
			if (c == '\\') {
				sb.append("\\\\");
			}
			else if (c == '\n') {
				sb.append("\\n");
			}
			else if (c == '\r') {
				sb.append("\\r");
			}
			else {
				sb.append(c);
			}
		}

		return sb.toString();
	}
}
