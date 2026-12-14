package com.thebuzzmedia.exiftool.readme.basic;

import com.thebuzzmedia.exiftool.ExifTool;
import com.thebuzzmedia.exiftool.ExifToolBuilder;
import com.thebuzzmedia.exiftool.Tag;
import com.thebuzzmedia.exiftool.core.StandardTag;

import java.io.File;
import java.util.Arrays;
import java.util.Map;

public class ExifParser {
	public static Map<Tag, String> parse(File image) throws Exception {
		// By default, the `exiftool` executable is looked up on the PATH: use the
		// `exiftool.path` system property, or the `withPath` method, to change it.
		try (ExifTool exifTool = new ExifToolBuilder().build()) {
			return exifTool.getImageMeta(image, Arrays.asList(
					StandardTag.ISO,
					StandardTag.X_RESOLUTION,
					StandardTag.Y_RESOLUTION
			));

		}
	}

	public static void main(String[] args) throws Exception {
		for (String image : args) {
			System.out.println("Tags: " + ExifParser.parse(new File(image)));
		}
	}
}
