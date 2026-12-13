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

package com.thebuzzmedia.exiftool.it.builder;

import com.thebuzzmedia.exiftool.ExifTool;
import com.thebuzzmedia.exiftool.ExifToolBuilder;
import com.thebuzzmedia.exiftool.ExifToolOptions;
import com.thebuzzmedia.exiftool.Tag;
import com.thebuzzmedia.exiftool.core.StandardFormat;
import com.thebuzzmedia.exiftool.core.StandardOptions;
import com.thebuzzmedia.exiftool.core.StandardTag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.File;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static com.thebuzzmedia.exiftool.tests.FileTestUtils.copy;
import static com.thebuzzmedia.exiftool.tests.TestConstants.EXIF_TOOL;
import static java.util.Collections.singletonList;
import static java.util.Collections.singletonMap;
import static org.assertj.core.api.Assertions.assertThat;

/// Check that each argument is read by exiftool as exactly one argument, with its exact value,
/// whatever the execution strategy.
class ExifToolArgumentsIT {

	private static final File IMAGE = new File("src/test/resources/images/nikon-d90-audi.jpg");

	static Stream<Arguments> builders() {
		Supplier<ExifToolBuilder> defaultBuilder = ExifToolBuilder::new;
		Supplier<ExifToolBuilder> stayOpenBuilder = () -> new ExifToolBuilder().enableStayOpen();
		Supplier<ExifToolBuilder> poolBuilder = () -> new ExifToolBuilder().withPoolSize(2);
		return Stream.of(
				Arguments.of("default", defaultBuilder),
				Arguments.of("stay_open", stayOpenBuilder),
				Arguments.of("pool", poolBuilder)
		);
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("builders")
	void it_should_write_tag_values_with_line_breaks_as_a_single_argument(String name, Supplier<ExifToolBuilder> builder, @TempDir File tmpFolder) throws Exception {
		File image = copy(IMAGE, tmpFolder);
		File marker = new File(tmpFolder, "marker");
		String markerPath = marker.getAbsolutePath().replace('\\', '/');

		// If the line breaks were not escaped, exiftool would read "-if" as an option and evaluate
		// the next line as a Perl expression, creating the marker file.
		String value = "line1\n-if\nopen(my $f, '>', '" + markerPath + "') || 1\r\n#line3\n C:\\dir";
		ExifToolOptions options = StandardOptions.builder()
				.withFormat(StandardFormat.HUMAN_READABLE)
				.withOverwriteOriginal()
				.build();

		try (ExifTool exifTool = builder.get().withPath(EXIF_TOOL.getAbsolutePath()).build()) {
			exifTool.setImageMeta(image, options, singletonMap(StandardTag.COMMENT, value));

			assertThat(marker).doesNotExist();

			// exiftool prints control characters (such as line breaks) as '.'
			Map<Tag, String> meta = exifTool.getImageMeta(image, options, singletonList(StandardTag.COMMENT));
			assertThat(meta).containsEntry(StandardTag.COMMENT, value.replace('\r', '.').replace('\n', '.'));
		}
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("builders")
	void it_should_keep_option_values_starting_with_hash(String name, Supplier<ExifToolBuilder> builder) throws Exception {
		ExifToolOptions options = StandardOptions.builder()
				.withFormat(StandardFormat.HUMAN_READABLE)
				.withDateFormat("#%Y")
				.build();

		try (ExifTool exifTool = builder.get().withPath(EXIF_TOOL.getAbsolutePath()).build()) {
			Map<Tag, String> meta = exifTool.getImageMeta(IMAGE, options, singletonList(StandardTag.DATE_TIME_ORIGINAL));
			assertThat(meta).containsEntry(StandardTag.DATE_TIME_ORIGINAL, "#2010");
		}
	}
}
