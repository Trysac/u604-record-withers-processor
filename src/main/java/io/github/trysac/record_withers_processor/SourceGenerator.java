package io.github.trysac.record_withers_processor;

import java.util.ArrayList;
import java.util.List;

/** Renders the source of the generated withers interface and builder. */
final class SourceGenerator {

  private static final String QUOTE = String.valueOf('"');
  private static final String GENERATED =
      "@javax.annotation.processing.Generated("
          + QUOTE
          + WithersProcessor.class.getName()
          + QUOTE
          + ")";
  private static final String READY = "Ready";
  private static final String NEW_RECORD = "@return the new record";

  private SourceGenerator() {}

  /** Returns the source of the withers interface of the record. */
  static String withers(RecordModel model) {
    List<String> out = new ArrayList<>();
    header(out, model);
    String vis = model.visibility();
    String decl = model.typeDecl();
    String ref = model.recordRef();
    String builder = model.builderName() + model.typeArgs();
    String intro = "Withers and copy for {@link " + model.recordType() + "}.";
    doc(out, "", intro, typeTags(model));
    out.add(GENERATED);
    out.add("%sinterface %s%s {".formatted(vis, model.withersName(), decl));
    for (Component c : model.components()) {
      String summary = "Returns a copy with {@code " + c.name() + "} replaced.";
      String param = "@param " + c.name() + " the new value";
      String result = "@return this record when the value is unchanged, else a new record";
      doc(out, "  ", summary, List.of(param, result));
      out.add("  default %s with%s(%s %s) {".formatted(ref, c.cap(), c.type(), c.name()));
      out.add("    %s self$ = (%s) this;".formatted(ref, ref));
      out.add("    if (%s) {".formatted(same(c)));
      out.add("      return self$;");
      out.add("    }");
      out.add("    return new %s(%s);".formatted(ref, arguments(model, c)));
      out.add("  }");
      out.add("");
    }
    String actionDoc = "@param action receives a builder filled with the current values";
    doc(out, "  ", "Returns a copy changed by the action.", List.of(actionDoc, NEW_RECORD));
    String copy = "  default %s copy(java.util.function.Consumer<? super %s> action) {";
    out.add(copy.formatted(ref, builder));
    out.add("    java.util.Objects.requireNonNull(action);");
    out.add("    %s builder = new %s((%s) this);".formatted(builder, builder, ref));
    out.add("    action.accept(builder);");
    out.add("    return builder.build();");
    out.add("  }");
    out.add("}");
    return String.join("\n", out) + "\n";
  }

  /** Returns the source of the builder of the record. */
  static String builder(RecordModel model) {
    List<String> out = new ArrayList<>();
    header(out, model);
    String name = model.builderName();
    String decl = model.typeDecl();
    String args = model.typeArgs();
    String ref = model.recordRef();
    String self = name + args;
    List<Component> required = new ArrayList<>();
    List<Component> optional = new ArrayList<>();
    for (Component c : model.components()) {
      if (c.nullable()) {
        optional.add(c);
      } else {
        required.add(c);
      }
    }
    doc(out, "", "Builder for {@link " + model.recordType() + "}.", typeTags(model));
    out.add(GENERATED);
    out.add("%sfinal class %s%s {".formatted(model.visibility(), name, decl));
    for (Component c : model.components()) {
      out.add("  private %s %s;".formatted(c.type(), c.name()));
    }
    out.add("");
    out.add("  private %s() {}".formatted(name));
    out.add("");
    out.add("  %s(%s source) {".formatted(name, ref));
    for (Component c : model.components()) {
      out.add("    this.%s = source.%s();".formatted(c.name(), c.name()));
    }
    out.add("  }");
    out.add("");
    String first = required.isEmpty() ? READY + args : stepName(required.get(0)) + args;
    String generics = decl.isEmpty() ? "" : decl + " ";
    doc(out, "  ", "Starts a staged builder.", tags(model, "@return the first stage"));
    out.add("  public static %s%s builder() {".formatted(generics, first));
    out.add("    return new Steps%s();".formatted(args));
    out.add("  }");
    out.add("");
    for (Component c : model.components()) {
      setterDoc(out, "  ", c, "this builder");
      out.add("  public %s %s(%s %s) {".formatted(self, c.name(), c.type(), c.name()));
      out.add("    this.%s = %s;".formatted(c.name(), c.name()));
      out.add("    return this;");
      out.add("  }");
      out.add("");
    }
    doc(out, "  ", "Builds the record; its constructor validates the values.", List.of(NEW_RECORD));
    out.add("  public %s build() {".formatted(ref));
    out.add("    return new %s(%s);".formatted(ref, names(model.components())));
    out.add("  }");
    out.add("");
    for (int i = 0; i < required.size(); i++) {
      Component c = required.get(i);
      String next = (i + 1 < required.size() ? stepName(required.get(i + 1)) : READY) + args;
      doc(out, "  ", "Stage that requires {@code " + c.name() + "}.", typeTags(model));
      out.add("  public interface %s%s {".formatted(stepName(c), decl));
      setterDoc(out, "    ", c, "the next stage");
      out.add("    %s %s(%s %s);".formatted(next, c.name(), c.type(), c.name()));
      out.add("  }");
      out.add("");
    }
    doc(out, "  ", "Final stage: optional components may be set before building.", typeTags(model));
    out.add("  public interface %s%s {".formatted(READY, decl));
    doc(out, "    ", "Builds the record.", List.of(NEW_RECORD));
    out.add("    %s build();".formatted(ref));
    for (Component c : optional) {
      out.add("");
      setterDoc(out, "    ", c, "this stage");
      out.add("    %s%s %s(%s %s);".formatted(READY, args, c.name(), c.type(), c.name()));
    }
    out.add("  }");
    out.add("");
    List<String> stages = new ArrayList<>();
    for (Component c : required) {
      stages.add(stepName(c) + args);
    }
    stages.add(READY + args);
    String steps = "  private static final class Steps%s implements %s {";
    out.add(steps.formatted(decl, String.join(", ", stages)));
    out.add("    private final %s delegate = new %s();".formatted(self, self));
    for (Component c : model.components()) {
      out.add("");
      out.add("    @Override");
      out.add("    public Steps%s %s(%s %s) {".formatted(args, c.name(), c.type(), c.name()));
      out.add("      delegate.%s(%s);".formatted(c.name(), c.name()));
      out.add("      return this;");
      out.add("    }");
    }
    out.add("");
    out.add("    @Override");
    out.add("    public %s build() {".formatted(ref));
    out.add("      return delegate.build();");
    out.add("    }");
    out.add("  }");
    out.add("}");
    return String.join("\n", out) + "\n";
  }

  private static String stepName(Component c) {
    return c.cap() + "Step";
  }

  private static String names(List<Component> components) {
    List<String> names = new ArrayList<>();
    for (Component c : components) {
      names.add(c.name());
    }
    return String.join(", ", names);
  }

  private static String arguments(RecordModel model, Component replaced) {
    List<String> args = new ArrayList<>();
    for (Component c : model.components()) {
      args.add(c.equals(replaced) ? c.name() : "self$." + c.name() + "()");
    }
    return String.join(", ", args);
  }

  private static String same(Component c) {
    String current = "self$." + c.name() + "()";
    String next = c.name();
    return switch (c.kind()) {
      case BOOLEAN, BYTE, SHORT, INT, LONG, CHAR, ARRAY -> current + " == " + next;
      case FLOAT -> "Float.compare(" + current + ", " + next + ") == 0";
      case DOUBLE -> "Double.compare(" + current + ", " + next + ") == 0";
      default -> "java.util.Objects.equals(" + current + ", " + next + ")";
    };
  }

  private static void header(List<String> out, RecordModel model) {
    if (!model.packageName().isEmpty()) {
      out.add("package " + model.packageName() + ";");
      out.add("");
    }
  }

  private static List<String> typeTags(RecordModel model) {
    List<String> tags = new ArrayList<>();
    for (String name : model.typeParamNames()) {
      tags.add("@param <" + name + "> a type parameter of the record");
    }
    return tags;
  }

  private static List<String> tags(RecordModel model, String more) {
    List<String> tags = typeTags(model);
    tags.add(more);
    return tags;
  }

  private static void setterDoc(List<String> out, String indent, Component c, String returned) {
    String param = "@param " + c.name() + " the new value";
    doc(out, indent, "Sets {@code " + c.name() + "}.", List.of(param, "@return " + returned));
  }

  private static void doc(List<String> out, String indent, String summary, List<String> tags) {
    out.add(indent + "/**");
    out.add(indent + " * " + summary);
    if (!tags.isEmpty()) {
      out.add(indent + " *");
      for (String tag : tags) {
        out.add(indent + " * " + tag);
      }
    }
    out.add(indent + " */");
  }
}
