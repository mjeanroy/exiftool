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

/// A [Tag] is a value that can be easily extracted from images with
/// an external install of ExifTool.
///
/// A tag can be easily parsed to a valid value
/// using the [#parse(String)] hint from each [Tag].
/// Using this method allows anyone to convert a string value to the correct
/// data format.
///
/// Implementations should not make an attempt at converting the value automatically
/// in case the caller decides they would prefer tag values returned in
/// [com.thebuzzmedia.exiftool.core.StandardFormat#HUMAN_READABLE] format and
/// to avoid any compatibility issues with future versions of ExifTool if a
/// tag's return value is changed.
///
/// This approach to leaving returned tag values as strings until
/// the caller decides they want to parse them is a safer and more robust
/// approach.
///
/// The types provided by each tag are merely a hint based on the
/// [ExifTool Tag Guide](https://exiftool.org/TagNames/index.html)
/// by Phil Harvey; the caller is free to parse or process the returned [String] values
/// any way they wish.
///
/// @author Riyad Kalla (software@thebuzzmedia.com)
/// @author Mickael Jeanroy
/// @since 1.1
public interface Tag {

	/// Used to get the name of the tag (e.g. "Orientation", "ISO", etc.).
	/// This is the value actually used to invoke the tool.
	///
	/// The name may be prefixed by group names (e.g. "EXIF:Orientation") and may contain the `*`
	/// and `?` wildcards. To be sent to `exiftool`, it must only contain letters, digits, `_`,
	/// `*`, `?`, `-` and `:` (`-` and `:` not as first or last character), with an optional `#`
	/// suffix, and must not be the name of an `exiftool` option (such as `if`): otherwise, it is
	/// rejected with an [IllegalArgumentException].
	///
	/// @return Name of the tag.
	String getName();

	/// Used to get the display name of the tag, which is the actual name printed
	/// by the tool on stdout.
	/// For simple tags this is equivalent to value returned by `getName`.
	///
	/// @since 2.4.0
	/// @return Display name of the tag.
	String getDisplayName();

	/// Parse given tag to the correct data format.
	///
	/// @param value Tag Value.
	/// @param <T> Type of returned value.
	/// @return Data associated with the tag.
	<T> T parse(String value);
}
