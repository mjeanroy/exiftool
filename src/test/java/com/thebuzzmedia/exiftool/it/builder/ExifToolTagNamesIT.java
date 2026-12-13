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
import com.thebuzzmedia.exiftool.core.StandardOptions;
import com.thebuzzmedia.exiftool.core.UnspecifiedTag;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.File;
import java.nio.file.Files;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.Stream;

import static com.thebuzzmedia.exiftool.tests.FileTestUtils.copy;
import static com.thebuzzmedia.exiftool.tests.TestConstants.EXIF_TOOL;
import static java.util.Arrays.asList;
import static java.util.Collections.singletonList;
import static java.util.Collections.singletonMap;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/// Check that a tag name can never be read by exiftool as anything else than a tag name,
/// whatever the execution strategy.
class ExifToolTagNamesIT {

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
	void it_should_reject_tag_copy_expression_on_read(String name, Supplier<ExifToolBuilder> builder, @TempDir File tmpFolder) throws Exception {
		File image = copy(IMAGE, tmpFolder);
		byte[] original = Files.readAllBytes(image.toPath());
		File marker = new File(tmpFolder, "marker");
		String markerPath = marker.getAbsolutePath().replace('\\', '/');

		// Without validation, exiftool evaluates the Perl expression, and writes the image.
		Tag tag = new UnspecifiedTag("Comment<x ${FileName;open(my $f, '>', '" + markerPath + "')}");

		try (ExifTool exifTool = builder.get().withPath(EXIF_TOOL.getAbsolutePath()).build()) {
			assertThatThrownBy(() -> exifTool.getImageMeta(image, singletonList(tag)))
					.isInstanceOf(IllegalArgumentException.class)
					.hasMessageStartingWith("Invalid tag name");
		}

		assertThat(marker).doesNotExist();
		assertThat(Files.readAllBytes(image.toPath())).isEqualTo(original);
		assertThat(tmpFolder.list()).containsExactly(image.getName());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("builders")
	void it_should_reject_option_names(String name, Supplier<ExifToolBuilder> builder, @TempDir File tmpFolder) throws Exception {
		File image = copy(IMAGE, tmpFolder);

		try (ExifTool exifTool = builder.get().withPath(EXIF_TOOL.getAbsolutePath()).build()) {
			// Without validation, "-w" makes exiftool write a text file next to the image.
			assertThatThrownBy(() -> exifTool.getImageMeta(image, asList(new UnspecifiedTag("w"), new UnspecifiedTag("Make"))))
					.isInstanceOf(IllegalArgumentException.class);

			assertThatThrownBy(() -> exifTool.setImageMeta(image, singletonMap(new UnspecifiedTag("if"), "1")))
					.isInstanceOf(IllegalArgumentException.class);
		}

		assertThat(tmpFolder.list()).containsExactly(image.getName());
	}

	@ParameterizedTest(name = "{0}")
	@MethodSource("builders")
	void it_should_write_tags_with_group(String name, Supplier<ExifToolBuilder> builder, @TempDir File tmpFolder) throws Exception {
		File image = copy(IMAGE, tmpFolder);
		ExifToolOptions options = StandardOptions.builder().withOverwriteOriginal().build();

		try (ExifTool exifTool = builder.get().withPath(EXIF_TOOL.getAbsolutePath()).build()) {
			exifTool.setImageMeta(image, options, singletonMap(new UnspecifiedTag("XMP-dc:Title"), "Hello"));

			Map<Tag, String> meta = exifTool.getImageMeta(image, singletonList(new UnspecifiedTag("Title")));
			assertThat(meta).containsEntry(new UnspecifiedTag("Title"), "Hello");
		}
	}
}
