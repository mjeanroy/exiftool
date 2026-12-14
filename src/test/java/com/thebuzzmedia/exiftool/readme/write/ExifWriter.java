package com.thebuzzmedia.exiftool.readme.write;

import com.thebuzzmedia.exiftool.ExifTool;
import com.thebuzzmedia.exiftool.ExifToolBuilder;
import com.thebuzzmedia.exiftool.Tag;
import com.thebuzzmedia.exiftool.core.StandardTag;

import java.io.File;
import java.util.HashMap;
import java.util.Map;

public class ExifWriter {
	public static void write(File image, String artist, String copyright) throws Exception {
		Map<Tag, String> tags = new HashMap<>();
		tags.put(StandardTag.ARTIST, artist);
		tags.put(StandardTag.COPYRIGHT, copyright);

		try (ExifTool exifTool = new ExifToolBuilder().build()) {
			exifTool.setImageMeta(image, tags);
		}
	}

	public static void main(String[] args) throws Exception {
		write(new File(args[0]), args[1], args[2]);
	}
}
