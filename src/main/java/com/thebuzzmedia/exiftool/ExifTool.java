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

import com.thebuzzmedia.exiftool.commons.gc.Cleaner;
import com.thebuzzmedia.exiftool.commons.gc.CleanerFactory;
import com.thebuzzmedia.exiftool.core.StandardFormat;
import com.thebuzzmedia.exiftool.core.StandardOptions;
import com.thebuzzmedia.exiftool.core.UnspecifiedTag;
import com.thebuzzmedia.exiftool.core.cache.VersionCacheFactory;
import com.thebuzzmedia.exiftool.core.handlers.AllTagHandler;
import com.thebuzzmedia.exiftool.core.handlers.RawOutputHandler;
import com.thebuzzmedia.exiftool.core.handlers.StandardTagHandler;
import com.thebuzzmedia.exiftool.core.handlers.TagHandler;
import com.thebuzzmedia.exiftool.exceptions.UnsupportedFeatureException;
import com.thebuzzmedia.exiftool.logs.Logger;
import com.thebuzzmedia.exiftool.logs.LoggerFactory;
import com.thebuzzmedia.exiftool.process.CommandExecutor;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.regex.Pattern;

import static com.thebuzzmedia.exiftool.commons.iterables.Collections.addAll;
import static com.thebuzzmedia.exiftool.commons.iterables.Collections.toCollection;
import static com.thebuzzmedia.exiftool.commons.lang.PreConditions.isReadable;
import static com.thebuzzmedia.exiftool.commons.lang.PreConditions.isWritable;
import static com.thebuzzmedia.exiftool.commons.lang.PreConditions.notBlank;
import static com.thebuzzmedia.exiftool.commons.lang.PreConditions.notEmpty;
import static com.thebuzzmedia.exiftool.core.handlers.StopHandler.stopHandler;
import static java.util.Collections.singleton;
import static java.util.Objects.requireNonNull;

/// Class used to provide a Java-like interface to Phil Harvey's excellent,
/// Perl-based [ExifTool](https://exiftool.org).
///
/// There are a number of other basic Java wrappers to ExifTool available online,
/// but most of them only abstract out the actual Java-external-process execution
/// logic and do no additional work to make integration with the external
/// ExifTool any easier or more intuitive from the perspective of the Java application
/// written to make use of ExifTool.
///
/// This class was written in order to make integration with ExifTool inside of a
/// Java application seamless and performant with the goal being that the
/// developer can treat ExifTool as if it were written in Java, garnering all of
/// the benefits with none of the added headache of managing an external native
/// process from Java.
///
/// Phil Harvey's ExifTool is written in Perl and runs on all major platforms
/// (including Windows) so no portability issues are introduced into your
/// application by utilizing this class.
///
/// ## Usage
///
/// Assuming ExifTool is correctly installed on the host system and available in the
/// system path, using this class to communicate with ExifTool is as simple as
/// creating an instance using [ExifToolBuilder]:
///
/// ```
///     ExifTool tool = new ExifToolBuilder().build();
/// ```
///
/// This mode assumes that either:
/// - The path is set with the `exiftool.path` system property (i.e. `-Dexiftool.path=/usr/local/exiftool/bin/exiftool`).
/// - Or the `exiftool` executable is available in the system path.
///
/// If you want to set the path of `ExifTool`, you can also specify it during creation:
///
/// ```
///     ExifTool tool = new ExifToolBuilder()
///         .withPath("/usr/local/exiftool/bin/exiftool")
///         .build();
/// ```
///
/// Once created, usage is as simple as making calls to [#getImageMeta(File, Collection)] or
/// [#getImageMeta(File, Format, Collection)] with a list of [Tag] you want to pull
/// values for from the given image (or [#getImageMeta(File)] to read all tags).
///
/// In this default mode, calls to [#getImageMeta] will automatically
/// start an external ExifTool process to handle the request. After ExifTool has
/// parsed the tag values from the file, the external process exits and this
/// class parses the result before returning it to the caller.
///
/// Results from calls to [#getImageMeta] are returned in a [Map]
/// with the requested [Tag] instances as the keys and [String] values for every
/// tag that had a value in the image file as the values. Tags with no
/// value found in the image are omitted from the result map.
///
/// While each [com.thebuzzmedia.exiftool.core.StandardTag] provides a hint at which format the resulting value
/// for that tag is returned as from ExifTool (see [com.thebuzzmedia.exiftool.Tag#parse(String)]), that
/// only applies to values returned with an output format of
/// [com.thebuzzmedia.exiftool.core.StandardFormat#NUMERIC] and it is ultimately up to the caller to decide how
/// best to parse or convert the returned values.
///
/// The [com.thebuzzmedia.exiftool.core.StandardTag] enum provides the [com.thebuzzmedia.exiftool.Tag#parse(String)]
/// convenience method for parsing given `String` values according to
/// the tag hint automatically for you if that is what you plan on doing,
/// otherwise feel free to handle the return values any way you want.
///
/// ### ExifTool -stay\_open Support
///
/// ExifTool [8.36](https://exiftool.org/forum/index.php?topic=1402.msg12933#msg12933)
/// added a new persistent-process feature that allows ExifTool to stay
/// running in a daemon mode and continue accepting commands via a file or stdin.
///
/// This new mode is controlled via the `-stay_open True/False`
/// command line argument and in a busy system that is making thousands of calls
/// to ExifTool, can offer speed improvements of up to **60x** (yes,
/// really that much).
///
/// This feature was added to ExifTool shortly after user
/// [Christian Etter discovered](http://www.christian-etter.de/?p=458) the overhead
/// for starting up a new Perl interpreter each time ExifTool is loaded accounts for
/// roughly [98.4% of the total runtime](https://exiftool.org/forum/index.php?topic=1402.msg6121#msg6121).
/// Support for using ExifTool in daemon mode is enabled by explicitly calling
/// the [ExifToolBuilder#enableStayOpen()] method.
///
/// The [ExifTool] instance built after calling this method will then use the
/// [com.thebuzzmedia.exiftool.core.strategies.StayOpenStrategy] execution strategy.
///
/// Because this feature requires ExifTool 8.36 or later, this class will
/// actually verify support for the feature in the version of ExifTool
/// before successfully instantiating the class and will notify you via
/// an [com.thebuzzmedia.exiftool.exceptions.UnsupportedFeatureException] if the native
/// ExifTool doesn't support the requested feature.
///
/// In the event of an [com.thebuzzmedia.exiftool.exceptions.UnsupportedFeatureException], the caller can either
/// upgrade the native ExifTool to the required version or simply avoid
/// using that feature to work around the exception.
///
/// ### Automatic Resource Cleanup
///
/// When `stay_open` mode is used, there is the potential for
/// leaking both host OS processes (native `exiftool` processes) as well as the
/// read/write streams used to communicate with it unless [#close()] is
/// called to clean them up when done. **Fortunately**, this library
/// provides an automatic cleanup mechanism that runs, by default, after 10 minutes
/// of inactivity to clean up those stray resources.
///
/// The inactivity period can be controlled by setting the `exiftool.processCleanupDelay` system property
/// (in milliseconds).
/// A value of `0` or less disables the automatic cleanup process and requires you to clean up
/// ExifTool instances on your own by calling [#close()] manually.
///
/// You can also set this delay manually using [com.thebuzzmedia.exiftool.ExifToolBuilder]:
///
/// ```
///     ExifTool exifTool = new ExifToolBuilder()
///         .enableStayOpen(60000) // Stop the process after one minute of inactivity.
///         .build();
/// ```
///
/// Any call to ExifTool (such as `getImageMeta` or `setImageMeta`) will always
/// reset the inactivity timer, so in a busy system the cleanup thread could
/// potentially never run, leaving the original host ExifTool process running
/// forever (which is fine).
///
/// This design was chosen to make it easier to use this class without
/// introducing memory leaks and bugs into your code, and to keep inactive
/// instances of this class lightweight by having them clean up after
/// themselves.
///
/// The only overhead incurred when opening the process back up is a 250-500ms
/// lag while launching the Perl interpreter again on the first call (depending on
/// host machine speed and load).
///
/// ### Reusing a "stopped" ExifTool Instance
///
/// If you have called [#stop()] on an instance of this class, or if the cleanup
/// thread has stopped the host process and closed the read/write streams, the instance
/// of this class can still be safely used. Any followup calls to `getImageMeta` will
/// simply re-instantiate all the required resources necessary to service the call.
///
/// This can be handy behavior to be aware of when writing scheduled processing
/// jobs that may wake up every hour and process thousands of pictures then go
/// back to sleep. In order for the process to execute as fast as possible, you
/// would want to use ExifTool in daemon mode (use [ExifToolBuilder#enableStayOpen])
/// and when done, instead of [#close()]-ing the instance of this class and throwing it
/// out, you can [#stop()] it, keep the reference around and re-use it again when the
/// job executes again an hour later.
///
/// Note that once [#close()] has been called, the instance must not be used anymore.
///
/// ### Performance
///
/// Extra care is taken to ensure minimal object creation or unnecessary CPU
/// overhead while communicating with the external process.
/// [Pattern]s used to split the responses from the process are explicitly
/// compiled and reused, string concatenation is minimized and so on.
///
/// Additionally, extra care is taken to utilize the most optimal code paths when
/// initiating and using the external process, for example, a [ProcessBuilder] is
/// created from a [List] of arguments to avoid the copying of
/// array elements when [ProcessBuilder#command(String...)] is used and
/// avoiding the (hidden) use of [StringTokenizer] when
/// [Runtime#exec(String)] is called.
///
/// All of this effort was done to ensure that this library continues to provide
/// best-of-breed performance and memory utilization in long running/high performance
/// environments (e.g. web applications).
///
/// ### Thread Safety
///
/// Instances of this class **are thread-safe** (note that version 1.1 of this library
/// was not thread-safe):
/// - If `stay_open` is disabled, then a one-shot process is used for each command.
/// - Otherwise a single process is open and read/write operations are streamed to this process.
///   In this case, each operation will be synchronized to ensure thread-safety.
///
/// If you want to use ExifTool in a multi-threaded environment, I strongly suggest
/// using a pool: this is available out of the box. With this configuration, you will get at most
/// a number of open processes equal to the size of the pool. If a thread is trying to parse an image and no process
/// is available, then it will wait for a process to be available.
///
/// Here is the configuration to get a pool:
///
/// ```
///     ExifTool exifTool = new ExifToolBuilder()
///         .withPoolSize(10) // Allow 10 exiftool processes in parallel
///         .build();
/// ```
///
/// ### Why ExifTool?
///
/// [ExifTool](https://exiftool.org) is
/// written in Perl and requires an external process call from Java to make use
/// of.
///
/// While this makes integration more complex than with a pure Java library,
/// there is no other image metadata software available that is as robust,
/// complete and well-tested as ExifTool.
///
/// In addition, ExifTool already runs on all major platforms
/// (including Windows), so integrating it does not reduce portability.
///
/// Allowing it to be used from Java is a boon to any Java project that needs the
/// ability to read/write image metadata from almost
/// [any image or video file](https://exiftool.org/#supported) format.
///
/// ### Alternatives
///
/// If integration with an external Perl process is something your app cannot do
/// and you still need image metadata-extraction capability, Drew Noakes has
/// written the 2nd most robust image metadata library I have come
/// across: [Metadata Extractor](https://github.com/drewnoakes/metadata-extractor)
/// that you might want to look at.
///
/// @author Riyad Kalla (software@thebuzzmedia.com)
/// @author Mickael Jeanroy
/// @since 1.1
public class ExifTool implements AutoCloseable {

	private static final Cleaner cleaner = CleanerFactory.createCleaner();

	/// Internal Logger.
	/// Will use slf4j, log4j2, log4j or the internal implementation.
	private static final Logger log = LoggerFactory.getLogger(ExifTool.class);

	/// Cache used to store `exiftool` version:
	/// - Key is the path to the `exiftool` executable
	/// - Value is the associated version.
	private static final VersionCache cache = VersionCacheFactory.newCache();

	/// Command Executor.
	/// This executor will be used to execute exiftool process and commands.
	private final CommandExecutor executor;

	/// Path to the ExifTool executable.
	///
	/// See [ExifToolBuilder] for how the default value is resolved.
	private final String path;

	/// This is the version detected on exiftool executable.
	/// This version depends on executable given on instantiation.
	private final Version version;

	/// ExifTool execution strategy.
	///
	/// This strategy implements how exiftool is effectively used (as one-shot
	/// process or with `stay_open` flag).
	private final ExecutionStrategy strategy;

	/// Create new ExifTool instance.
	///
	/// When exiftool is created, it will try to activate some features.
	/// If a feature is not available on this specific exiftool version, then
	/// an [UnsupportedFeatureException] will be thrown.
	///
	/// @param path Path to the ExifTool executable.
	/// @param executor Executor used to handle command line.
	/// @param strategy Execution strategy.
	/// @throws UnsupportedFeatureException If the execution strategy is not supported by the ExifTool version.
	/// @throws com.thebuzzmedia.exiftool.exceptions.ExifToolNotFoundException If the ExifTool executable cannot be run.
	ExifTool(String path, CommandExecutor executor, ExecutionStrategy strategy) {
		this.executor = requireNonNull(executor, "Executor should not be null");
		this.path = notBlank(path, "ExifTool path should not be null");
		this.strategy = requireNonNull(strategy, "Execution strategy should not be null");
		this.version = loadVersion(path, executor);

		// Check if this instance may be used safely.
		if (!strategy.isSupported(version)) {
			throw new UnsupportedFeatureException(path, version);
		}

		cleaner.register(this, new FinalizerTask(strategy));
	}

	/// Get the version of the `exiftool` executable at given path.
	///
	/// The version is cached: `exiftool` is run only once for a given path.
	///
	/// @param path Path to the ExifTool executable.
	/// @param executor Executor used to handle command line.
	/// @return The ExifTool version.
	/// @throws com.thebuzzmedia.exiftool.exceptions.ExifToolNotFoundException If the ExifTool executable cannot be run.
	static Version loadVersion(String path, CommandExecutor executor) {
		return cache.load(path, executor);
	}

	/// Shut down this instance: stop the ExifTool process (if any) and release
	/// the associated resources (such as the cleanup scheduler).
	///
	/// **NOTE: Calling this method prevents this instance of [ExifTool] from being re-used.**
	/// Use [#stop()] if you want to release the process but keep using this instance.
	///
	/// @throws Exception If an error occurred while closing exiftool client.
	@Override
	public void close() throws Exception {
		strategy.shutdown();
	}

	/// Stop `ExifTool` client.
	///
	/// **NOTE**: Calling this method does not preclude this
	/// instance of [ExifTool] from being re-used, it merely disposes of
	/// the native and internal resources until the next call to ExifTool
	/// (such as `getImageMeta`) causes them to be re-instantiated.
	///
	/// @throws Exception If an error occurred while stopping exiftool client.
	public void stop() throws Exception {
		strategy.close();
	}

	/// This method is used to determine if there is currently a running
	/// ExifTool process associated with this class.
	///
	/// Any dependent processes and streams can be stopped using
	/// [#stop()] and this class will automatically re-create them on the
	/// next call to [#getImageMeta] if necessary.
	///
	/// @return `true` if an external ExifTool process is still
	/// running, `false` otherwise.
	public boolean isRunning() {
		return strategy.isRunning();
	}

	/// ExifTool version used by this instance.
	///
	/// @return Version.
	public Version getVersion() {
		return version;
	}

	/// Parse image metadata for all tags.
	/// Output format is numeric.
	///
	/// @param image Image.
	/// @return Map of tags associated with their values.
	/// @throws IOException If something bad happens during I/O operations.
	/// @throws NullPointerException If one parameter is null.
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnreadableFileException If image cannot be read.
	public Map<Tag, String> getImageMeta(File image) throws IOException {
		return getImageMeta(image, StandardFormat.NUMERIC);
	}

	/// Parse image metadata for all tags.
	///
	/// @param image Image.
	/// @param format Output format.
	/// @return Map of tags associated with their values.
	/// @throws IOException If something bad happens during I/O operations.
	/// @throws NullPointerException If one parameter is null.
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnreadableFileException If image cannot be read.
	public Map<Tag, String> getImageMeta(File image, Format format) throws IOException {
		StandardOptions options = StandardOptions.builder().withFormat(format).build();
		return getImageMeta(image, options);
	}

	/// Parse image metadata for all tags.
	///
	/// @param image Image.
	/// @param options ExifTool options.
	/// @return Map of tags associated with their values.
	/// @throws IOException If something bad happens during I/O operations.
	/// @throws NullPointerException If one parameter is null.
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnreadableFileException If image cannot be read.
	public Map<Tag, String> getImageMeta(File image, ExifToolOptions options) throws IOException {
		log.debug("Querying all tags from image: {}", image);
		UnspecifiedTag all = new UnspecifiedTag("All");
		Set<UnspecifiedTag> tags = singleton(all);
		return getImageMeta(image, tags, options, new AllTagHandler());
	}

	/// Parse image metadata.
	/// Output format is numeric.
	///
	/// @param image Image.
	/// @param tags List of tags to extract.
	/// @return Map of tags associated with their values.
	/// @throws IOException If something bad happens during I/O operations.
	/// @throws NullPointerException If one parameter is null.
	/// @throws IllegalArgumentException If list of tags is empty, or if a tag name is not valid (see [Tag#getName()]).
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnreadableFileException If image cannot be read.
	public Map<Tag, String> getImageMeta(File image, Collection<? extends Tag> tags) throws IOException {
		return getImageMeta(image, StandardFormat.NUMERIC, tags);
	}

	/// Parse image metadata.
	///
	/// @param image Image.
	/// @param format Output format.
	/// @param tags List of tags to extract.
	/// @return Map of tags associated with their values.
	/// @throws IOException If something bad happens during I/O operations.
	/// @throws NullPointerException If one parameter is null.
	/// @throws IllegalArgumentException If list of tags is empty, or if a tag name is not valid (see [Tag#getName()]).
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnreadableFileException If image cannot be read.
	public Map<Tag, String> getImageMeta(File image, Format format, Collection<? extends Tag> tags) throws IOException {
		requireNonNull(format, "Format cannot be null.");
		StandardOptions options = StandardOptions.builder().withFormat(format).build();
		return getImageMeta(image, options, tags);
	}

	/// Parse image metadata.
	///
	/// @param image Image.
	/// @param options ExifTool options.
	/// @param tags List of tags to extract.
	/// @return Map of tags associated with their values.
	/// @throws IOException If something bad happens during I/O operations.
	/// @throws NullPointerException If one parameter is null.
	/// @throws IllegalArgumentException If list of tags is empty, or if a tag name is not valid (see [Tag#getName()]).
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnreadableFileException If image cannot be read.
	public Map<Tag, String> getImageMeta(File image, ExifToolOptions options, Collection<? extends Tag> tags) throws IOException {
		requireNonNull(options, "Options cannot be null.");
		notEmpty(tags, "Tags cannot be null and must contain 1 or more Tag to query the image for.");

		log.debug("Querying {} tags from image: {}", tags.size(), image);

		// Create a result map big enough to hold results for each of the tags
		// and avoid collisions while inserting.
		StandardTagHandler tagHandler = new StandardTagHandler(tags);

		return getImageMeta(image, tags, options, tagHandler);
	}

	private Map<Tag, String> getImageMeta(File image, Collection<? extends Tag> tags, ExifToolOptions options, TagHandler tagHandler) throws IOException {
		requireNonNull(image, "Image cannot be null and must be a valid stream of image data.");
		requireNonNull(options, "Options cannot be null.");
		isReadable(image, String.format("Unable to read the given image [%s], ensure that the image exists at the given withPath and that the executing Java process has permissions to read it.", image));

		// Build list of exiftool arguments.
		List<String> args = toArguments(image, tags, options);

		// Execute ExifTool command
		strategy.execute(executor, path, args, tagHandler);

		// Add some debugging log
		log.debug("Image Meta Processed [queried {}, found {} values]", tagHandler.size(), tagHandler.size());

		return tagHandler.getTags();
	}

	/// Run user's custom ExifTool command and return the raw output from ExifTool as a string.
	///
	/// This just passes the arguments to ExifTool and does not do any checking on the validity of
	/// those arguments or validity of any image file in the arguments before passing them to
	/// ExifTool. The user is also responsible for parsing the raw output that has been returned.
	///
	/// **Note:** when `stay_open` is enabled, the arguments must end with `-execute`, otherwise
	/// ExifTool will not run the command.
	///
	/// @param arguments List of arguments to pass to exiftool.
	/// @return String with whatever exiftool outputs.
	/// @throws IOException If something bad happens during I/O operations.
	/// @throws NullPointerException If parameter is null.
	public String getRawExifToolOutput(List<String> arguments) throws IOException {
		requireNonNull(arguments, "Arguments cannot be null.");

		RawOutputHandler resultHandler = new RawOutputHandler();
		strategy.execute(executor, path, arguments, resultHandler);

		return resultHandler.getOutput();
	}

	/// Write image metadata.
	/// Default format is numeric.
	///
	/// @param image Image.
	/// @param tags Tags to write.
	/// @throws IOException If an error occurs during write operation.
	/// @throws NullPointerException If one parameter is null.
	/// @throws IllegalArgumentException If map of tags is empty, or if a tag name is not valid (see [Tag#getName()]).
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnwritableFileException If image cannot be written.
	public void setImageMeta(File image, Map<? extends Tag, String> tags) throws IOException {
		setImageMeta(image, StandardFormat.NUMERIC, tags);
	}

	/// Write image metadata in a specific format.
	///
	/// @param image Image.
	/// @param format Specified format.
	/// @param tags Tags to write.
	/// @throws IOException If an error occurs during write operation.
	/// @throws NullPointerException If one parameter is null.
	/// @throws IllegalArgumentException If map of tags is empty, or if a tag name is not valid (see [Tag#getName()]).
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnwritableFileException If image cannot be written.
	public void setImageMeta(File image, Format format, Map<? extends Tag, String> tags) throws IOException {
		requireNonNull(format, "Format cannot be null.");
		ExifToolOptions options = StandardOptions.builder().withFormat(format).build();
		setImageMeta(image, options, tags);
	}

	/// Write image metadata using the given options.
	///
	/// @param image Image.
	/// @param options ExifTool options.
	/// @param tags Tags to write.
	/// @throws IOException If an error occurs during write operation.
	/// @throws NullPointerException If one parameter is null.
	/// @throws IllegalArgumentException If map of tags is empty, or if a tag name is not valid (see [Tag#getName()]).
	/// @throws com.thebuzzmedia.exiftool.exceptions.UnwritableFileException If image cannot be written.
	public void setImageMeta(File image, ExifToolOptions options, Map<? extends Tag, String> tags) throws IOException {
		requireNonNull(image, "Image cannot be null and must be a valid stream of image data.");
		requireNonNull(options, "Options cannot be null.");
		notEmpty(tags, "Tags cannot be null and must contain 1 or more Tag to query the image for.");
		isWritable(image, String.format("Unable to read the given image [%s], ensure that the image exists at the given withPath and that the executing Java process has permissions to read it.", image));

		log.debug("Writing {} tags to image: {}", tags.size(), image);

		long startTime = System.currentTimeMillis();

		// Get arguments
		List<String> args = toArguments(image, tags, options);

		// Execute ExifTool command
		strategy.execute(executor, path, args, stopHandler());

		log.debug("Image Meta Processed in {} ms [write {} tags]", System.currentTimeMillis() - startTime, tags.size());
	}

	private List<String> toArguments(File image, Collection<? extends Tag> tags, ExifToolOptions options) {
		List<String> tagArgs = new ArrayList<>(tags.size());
		for (Tag tag : tags) {
			tagArgs.add("-" + TagNames.checkName(requireNonNull(tag, "Tags cannot contain null")));
		}

		return toArguments(image, options, tagArgs);
	}

	private List<String> toArguments(File image, Map<? extends Tag, String> tags, ExifToolOptions options) {
		List<String> tagArgs = new ArrayList<>(tags.size());
		for (Map.Entry<? extends Tag, String> entry : tags.entrySet()) {
			Tag tag = requireNonNull(entry.getKey(), "Tags cannot contain null");
			tagArgs.add("-" + TagNames.checkName(tag) + "=" + entry.getValue());
		}

		return toArguments(image, options, tagArgs);
	}

	private List<String> toArguments(File image, ExifToolOptions options, List<String> tags) {
		Collection<String> optionArgs = toCollection(options.serialize());
		int expectedSize = optionArgs.size() + tags.size() + 3;
		List<String> args = new ArrayList<>(expectedSize);

		// Options.
		addAll(args, optionArgs);

		// Compact output.
		args.add("-S");

		// Add tags arguments.
		args.addAll(tags);

		// Add image argument.
		args.add(image.getAbsolutePath());

		// Add last argument.
		// This argument will only be used by exiftool if stay_open flag has been set.
		args.add("-execute");

		return new ArrayList<>(args);
	}

	private static final class FinalizerTask implements Runnable {
		private final ExecutionStrategy strategy;

		private FinalizerTask(ExecutionStrategy strategy) {
			this.strategy = requireNonNull(strategy, "Execution strategy must not be null");
		}

		@Override
		public void run() {
			try {
				strategy.shutdown();
			}
			catch (Exception ex) {
				log.warn(ex.getMessage(), ex);
			}
		}
	}
}
