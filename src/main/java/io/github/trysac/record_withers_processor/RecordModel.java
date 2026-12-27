package io.github.trysac.record_withers_processor;

import java.util.List;

/** Everything the generator needs to know about an annotated record. */
record RecordModel(
    String packageName,
    String recordType,
    String baseName,
    boolean isPublic,
    List<String> typeParamDecls,
    List<String> typeParamNames,
    List<Component> components) {

  RecordModel {
    typeParamDecls = List.copyOf(typeParamDecls);
    typeParamNames = List.copyOf(typeParamNames);
    components = List.copyOf(components);
  }

  /** Type parameter declarations such as {@code <A, B extends Number>}, or an empty string. */
  String typeDecl() {
    return wrap(typeParamDecls);
  }

  /** Type arguments such as {@code <A, B>}, or an empty string. */
  String typeArgs() {
    return wrap(typeParamNames);
  }

  /** The record type with its type arguments. */
  String recordRef() {
    return recordType + typeArgs();
  }

  /** The access modifier prefix of the generated types. */
  String visibility() {
    return isPublic ? "public " : "";
  }

  /** Simple name of the generated withers interface. */
  String withersName() {
    return baseName + "Withers";
  }

  /** Simple name of the generated builder. */
  String builderName() {
    return baseName + "Builder";
  }

  /** Qualifies a simple name with the package of the record. */
  String qualified(String simpleName) {
    return packageName.isEmpty() ? simpleName : packageName + "." + simpleName;
  }

  private static String wrap(List<String> items) {
    return items.isEmpty() ? "" : "<" + String.join(", ", items) + ">";
  }
}
