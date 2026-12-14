## ExifTool - Enhanced Java Integration for Phil Harvey's ExifTool.

### Description

*The goal and main features of this fork did not change, so this description is the same as the original library's.*

This project represents the most robust Java integration with Phil Harvey's
excellent ExifTool available.

The goal of this project was to provide such a tight, well designed and performant
integration with ExifTool that any Java developer using the class would have no
idea that they weren't simply calling into a standard Java library while still
being able to leverage the unmatched robustness of ExifTool.

All concepts of external process launching, management, communication, tag
extraction, value conversion and resource cleanup are abstracted out by this
project and all handled automatically for the caller.

Even when using ExifTool in "daemon mode" via the `-stay_open True` command line
argument, this project hides all the details required to make that work,
automatically re-using the daemon process as well as eventually cleaning it up
automatically along with supporting resources after a defined interval of
inactivity so as to avoid resource leaks.

The set of EXIF tags supported out of the box is based on the EXIF tags supported
by the most popular mobile devices (iPhone, Android, BlackBerry, etc.) as well
as some of the most popular cameras on the market (Canon point and shoot as well
as DSLR).

And lastly, to ensure that integration with the external ExifTool project is as
robust and seamless as possible, this class also offers extensive pre-condition
checking and error reporting during instantiation and use.

For example, if you specify that you want to use `stay_open` support, the
ExifTool class will actually check the native ExifTool executable for support
for that feature before allowing the feature to be turned on and report the
problem to the caller along with potential work-arounds if necessary.

Additionally, all external calls to the process are safely wrapped and reported
with detailed exceptions if problems arise instead of just letting unknown
exceptions bubble up from the unknown system depths to the caller.

All the exceptions and exceptional scenarios are well-documented in the Javadoc
along with extensive implementation details for anyone wanting to know more about
the project.


### History

This library is a fork of [rkalla/exiftool](https://github.com/rkalla/exiftool) adding new features:
- Uses the Java executor framework instead of the legacy `java.util.Timer`.
- `ExifTool` implements `AutoCloseable`, so it can be used in a `try-with-resources` block.
- Allows extensions: you can read or write any tag by implementing the `Tag` interface (the most common tags are still available out of the box in `StandardTag`).
- Caches the ExifTool version when an instance is created.
- `ExifTool` is thread-safe, and a pool of `stay_open` processes can be used for parallel work.
- Integrates with `slf4j`, `log4j` and `log4j2` when they are on the classpath.

More information below.

### Support

This library requires Java 8 or newer. It is tested on Linux, macOS and Windows, with JDK 8, 11, 17, 21, 25 and 27.

It has no required runtime dependency. `slf4j`, `log4j`, `log4j2` and Guava are optional: they are used if they are found on the classpath.

You need [ExifTool](https://exiftool.org) installed on the machine. The `stay_open` mode requires ExifTool 8.36 or newer; ExifTool 12.26 or newer is recommended (see [Security](#security)).

### Installation

This library is available on Maven Central:

```xml
<dependency>
  <groupId>com.github.mjeanroy</groupId>
  <artifactId>exiftool-lib</artifactId>
  <version>3.3.1</version>
</dependency>
```

With Gradle:

```groovy
implementation 'com.github.mjeanroy:exiftool-lib:3.3.1'
```

### Security

Versions up to 3.3.0 are affected by two vulnerabilities that can lead to arbitrary code execution. Upgrade to **3.3.1** or newer:

- [GHSA-cwjv-xgr2-4j7r](https://github.com/mjeanroy/exiftool/security/advisories/GHSA-cwjv-xgr2-4j7r): argument injection with line breaks in `stay_open` mode.
- [GHSA-vffc-4wqq-w2jx](https://github.com/mjeanroy/exiftool/security/advisories/GHSA-vffc-4wqq-w2jx): unvalidated tag names.

Since 3.3.1:

- Tag names are validated: a valid name contains only letters, digits, `_`, `*`, `?`, `-` and `:` (`-` and `:` not as first or last character), optionally followed by `#`, and is not the name of an ExifTool option. Other names are rejected with an `IllegalArgumentException`.
- In `stay_open` mode, arguments that are empty, start with a white space or `#`, or contain a line break are escaped before being sent to ExifTool. This requires ExifTool 12.26 or newer: with an older ExifTool, such arguments are rejected with an `IllegalArgumentException`.

Even with these protections, keep in mind that:

- You should not build a `Tag` (for example an `UnspecifiedTag`) directly from user input: map user input to a fixed list of allowed tags instead.
- `getRawExifToolOutput` sends its arguments to ExifTool as they are: never pass untrusted input to this method.

### Breaking changes in 2.0.0

These changes only matter if you are migrating from the original [rkalla/exiftool](https://github.com/rkalla/exiftool) library or from a 1.x version:

- `Tag` is now an interface, `com.thebuzzmedia.exiftool.Tag`. Common tags are available in the `com.thebuzzmedia.exiftool.core.StandardTag` enum.
- `Format` is now an interface, `com.thebuzzmedia.exiftool.Format`. Common formats (`NUMERIC`, `HUMAN_READABLE`) are available in the `com.thebuzzmedia.exiftool.core.StandardFormat` enum.
- `UnsupportedFeatureException` is now `com.thebuzzmedia.exiftool.exceptions.UnsupportedFeatureException`.
- The `Feature` class has been removed: use the `enableStayOpen` method of `ExifToolBuilder` instead.
- `ExifTool` instances are created with `ExifToolBuilder`.
- The Java executor framework is used:
  - The cleanup thread name cannot be defined anymore (it was previously named `ExifTool Cleanup Thread`).
  - The old timer implementation is still available, but it is not used by default.
- `ExifTool` is thread-safe.

### Examples

#### Parsing tags

```java
// src/test/java/com/thebuzzmedia/exiftool/readme/basic/ExifParser.java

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
```

#### Writing tags

```java
// src/test/java/com/thebuzzmedia/exiftool/readme/write/ExifWriter.java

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
```

#### Stay Open

If you want to reuse your exiftool process, you may want to activate the `stay_open` feature. Note that an
`UnsupportedFeatureException` will be thrown if your exiftool version is too old.

The process is stopped automatically after 10 minutes of inactivity (use `enableStayOpen(long)` or the
`exiftool.processCleanupDelay` system property to change this delay), and restarted on the next call.

```java
// src/test/java/com/thebuzzmedia/exiftool/readme/stayopen/ExifParser.java

package com.thebuzzmedia.exiftool.readme.stayopen;

import com.thebuzzmedia.exiftool.ExifTool;
import com.thebuzzmedia.exiftool.ExifToolBuilder;
import com.thebuzzmedia.exiftool.Tag;
import com.thebuzzmedia.exiftool.core.StandardTag;
import com.thebuzzmedia.exiftool.exceptions.UnsupportedFeatureException;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Map;

public class ExifParser {

  private static final ExifTool exifTool = detect();

  private static ExifTool detect() {
    try {
      return new ExifToolBuilder().enableStayOpen().build();
    } catch (UnsupportedFeatureException ex) {
      // Fallback to simple exiftool instance.
      return new ExifToolBuilder().build();
    }
  }

  public static Map<Tag, String> parse(File image) throws IOException {
    return exifTool.getImageMeta(image, Arrays.asList(
        StandardTag.ISO,
        StandardTag.X_RESOLUTION,
        StandardTag.Y_RESOLUTION
    ));
  }

  public static void main(String[] args) throws Exception {
    try {
      for (String image : args) {
        System.out.println("Tags: "+ ExifParser.parse(new File(image)));
      }
    } finally {
      exifTool.close();
    }
  }
}
```

#### Multithreading

ExifTool is completely thread-safe. It means that if you use a "stay open" process, each access (get / set metadata)
is synchronized. This can be a big problem if you need to process images in parallel. In this case, a pool of
`stay_open` processes can be configured with `withPoolSize`: calls are then spread across up to that many `exiftool` processes.

Note that with `withPoolSize(int)`, processes are not stopped after a period of inactivity: use `withPoolSize(int, long)` to set a cleanup delay.

```java
// src/test/java/com/thebuzzmedia/exiftool/readme/multithread/ExifParser.java

package com.thebuzzmedia.exiftool.readme.multithread;

import com.thebuzzmedia.exiftool.ExifTool;
import com.thebuzzmedia.exiftool.ExifToolBuilder;
import com.thebuzzmedia.exiftool.Tag;
import com.thebuzzmedia.exiftool.core.StandardTag;

import java.io.File;
import java.util.Arrays;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class ExifParser {

  private static final ExifTool exifTool = detect();

  private static ExifTool detect() {
    // A pool of up to 10 exiftool processes, each running in stay_open mode.
    return new ExifToolBuilder()
        .withPoolSize(10)
        .build();
  }

  public static Map<Tag, String> parse(File image) throws Exception {
    return exifTool.getImageMeta(image, Arrays.asList(
        StandardTag.ISO,
        StandardTag.X_RESOLUTION,
        StandardTag.Y_RESOLUTION
    ));
  }

  private static Map<Tag, String> parse(String image) throws Exception {
    return parse(new File(image));
  }

  public static void main(String[] args) throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(10);

    try {
      for (final String image : args) {
        executor.submit(() -> {
          try {
            System.out.println("Tags: " + parse(image));
          }
          catch (Exception ex) {
            ex.printStackTrace();
          }
        });
      }
    } finally {
      executor.shutdown();
      exifTool.close();
    }
  }
}
```

### Performance

You can benchmark the performance of this ExifTool library on your machine by
running the `Benchmark` class in `src/test/java/com/thebuzzmedia/exiftool/Benchmark.java`.

Here is an example output on a Core2 Duo 3.0Ghz E6850 w/ 12GB of RAM (from the original library):

```
Benchmark [tags=49, images=10, iterations=25]
	250 ExifTool process calls, 12250 total operations.

	[-stay_open False]
		Elapsed Time: 97823 ms (97.823 secs)
	[-stay_open True]
		Elapsed Time: 4049 ms (4.049 secs - 24.159792x faster)
```

You can see that utilizing the `-stay_open` functionality provided in ExifTool
you can realize magnitudes times more performance.

Also, the bigger the test you run (more iterations), the bigger the performance
margin.

### Troubleshooting

Below are a few common scenarios you might run into and proposed workarounds for
them.

- I keep getting `UnsupportedFeatureException` exceptions when running ExifTool `stay_open` support.

This exception will only be raised when you attempt to use a feature that
the underlying ExifTool doesn't support. This means you either need to upgrade
your install of ExifTool or skip using the feature.

- I downloaded the newest version of ExifTool, but I keep getting `UnsupportedFeatureException` exceptions.

What is probably happening is that your host system already had ExifTool
installed, and by default this library simply runs the `exiftool` command,
which executes the one in the system path, not the newest version you may have
just downloaded.

You can confirm this by typing `which exiftool` (or `where exiftool` on Windows) to see which one is getting
launched. You can point the library at the correct version by setting the
`exiftool.path` system property, or with the `withPath` method of `ExifToolBuilder`.

- Can the ExifTool class support parsing `InputStreams` instead of File representations of images?

No. Phil has mentioned that enabling daemon mode disables the ability to
stream bytes to ExifTool to process for EXIF data (because ExifTool listens
on the same input stream for processing commands and a terminating `-execute`
sequence, it can't also listen for image `byte[]` data).

Because of this and because of the expectation that ExifTool in daemon mode
will be the primary use-case for this class, `InputStream` parsing is not supported.

- Do I need to manually call `close()` to clean up a daemon ExifTool?

This is done automatically for you when the `exifTool` instance is garbage collected, or
by the cleanup task the library schedules when a daemon instance of ExifTool is created.
Unless you modified the delay of the cleanup task (and set it to 0 or less), the
automatic cleanup is enabled and will clean up those resources for
you after the specified amount of inactivity.

Nevertheless, I suggest you use exiftool with a `try-with-resources` block, or call `close`
when your program stops.

### Reference

- ExifTool by Phil Harvey - https://exiftool.org
- imgscalr - https://github.com/rkalla/imgscalr

### License

This library is released under the Apache 2 License. See [LICENSE](LICENSE).
