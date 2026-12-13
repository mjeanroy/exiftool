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

import com.thebuzzmedia.exiftool.core.NonConvertedTag;
import com.thebuzzmedia.exiftool.core.StandardTag;
import com.thebuzzmedia.exiftool.core.UnspecifiedTag;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TagNamesTest {

	@Test
	void it_should_accept_standard_tags() {
		for (StandardTag tag : StandardTag.values()) {
			assertThat(TagNames.isValid(tag.getName())).as(tag.getName()).isTrue();
			assertThat(TagNames.isValid(NonConvertedTag.of(tag).getName())).as(tag.getName() + "#").isTrue();
		}
	}

	@Test
	void it_should_accept_tag_names() {
		assertThat(TagNames.isValid("All")).isTrue();
		assertThat(TagNames.isValid("*")).isTrue();
		assertThat(TagNames.isValid("Make")).isTrue();
		assertThat(TagNames.isValid("Make#")).isTrue();
		assertThat(TagNames.isValid("EXIF:Make")).isTrue();
		assertThat(TagNames.isValid("1IFD0:Make")).isTrue();
		assertThat(TagNames.isValid("XMP-dc:Title-fr")).isTrue();
		assertThat(TagNames.isValid("XMP:All")).isTrue();
		assertThat(TagNames.isValid("ICC_Profile:*")).isTrue();
		assertThat(TagNames.isValid("*Date*")).isTrue();
		assertThat(TagNames.isValid("Date?ime")).isTrue();
		assertThat(TagNames.isValid("GPSLatitude")).isTrue();
	}

	@Test
	void it_should_accept_option_names_with_a_group() {
		// A group prefix makes exiftool read the name as a tag.
		assertThat(TagNames.isValid("All:if")).isTrue();
		assertThat(TagNames.isValid("EXIF:w")).isTrue();
	}

	@Test
	void it_should_accept_names_matching_case_sensitive_options_with_another_case() {
		assertThat(TagNames.isValid("Tab")).isTrue();
		assertThat(TagNames.isValid("TAB")).isTrue();
		assertThat(TagNames.isValid("f12")).isTrue();
		assertThat(TagNames.isValid("P-")).isFalse(); // Trailing "-" is never valid.
	}

	@Test
	void it_should_reject_invalid_syntax() {
		assertThat(TagNames.isValid(null)).isFalse();
		assertThat(TagNames.isValid("")).isFalse();
		assertThat(TagNames.isValid("-")).isFalse();
		assertThat(TagNames.isValid("-Make")).isFalse();
		assertThat(TagNames.isValid("Make-")).isFalse();
		assertThat(TagNames.isValid(":Make")).isFalse();
		assertThat(TagNames.isValid("Make:")).isFalse();
		assertThat(TagNames.isValid("#Make")).isFalse();
		assertThat(TagNames.isValid("Make##")).isFalse();
		assertThat(TagNames.isValid("Ma#ke")).isFalse();
		assertThat(TagNames.isValid("Make Model")).isFalse();
		assertThat(TagNames.isValid(" Make")).isFalse();
		assertThat(TagNames.isValid("Make\n")).isFalse();
		assertThat(TagNames.isValid("Make\n-if\n1")).isFalse();
		assertThat(TagNames.isValid("Make.x")).isFalse();
		assertThat(TagNames.isValid("Make+")).isFalse();
		assertThat(TagNames.isValid("@")).isFalse();
		assertThat(TagNames.isValid("Maké")).isFalse();
	}

	@Test
	void it_should_reject_tag_copy_and_assignment() {
		assertThat(TagNames.isValid("Comment=value")).isFalse();
		assertThat(TagNames.isValid("Comment<Make")).isFalse();
		assertThat(TagNames.isValid("Comment<=/etc/passwd")).isFalse();
		assertThat(TagNames.isValid("Comment<x ${FileName;system('id')}")).isFalse();
		assertThat(TagNames.isValid("${FileName}")).isFalse();
		assertThat(TagNames.isValid("Keywords+")).isFalse();
		assertThat(TagNames.isValid("Keywords^")).isFalse();
	}

	@Test
	void it_should_reject_single_characters() {
		assertThat(TagNames.isValid("A")).isFalse();
		assertThat(TagNames.isValid("a")).isFalse();
		assertThat(TagNames.isValid("?")).isFalse();
		assertThat(TagNames.isValid("1")).isFalse();
		assertThat(TagNames.isValid("_")).isFalse();
	}

	@Test
	void it_should_reject_option_names() {
		String[] options = {
				"if", "IF", "If", "if2", "w", "o", "out", "api", "execute", "execute3", "stay_open", "Stay_Open",
				"tagsFromFile", "addTagsFromFile", "allTagsFromFile", "config", "common_args", "userParam",
				"srcfile", "fileOrder", "fileOrder2", "geotag", "password", "charset", "lang", "use", "require",
				"dateFormat", "coordFormat", "c", "sep", "separator", "p", "printFormat", "textout", "tagout",
				"wext", "tagoutext", "writeMode", "wm", "exclude", "x", "ext", "extension", "csv", "json", "j",
				"csvDelim", "list", "listw", "listg1", "listgeo", "list_dir", "ver", "duplicates", "args",
				"argFormat", "binary", "b", "decimal", "diff", "delete_original", "composite", "escapeHTML", "eh",
				"ec", "escapeC", "ex", "escapeXML", "echo", "echo3", "ee", "ee2", "extractEmbedded",
				"extractEmbedded3", "efile", "efile3", "forcePrint", "fixBase", "fixBase-12", "F12", "F-12",
				"fast", "fast2", "file1", "globalTimeShift", "g", "g1", "g1:2", "groupHeadings", "groupNames2",
				"htmlFormat", "hex", "htmlDump", "htmlDump-12", "ignore", "i", "k", "pause", "long", "latin",
				"listItem", "ignoreMinorErrors", "printConv", "nop", "overwrite_original",
				"overwrite_original_in_place", "plot", "preserve", "progress", "progress10", "progress10:title",
				"purge", "purge2", "quiet", "q", "recurse", "r", "restore_original", "veryShort", "short",
				"short2", "s3", "scanForXMP", "sort", "struct", "table", "unknown", "unknown2", "u", "verbose",
				"verbose3", "v2", "xmlFormat", "php", "zip", "tab"
		};

		for (String option : options) {
			assertThat(TagNames.isValid(option)).as(option).isFalse();
		}
	}

	@Test
	void it_should_check_tag_name() {
		assertThat(TagNames.checkName(StandardTag.MAKE)).isEqualTo("Make");
		assertThat(TagNames.checkName(new UnspecifiedTag("EXIF:Make"))).isEqualTo("EXIF:Make");
	}

	@Test
	void it_should_fail_with_invalid_tag_name_without_leaking_it() {
		UnspecifiedTag tag = new UnspecifiedTag("Comment<x ${FileName;evil()}");
		assertThatThrownBy(() -> TagNames.checkName(tag))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageStartingWith("Invalid tag name")
				.hasMessageNotContaining("evil");
	}
}
