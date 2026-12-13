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

import com.thebuzzmedia.exiftool.Constants;
import com.thebuzzmedia.exiftool.ExecutionStrategy;
import com.thebuzzmedia.exiftool.Scheduler;
import com.thebuzzmedia.exiftool.Version;
import com.thebuzzmedia.exiftool.VersionCache;
import com.thebuzzmedia.exiftool.core.cache.VersionCacheFactory;
import com.thebuzzmedia.exiftool.logs.Logger;
import com.thebuzzmedia.exiftool.logs.LoggerFactory;
import com.thebuzzmedia.exiftool.process.CommandExecutor;
import com.thebuzzmedia.exiftool.process.CommandProcess;
import com.thebuzzmedia.exiftool.process.OutputHandler;
import com.thebuzzmedia.exiftool.process.command.CommandBuilder;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import static com.thebuzzmedia.exiftool.core.strategies.StayOpenArguments.escape;
import static com.thebuzzmedia.exiftool.core.strategies.StayOpenArguments.isEscapingSupported;
import static com.thebuzzmedia.exiftool.core.strategies.StayOpenArguments.needsEscaping;
import static java.util.Objects.requireNonNull;

/// Execution strategy that uses `exiftool` with the `stay_open` feature.
///
/// A single `exiftool` process is started on first use and re-used for the next executions.
/// Executions are synchronized, so only one command is sent to the process at a time.
public class StayOpenStrategy implements ExecutionStrategy {

	/// Class Logger.
	private static final Logger log = LoggerFactory.getLogger(StayOpenStrategy.class);

	/// Minimum version of `exiftool` supporting `stay_open` feature.
	private static final Version V8_36 = new Version("8.36");

	/// Cache of `exiftool` versions, used when the version was not given to the constructor.
	private static final VersionCache versionCache = VersionCacheFactory.newCache();

	/// Scheduler: will be used to perform automatic cleanup.
	///
	/// If automatic cleanup is disabled, a no-op scheduler
	/// (such as [com.thebuzzmedia.exiftool.core.schedulers.NoOpScheduler]) should be used.
	private final Scheduler scheduler;

	/// Process opened when the first execution is called.
	/// This process will remain open until a call to [#close] is made (manually
	/// or by the automatic cleanup task).
	private CommandProcess process;

	/// Version of the `exiftool` executable, used to check how arguments can be sent to the process.
	///
	/// May be `null` (with the deprecated constructor): the version is then looked up when it is needed.
	private final Version version;

	/// Create strategy.
	/// Scheduler provided in parameter will be used to clean resources (exiftool process).
	///
	/// @param scheduler Scheduler used to perform automatic cleanup.
	/// @deprecated Use [#StayOpenStrategy(Scheduler, Version)], with the version of the `exiftool`
	/// executable: without it, the version has to be looked up again by this strategy.
	@Deprecated
	public StayOpenStrategy(Scheduler scheduler) {
		this.scheduler = scheduler;
		this.version = null;
	}

	/// Create strategy.
	/// Scheduler provided in parameter will be used to clean resources (exiftool process).
	///
	/// @param scheduler Scheduler used to perform automatic cleanup.
	/// @param version Version of the `exiftool` executable used with this strategy.
	public StayOpenStrategy(Scheduler scheduler, Version version) {
		this.scheduler = scheduler;
		this.version = requireNonNull(version, "Version should not be null");
	}

	@Override
	public void execute(CommandExecutor executor, String exifTool, List<String> arguments, OutputHandler handler) throws IOException {
		log.debug("Using ExifTool in daemon mode (-stay_open True)...");
		List<String> newArgs = toInputLines(executor, exifTool, arguments);

		synchronized (this) {
			// Start daemon process if it is not already started.
			// If this is our first time calling getImageMeta with a "stayOpen"
			// connection, set up the persistent process and run it so it is
			// ready to receive commands from us.
			if (process == null || process.isClosed()) {
				log.debug("Start exiftool process");
				process = executor.start(CommandBuilder.builder(exifTool, 6)
						.addArgument("-stay_open", "True")
						.addArgument("-sep", Constants.SEPARATOR)
						.addArgument("-@")
						.addArgument("-")
						.build());
			}

			// Always reset the cleanup task.
			scheduler.stop();
			scheduler.start(this::safeClose);

			try {
				process.write(newArgs);
				process.flush();
				process.read(handler);
			}
			catch (IOException ex) {
				log.error(ex.getMessage(), ex);
				throw ex;
			}
		}
	}

	/// Convert arguments to the lines written to the `exiftool` process, one line per argument.
	///
	/// An argument that cannot be written as a plain line (see [StayOpenArguments]) is escaped,
	/// so that it can never be read by `exiftool` as several arguments, or be ignored.
	///
	/// @param executor Executor, used to look up the `exiftool` version if an argument must be escaped and the version is unknown.
	/// @param exifTool Path to the `exiftool` executable.
	/// @param arguments Arguments.
	/// @return The lines to write.
	/// @throws IllegalArgumentException If an argument must be escaped but the `exiftool` version does not support it.
	private List<String> toInputLines(CommandExecutor executor, String exifTool, List<String> arguments) {
		List<String> lines = new ArrayList<>(arguments.size());
		Version exifToolVersion = version;

		int i = 0;
		for (String argument : arguments) {
			requireNonNull(argument, "Arguments must not contain null values");

			String line = argument;
			if (needsEscaping(argument)) {
				if (exifToolVersion == null) {
					exifToolVersion = versionCache.load(exifTool, executor);
				}

				if (!isEscapingSupported(exifToolVersion)) {
					// Do not add the argument value to the message: it may contain sensitive data (such as a password).
					throw new IllegalArgumentException(String.format(
							"Argument #%d is empty, starts with a white space or '#', or contains a line break: " +
							"it cannot be safely sent to exiftool %s in stay_open mode (exiftool >= 12.26 is required). " +
							"Upgrade exiftool, or disable the stay_open mode.",
							i, exifToolVersion
					));
				}

				line = escape(argument);
			}

			lines.add(line + Constants.BR);
			i++;
		}

		return lines;
	}

	@Override
	public synchronized boolean isRunning() {
		return process != null && process.isRunning();
	}

	@Override
	public boolean isSupported(Version version) {
		return V8_36.compareTo(version) <= 0;
	}

	@Override
	public synchronized void close() throws Exception {
		if (process != null) {
			closeProcess();
		}

		closeScheduler();
	}

	@Override
	public synchronized void shutdown() throws Exception {
		close();
		shutdownScheduler();
	}

	/// Cancel pending cleanup task.
	/// This scheduler may be re-used if necessary.
	private synchronized void closeScheduler() {
		// Try to stop cleanup task
		// Note: If task is not stopped, it may be executed later

		try {
			log.debug("Attempting to stop cleanup task");
			scheduler.stop();
			log.debug("Cleanup task successfully stopped");
		}
		catch (Exception ex) {
			// Should not fail everything.
			// Important to log warning at least.
			log.warn("Cleanup task failed to stop");
			log.warn(ex.getMessage(), ex);
		}
	}

	/// Cancel pending cleanup task and shut down scheduler.
	/// This scheduler cannot be re-used afterwards.
	private synchronized void shutdownScheduler() {
		// Try to stop cleanup task
		// Note: If task is not stopped, it may be executed later

		try {
			log.debug("Attempting to shutdown cleanup task");
			scheduler.shutdown();
			log.debug("Cleanup task successfully shutdown");
		}
		catch (Exception ex) {
			// Should not fail everything.
			// Important to log warning at least.
			log.warn("Cleanup task failed to shutdown");
			log.warn(ex.getMessage(), ex);
		}
	}

	/// Close ExifTool process.
	/// Process may be re-used if necessary.
	///
	/// @throws Exception If an error occurs during the close operation.
	private synchronized void closeProcess() throws Exception {
		try {
			// If ExifTool was used in stayOpen mode but getImageMeta was never
			// called then the streams were never initialized and there is nothing
			// to shut down or destroy, otherwise we need to close down all the
			// resources in use.
			log.debug("Attempting to close ExifTool daemon process, issuing '-stay_open\\nFalse\\n' command...");
			process.write("-stay_open\nFalse\n");
			process.flush();
			process.close();
			log.debug("ExifTool daemon process successfully closed");
		}
		catch (Exception ex) {
			// Log some warnings.
			log.warn("ExifTool daemon failed to stop");
			log.warn(ex.getMessage(), ex);

			// Re-throw the error, this will let the caller do what he wants with the exception.
			throw ex;
		}
		finally {
			// Dot not forget to set it to null.
			process = null;
		}
	}

	/// This is exactly the same operation as [#close] but catches
	/// all exceptions and logs the stacktrace.
	///
	/// This method should be used internally to perform a close operation
	/// without propagating exceptions.
	private synchronized void safeClose() {
		try {
			close();
		}
		catch (Exception ex) {
			log.error(ex.getMessage(), ex);
		}
	}
}
