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

import com.thebuzzmedia.exiftool.Scheduler;
import com.thebuzzmedia.exiftool.Version;
import com.thebuzzmedia.exiftool.process.Command;
import com.thebuzzmedia.exiftool.process.CommandExecutor;
import com.thebuzzmedia.exiftool.process.CommandProcess;
import com.thebuzzmedia.exiftool.process.CommandResult;
import com.thebuzzmedia.exiftool.process.OutputHandler;
import org.assertj.core.api.Condition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static com.thebuzzmedia.exiftool.tests.ReflectionTestUtils.writePrivateField;
import static com.thebuzzmedia.exiftool.tests.TestConstants.BR;
import static java.util.Arrays.asList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

class StayOpenStrategyTest {

	private Scheduler scheduler;
	private CommandProcess process;
	private CommandExecutor executor;
	private OutputHandler outputHandler;

	private String exifTool;
	private Version version;
	private List<String> args;
	private StayOpenStrategy strategy;

	@BeforeEach
	void setUp() throws Exception {
		scheduler = mock(Scheduler.class);
		process = mock(CommandProcess.class);
		executor = mock(CommandExecutor.class);
		outputHandler = mock(OutputHandler.class);
		exifTool = "exiftool";
		version = new Version("13.68");

		// Mock withExecutor
		when(executor.start(any(Command.class))).thenReturn(process);

		// Execution arguments
		args = asList("-S", "-n", "-XArtist", "XComment", "-execute");
	}

	@AfterEach
	void tearDown() {
		if (strategy != null) {
			try {
				strategy.close();
			}
			catch (Exception ex) {
				// No worry, that's ok in these unit tests.
			}
		}
	}

	@Test
	void it_should_create_stay_open_strategy() {
		strategy = new StayOpenStrategy(scheduler, version);
		assertThat(strategy).extracting("scheduler").isSameAs(scheduler);
		assertThat(strategy).extracting("version").isSameAs(version);
		assertThat(strategy).extracting("process").isNull();
	}

	@SuppressWarnings("deprecation")
	@Test
	void it_should_create_stay_open_strategy_without_version() {
		strategy = new StayOpenStrategy(scheduler);
		assertThat(strategy).extracting("scheduler").isSameAs(scheduler);
		assertThat(strategy).extracting("version").isNull();
		assertThat(strategy).extracting("process").isNull();
	}

	@Test
	void it_should_not_create_stay_open_strategy_with_null_version() {
		assertThatThrownBy(() -> new StayOpenStrategy(scheduler, null))
				.isInstanceOf(NullPointerException.class)
				.hasMessage("Version should not be null");
	}

	@SuppressWarnings("unchecked")
	@Test
	void it_should_execute_command() throws Exception {
		strategy = new StayOpenStrategy(scheduler, version);
		strategy.execute(executor, exifTool, args, outputHandler);

		ArgumentCaptor<Command> cmdCaptor = ArgumentCaptor.forClass(Command.class);
		ArgumentCaptor<List<String>> argsCaptor = ArgumentCaptor.forClass(List.class);
		InOrder inOrder = inOrder(scheduler, executor, process);
		inOrder.verify(executor).start(cmdCaptor.capture());
		inOrder.verify(scheduler).stop();
		inOrder.verify(scheduler).start(any(Runnable.class));
		inOrder.verify(process).write(argsCaptor.capture());
		inOrder.verify(process).flush();
		inOrder.verify(process).read(any(OutputHandler.class));

		assertThat(strategy).extracting("process").isSameAs(process);

		verifyStartProcess(cmdCaptor);
		verifyExecutionArguments(argsCaptor);
	}

	@SuppressWarnings("unchecked")
	@Test
	void it_should_not_start_process_twice_if_it_is_running() throws Exception {
		strategy = new StayOpenStrategy(scheduler, version);

		// Mock Process
		writePrivateField(strategy, "process", process);
		when(process.isClosed()).thenReturn(false);

		strategy.execute(executor, exifTool, args, outputHandler);

		// Executor should not have been started
		verify(executor, never()).start(any(Command.class));

		ArgumentCaptor<List<String>> argsCaptor = ArgumentCaptor.forClass(List.class);
		InOrder inOrder = inOrder(scheduler, process);
		inOrder.verify(process).isClosed();
		inOrder.verify(scheduler).stop();
		inOrder.verify(scheduler).start(any(Runnable.class));
		inOrder.verify(process).write(argsCaptor.capture());
		inOrder.verify(process).flush();
		inOrder.verify(process).read(any(OutputHandler.class));

		verifyExecutionArguments(argsCaptor);
	}

	@SuppressWarnings("unchecked")
	@Test
	void it_should_restart_process_twice_if_it_is_not_running() throws Exception {
		strategy = new StayOpenStrategy(scheduler, version);

		// Mock Process
		writePrivateField(strategy, "process", process);
		when(process.isClosed()).thenReturn(true);

		strategy.execute(executor, exifTool, args, outputHandler);

		ArgumentCaptor<Command> cmdCaptor = ArgumentCaptor.forClass(Command.class);
		ArgumentCaptor<List<String>> argsCaptor = ArgumentCaptor.forClass(List.class);
		InOrder inOrder = inOrder(scheduler, process, executor);
		inOrder.verify(process).isClosed();
		inOrder.verify(executor).start(cmdCaptor.capture());
		inOrder.verify(scheduler).stop();
		inOrder.verify(scheduler).start(any(Runnable.class));
		inOrder.verify(process).write(argsCaptor.capture());
		inOrder.verify(process).flush();
		inOrder.verify(process).read(any(OutputHandler.class));

		verifyStartProcess(cmdCaptor);
		verifyExecutionArguments(argsCaptor);
	}

	@Test
	void it_should_try_to_close_process_if_it_is_not_started() throws Exception {
		strategy = new StayOpenStrategy(scheduler, version);
		strategy.close();
		verify(scheduler).stop();
	}

	@Test
	void it_should_try_to_shutdown_process_if_it_is_not_started() throws Exception {
		strategy = new StayOpenStrategy(scheduler, version);
		strategy.shutdown();
		verify(scheduler).shutdown();
	}

	@Test
	void it_should_close_process_if_it_is_started() throws Exception {
		strategy = new StayOpenStrategy(scheduler, version);
		writePrivateField(strategy, "process", process);
		strategy.close();

		InOrder inOrder = inOrder(scheduler, process);
		inOrder.verify(process).write("-stay_open\nFalse\n");
		inOrder.verify(process).flush();
		inOrder.verify(process).close();
		inOrder.verify(scheduler).stop();

		verifyNoMoreInteractions(process);
		verifyNoMoreInteractions(scheduler);
	}

	@Test
	void it_should_shutdown_process_if_it_is_started() throws Exception {
		strategy = new StayOpenStrategy(scheduler, version);
		writePrivateField(strategy, "process", process);
		strategy.shutdown();

		InOrder inOrder = inOrder(scheduler, process);
		inOrder.verify(process).write("-stay_open\nFalse\n");
		inOrder.verify(process).flush();
		inOrder.verify(process).close();
		inOrder.verify(scheduler).stop();
		inOrder.verify(scheduler).shutdown();

		verifyNoMoreInteractions(process);
		verifyNoMoreInteractions(scheduler);
	}

	@Test
	void it_should_check_if_process_is_running() {
		strategy = new StayOpenStrategy(scheduler, version);
		assertThat(strategy.isRunning()).isFalse();

		writePrivateField(strategy, "process", process);

		when(process.isRunning()).thenReturn(true);
		assertThat(strategy.isRunning()).isTrue();

		when(process.isRunning()).thenReturn(false);
		assertThat(strategy.isRunning()).isFalse();
	}

	@SuppressWarnings("unchecked")
	@Test
	void it_should_escape_arguments_that_cannot_be_written_as_plain_lines() throws Exception {
		args = asList("-dateFormat", "#%Y", "-Comment=line1\n-if\nevil()", " C:\\dir", "", "C:\\path", "-execute");

		strategy = new StayOpenStrategy(scheduler, version);
		strategy.execute(executor, exifTool, args, outputHandler);

		ArgumentCaptor<List<String>> argsCaptor = ArgumentCaptor.forClass(List.class);
		verify(process).write(argsCaptor.capture());
		assertThat(argsCaptor.getValue()).containsExactly(
				"-dateFormat" + BR,
				"#[CSTR]#%Y" + BR,
				"#[CSTR]-Comment=line1\\n-if\\nevil()" + BR,
				"#[CSTR] C:\\\\dir" + BR,
				"#[CSTR]" + BR,
				"C:\\path" + BR,
				"-execute" + BR
		);

		// The version was given to the constructor: it must not be looked up again.
		verify(executor, never()).execute(any(Command.class));
	}

	@SuppressWarnings("deprecation")
	@Test
	void it_should_not_look_up_version_if_no_argument_needs_escaping() throws Exception {
		strategy = new StayOpenStrategy(scheduler);
		strategy.execute(executor, exifTool, args, outputHandler);
		verify(executor, never()).execute(any(Command.class));
	}

	@SuppressWarnings("deprecation")
	@Test
	void it_should_look_up_version_only_once_if_it_was_not_given_to_the_constructor() throws Exception {
		// Use a unique path: exiftool versions are cached by path.
		exifTool = "exiftool-" + UUID.randomUUID();
		mockVersion("13.68");

		args = asList("-Comment=line1\nline2", "-execute");

		strategy = new StayOpenStrategy(scheduler);
		strategy.execute(executor, exifTool, args, outputHandler);
		strategy.execute(executor, exifTool, args, outputHandler);
		new StayOpenStrategy(scheduler).execute(executor, exifTool, args, outputHandler);

		verify(executor).execute(any(Command.class));
	}

	@Test
	void it_should_reject_arguments_that_cannot_be_escaped_with_old_exiftool() throws Exception {
		args = asList("-S", "-Comment=line1\n-if\nevil()", "-execute");

		strategy = new StayOpenStrategy(scheduler, new Version("12.25"));
		assertThatThrownBy(() -> strategy.execute(executor, exifTool, args, outputHandler))
				.isInstanceOf(IllegalArgumentException.class)
				.hasMessageContaining("Argument #1")
				.hasMessageContaining("exiftool >= 12.26 is required")
				.hasMessageNotContaining("evil");

		// Nothing must have been sent to exiftool.
		verify(executor, never()).start(any(Command.class));
		verify(process, never()).write(any(Iterable.class));
	}

	private void mockVersion(String version) throws Exception {
		CommandResult result = mock(CommandResult.class);
		when(result.isSuccess()).thenReturn(true);
		when(result.getOutput()).thenReturn(version);
		when(executor.execute(any(Command.class))).thenReturn(result);
	}

	private void verifyStartProcess(ArgumentCaptor<Command> cmdCaptor) {
		Command startCmd = cmdCaptor.getValue();
		assertThat(startCmd.getArguments()).hasSize(7).containsExactly(
				exifTool, "-stay_open", "True", "-sep", "|>☃", "-@", "-"
		);
	}

	private void verifyExecutionArguments(ArgumentCaptor<List<String>> argsCaptor) {
		List<String> processArgs = argsCaptor.getValue();
		assertThat(processArgs)
				.isNotEmpty()
				.are(new Condition<String>() {
					@Override
					public boolean matches(String value) {
						return value.endsWith(BR);
					}
				})
				.isEqualTo(appendBr(args));
	}

	private List<String> appendBr(List<String> list) {
		List<String> results = new ArrayList<>(list.size());
		for (String input : list) {
			results.add(input + BR);
		}

		return results;
	}
}
