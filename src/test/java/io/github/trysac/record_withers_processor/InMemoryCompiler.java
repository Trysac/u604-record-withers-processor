package io.github.trysac.record_withers_processor;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.FileObject;
import javax.tools.ForwardingJavaFileManager;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

/** Compiles Java sources in memory with the processor under test. */
final class InMemoryCompiler {

  /** Outcome of one compilation; the messages include warnings. */
  record Result(
      boolean success,
      List<String> errorMessages,
      Map<String, String> generatedSources,
      ClassLoader loader) {

    Object run() throws ReflectiveOperationException {
      Class<?> probe = loader.loadClass("demo.Probe");
      return probe.getMethod("run").invoke(null);
    }
  }

  private InMemoryCompiler() {}

  static Result compile(Map<String, String> sources) {
    JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
    DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    StandardJavaFileManager standard =
        compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8);
    try (Memory memory = new Memory(standard)) {
      List<JavaFileObject> units = new ArrayList<>();
      for (Map.Entry<String, String> entry : new TreeMap<>(sources).entrySet()) {
        units.add(new SourceFile(entry.getKey(), entry.getValue()));
      }
      List<String> options =
          List.of("-Xlint:all,-auxiliaryclass,-processing", "-Werror", "-classpath", classpath());
      JavaCompiler.CompilationTask task =
          compiler.getTask(null, memory, diagnostics, options, null, units);
      task.setProcessors(List.of(new WithersProcessor()));
      boolean success = Boolean.TRUE.equals(task.call());
      return new Result(success, messages(diagnostics), memory.generated(), memory.loader());
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static String classpath() {
    try {
      return Path.of(Withers.class.getProtectionDomain().getCodeSource().getLocation().toURI())
          .toString();
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  private static List<String> messages(DiagnosticCollector<JavaFileObject> diagnostics) {
    List<String> messages = new ArrayList<>();
    for (Diagnostic<? extends JavaFileObject> d : diagnostics.getDiagnostics()) {
      if (d.getKind() != Diagnostic.Kind.NOTE) {
        messages.add(d.getMessage(Locale.ROOT));
      }
    }
    return messages;
  }

  private static final class SourceFile extends SimpleJavaFileObject {
    private final String code;

    SourceFile(String className, String code) {
      super(URI.create("mem:///" + className.replace('.', '/') + ".java"), Kind.SOURCE);
      this.code = code;
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
      return code;
    }
  }

  private static final class MemoryFile extends SimpleJavaFileObject {
    private final ByteArrayOutputStream bytes = new ByteArrayOutputStream();

    MemoryFile(String className, Kind kind) {
      super(URI.create("mem:///" + className.replace('.', '/') + kind.extension), kind);
    }

    @Override
    public OutputStream openOutputStream() {
      return bytes;
    }

    @Override
    public CharSequence getCharContent(boolean ignoreEncodingErrors) {
      return text();
    }

    String text() {
      return bytes.toString(StandardCharsets.UTF_8);
    }

    byte[] data() {
      return bytes.toByteArray();
    }
  }

  private static final class Memory extends ForwardingJavaFileManager<StandardJavaFileManager> {
    private final Map<String, MemoryFile> classes = new HashMap<>();
    private final Map<String, MemoryFile> sources = new TreeMap<>();

    Memory(StandardJavaFileManager delegate) {
      super(delegate);
    }

    @Override
    public JavaFileObject getJavaFileForOutput(
        Location location, String className, JavaFileObject.Kind kind, FileObject sibling) {
      MemoryFile file = new MemoryFile(className, kind);
      if (kind == JavaFileObject.Kind.SOURCE) {
        sources.put(className, file);
      } else {
        classes.put(className, file);
      }
      return file;
    }

    Map<String, String> generated() {
      Map<String, String> out = new TreeMap<>();
      for (Map.Entry<String, MemoryFile> entry : sources.entrySet()) {
        out.put(entry.getKey(), entry.getValue().text());
      }
      return out;
    }

    ClassLoader loader() {
      Map<String, byte[]> bytes = new HashMap<>();
      for (Map.Entry<String, MemoryFile> entry : classes.entrySet()) {
        bytes.put(entry.getKey(), entry.getValue().data());
      }
      return new MemoryLoader(bytes, InMemoryCompiler.class.getClassLoader());
    }
  }

  private static final class MemoryLoader extends ClassLoader {
    private final Map<String, byte[]> classes;

    MemoryLoader(Map<String, byte[]> classes, ClassLoader parent) {
      super(parent);
      this.classes = classes;
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
      byte[] data = classes.get(name);
      if (data == null) {
        throw new ClassNotFoundException(name);
      }
      return defineClass(name, data, 0, data.length);
    }
  }
}
