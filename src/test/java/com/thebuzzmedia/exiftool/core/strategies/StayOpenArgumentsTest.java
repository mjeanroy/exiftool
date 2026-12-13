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
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StayOpenArgumentsTest {

	@Test
	void it_should_not_escape_plain_arguments() {
		assertThat(StayOpenArguments.needsEscaping("-S")).isFalse();
		assertThat(StayOpenArguments.needsEscaping("-execute")).isFalse();
		assertThat(StayOpenArguments.needsEscaping("-Comment=Hello World")).isFalse();
		assertThat(StayOpenArguments.needsEscaping("-Comment=#hashtag")).isFalse();
		assertThat(StayOpenArguments.needsEscaping("-Comment=trailing ")).isFalse();
		assertThat(StayOpenArguments.needsEscaping("/tmp/image.jpg")).isFalse();
		assertThat(StayOpenArguments.needsEscaping("C:\\images\\image.jpg")).isFalse();
		assertThat(StayOpenArguments.needsEscaping("%Y:%m:%d")).isFalse();
	}

	@Test
	void it_should_escape_arguments_with_line_breaks() {
		assertThat(StayOpenArguments.needsEscaping("-Comment=a\nb")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("-Comment=a\rb")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("-Comment=a\r\nb")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("-Comment=a\n")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("/tmp/evil\n-if\n1.jpg")).isTrue();
	}

	@Test
	void it_should_escape_arguments_ignored_or_altered_by_exiftool() {
		assertThat(StayOpenArguments.needsEscaping("")).isTrue();
		assertThat(StayOpenArguments.needsEscaping(" ")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("#")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("#[CSTR]value")).isTrue();
		assertThat(StayOpenArguments.needsEscaping(" value")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("\tvalue")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("\u000Bvalue")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("\fvalue")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("\u00A0value")).isTrue();
		assertThat(StayOpenArguments.needsEscaping("\u0000value")).isTrue();
	}

	@Test
	void it_should_escape_argument() {
		assertThat(StayOpenArguments.escape("")).isEqualTo("#[CSTR]");
		assertThat(StayOpenArguments.escape("#value")).isEqualTo("#[CSTR]#value");
		assertThat(StayOpenArguments.escape(" value")).isEqualTo("#[CSTR] value");
		assertThat(StayOpenArguments.escape("a\nb")).isEqualTo("#[CSTR]a\\nb");
		assertThat(StayOpenArguments.escape("a\r\nb")).isEqualTo("#[CSTR]a\\r\\nb");
		assertThat(StayOpenArguments.escape("a\\nb")).isEqualTo("#[CSTR]a\\\\nb");
		assertThat(StayOpenArguments.escape("C:\\dir\nx")).isEqualTo("#[CSTR]C:\\\\dir\\nx");
		assertThat(StayOpenArguments.escape("\t\"'$")).isEqualTo("#[CSTR]\t\"'$");
	}

	@Test
	void it_should_never_produce_line_breaks() {
		String escaped = StayOpenArguments.escape("\n\r\n-if\r\nevil()\n\n");
		assertThat(escaped).doesNotContain("\n").doesNotContain("\r");
	}

	@Test
	void it_should_check_if_escaping_is_supported() {
		assertThat(StayOpenArguments.isEscapingSupported(new Version("8.36"))).isFalse();
		assertThat(StayOpenArguments.isEscapingSupported(new Version("11.08"))).isFalse();
		assertThat(StayOpenArguments.isEscapingSupported(new Version("12.25"))).isFalse();
		assertThat(StayOpenArguments.isEscapingSupported(new Version("12.26"))).isTrue();
		assertThat(StayOpenArguments.isEscapingSupported(new Version("12.30"))).isTrue();
		assertThat(StayOpenArguments.isEscapingSupported(new Version("13.68"))).isTrue();
	}
}
