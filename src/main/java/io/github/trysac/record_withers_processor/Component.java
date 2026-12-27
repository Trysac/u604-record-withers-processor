package io.github.trysac.record_withers_processor;

import javax.lang.model.type.TypeKind;

/** One record component as the generator sees it. */
record Component(String name, String type, TypeKind kind, boolean nullable) {

  /** Returns the component name with its first character in upper case. */
  String cap() {
    int first = name.codePointAt(0);
    StringBuilder text = new StringBuilder();
    text.appendCodePoint(Character.toUpperCase(first));
    text.append(name, Character.charCount(first), name.length());
    return text.toString();
  }
}
