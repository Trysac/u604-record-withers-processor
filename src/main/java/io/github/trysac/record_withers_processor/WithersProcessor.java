package io.github.trysac.record_withers_processor;

import java.io.IOException;
import java.io.Writer;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import javax.annotation.processing.AbstractProcessor;
import javax.annotation.processing.RoundEnvironment;
import javax.lang.model.SourceVersion;
import javax.lang.model.element.AnnotationMirror;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.RecordComponentElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.TypeParameterElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.tools.Diagnostic;
import javax.tools.JavaFileObject;

/** Annotation processor behind {@link Withers}; it generates a withers interface and a builder. */
public final class WithersProcessor extends AbstractProcessor {

  static final String NOT_A_RECORD = "@Withers can only be applied to records";
  static final String PRIVATE_RECORD = "@Withers needs a record that is not private";

  /** Creates the processor; javac calls this constructor. */
  public WithersProcessor() {}

  @Override
  public Set<String> getSupportedAnnotationTypes() {
    return Set.of(Withers.class.getCanonicalName());
  }

  @Override
  public SourceVersion getSupportedSourceVersion() {
    return SourceVersion.latestSupported();
  }

  @Override
  public boolean process(Set<? extends TypeElement> annotations, RoundEnvironment roundEnv) {
    for (Element element : roundEnv.getElementsAnnotatedWith(Withers.class)) {
      handle(element);
    }
    return false;
  }

  private void handle(Element element) {
    if (element.getKind() != ElementKind.RECORD) {
      error(element, NOT_A_RECORD);
      return;
    }
    if (anyPrivate(element)) {
      error(element, PRIVATE_RECORD);
      return;
    }
    RecordModel model = model((TypeElement) element);
    write(model, model.withersName(), SourceGenerator.withers(model), element);
    write(model, model.builderName(), SourceGenerator.builder(model), element);
  }

  private RecordModel model(TypeElement type) {
    Elements elements = processingEnv.getElementUtils();
    String pkg = elements.getPackageOf(type).getQualifiedName().toString();
    Deque<String> names = new ArrayDeque<>();
    Element current = type;
    while (current instanceof TypeElement enclosing) {
      names.addFirst(enclosing.getSimpleName().toString());
      current = enclosing.getEnclosingElement();
    }
    List<String> decls = new ArrayList<>();
    List<String> params = new ArrayList<>();
    for (TypeParameterElement parameter : type.getTypeParameters()) {
      String name = parameter.getSimpleName().toString();
      params.add(name);
      decls.add(declaration(parameter, name));
    }
    List<Component> comps = new ArrayList<>();
    for (RecordComponentElement component : type.getRecordComponents()) {
      comps.add(component(component));
    }
    String qualified = type.getQualifiedName().toString();
    String base = String.join("", names);
    boolean isPublic = allPublic(type);
    return new RecordModel(pkg, qualified, base, isPublic, decls, params, comps);
  }

  private static String declaration(TypeParameterElement parameter, String name) {
    List<String> bounds = new ArrayList<>();
    for (TypeMirror bound : parameter.getBounds()) {
      String text = bound.toString();
      if (!text.equals("java.lang.Object")) {
        bounds.add(text);
      }
    }
    return bounds.isEmpty() ? name : name + " extends " + String.join(" & ", bounds);
  }

  private static Component component(RecordComponentElement element) {
    TypeMirror type = element.asType();
    String name = element.getSimpleName().toString();
    return new Component(name, type.toString(), type.getKind(), isNullable(element));
  }

  private static boolean isNullable(RecordComponentElement element) {
    List<AnnotationMirror> mirrors = new ArrayList<>(element.getAnnotationMirrors());
    mirrors.addAll(element.asType().getAnnotationMirrors());
    ExecutableElement accessor = element.getAccessor();
    if (accessor != null) {
      mirrors.addAll(accessor.getAnnotationMirrors());
    }
    for (AnnotationMirror mirror : mirrors) {
      Element annotation = mirror.getAnnotationType().asElement();
      if (annotation.getSimpleName().contentEquals("Nullable")) {
        return true;
      }
    }
    return false;
  }

  private static boolean anyPrivate(Element element) {
    for (Element e = element; e instanceof TypeElement; e = e.getEnclosingElement()) {
      if (e.getModifiers().contains(Modifier.PRIVATE)) {
        return true;
      }
    }
    return false;
  }

  private static boolean allPublic(Element element) {
    for (Element e = element; e instanceof TypeElement; e = e.getEnclosingElement()) {
      if (!e.getModifiers().contains(Modifier.PUBLIC)) {
        return false;
      }
    }
    return true;
  }

  private void write(RecordModel model, String simpleName, String source, Element origin) {
    String qualified = model.qualified(simpleName);
    try {
      JavaFileObject file = processingEnv.getFiler().createSourceFile(qualified, origin);
      try (Writer writer = file.openWriter()) {
        writer.write(source);
      }
    } catch (IOException ignored) {
      error(origin, "@Withers could not generate " + qualified);
    }
  }

  private void error(Element element, String message) {
    processingEnv.getMessager().printMessage(Diagnostic.Kind.ERROR, message, element);
  }
}
