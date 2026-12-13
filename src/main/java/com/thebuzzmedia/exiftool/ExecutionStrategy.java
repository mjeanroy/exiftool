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

import com.thebuzzmedia.exiftool.process.CommandExecutor;
import com.thebuzzmedia.exiftool.process.OutputHandler;

import java.io.IOException;
import java.util.List;

/// ExifTool execution strategy.
///
/// For instance:
/// - Execution using a one-shot process.
/// - Execution using `stay_open` flag: this strategy means that a
///   process is started and re-used for next executions.
///
/// Each implementation will define the main logic for reading and
/// writing metadata (this is the main purpose of the [#execute] method).
///
/// Implementations should also define a close method: this method
/// will be used to stop the remaining process and clean previous execution.
///
/// Calling the [#close] method should not prevent instances from being used
/// for a next execution, whereas calling [#shutdown] should.
public interface ExecutionStrategy extends AutoCloseable {

	/// Execute exiftool command.
	///
	/// @param executor Executor used to run the command.
	/// @param exifTool Path to the ExifTool executable.
	/// @param arguments Command line arguments.
	/// @param handler Handler to read command output.
	/// @throws IOException If an error occurred during execution.
	void execute(CommandExecutor executor, String exifTool, List<String> arguments, OutputHandler handler) throws IOException;

	/// Check if exiftool process is currently running.
	/// This method is important especially if `stay_open` flag has been enabled.
	///
	/// @return `true` if `exiftool` process is currently open, `false` otherwise.
	boolean isRunning();

	/// Check if this strategy is supported with this specific version.
	///
	/// @param version ExifTool Version.
	/// @return `true` if this strategy may be used safely with this specific version, `false` otherwise.
	boolean isSupported(Version version);

	/// This method should be used to:
	/// - Close remaining process (if any).
	/// - Clean previous executions.
	///
	/// For instance, with the `stay_open` flag, this method should:
	/// - Close opened process.
	/// - Stop task used to automatically close process.
	///
	/// Once closed, ExifTool should still be able to use this strategy
	/// if a call to [#execute] is made.
	///
	/// @throws Exception If an error occurred while stopping exiftool client.
	void close() throws Exception;

	/// Shut down the strategy: close remaining process (if any) and release
	/// all resources (such as the cleanup scheduler).
	///
	/// Once shut down, the strategy must not be used anymore.
	///
	/// @throws Exception If an error occurred while stopping exiftool client.
	void shutdown() throws Exception;
}
