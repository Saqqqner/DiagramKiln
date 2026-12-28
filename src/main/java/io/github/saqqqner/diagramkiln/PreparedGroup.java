package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.style.GroupStyle;

/** Created only from recursively prepared, immutable children. */
record PreparedGroup(String id, String label, DiagramData diagram, GroupStyle groupStyle,
    double minimumWidth) implements GroupHeaderLayout {
  PreparedGroup {
    if (!Double.isFinite(minimumWidth) || minimumWidth <= 0) {
      throw new IllegalArgumentException(
          "Group " + id + " minimum width must be finite and positive");
    }
  }
}
