package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.TextMetrics;
import java.util.List;

record Lines(String value, List<TextMetrics> rows, boolean forcedBreak) {
  Lines {
    rows = List.copyOf(rows);
  }
}
