package io.github.saqqqner.diagramkiln.internal.sizing;

record Box(String value, double width, double height) {
  Box {
    if (!Double.isFinite(width) || !Double.isFinite(height)) {
      throw new IllegalArgumentException("Text box dimensions overflow");
    }
  }

  static Box rectangle(Lines rows, double pad, double minWidth, double minHeight) {
    double width = 0;
    double height = 0;
    for (var row : rows.rows()) {
      width = Math.max(width, row.width());
      height += row.lineHeight();
    }
    return new Box(rows.value(), Math.ceil(Math.max(minWidth, width + 2 * pad)),
        Math.ceil(Math.max(minHeight, height + 2 * pad)));
  }
}
