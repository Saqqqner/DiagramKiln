package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.DiagramEdge;
import io.github.saqqqner.diagramkiln.TextStyle;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;

final class EdgeLabelSizer {
  private final TextWrapper wrapper;

  EdgeLabelSizer(TextWrapper wrapper) {
    this.wrapper = wrapper;
  }

  Box size(DiagramEdge edge, TargetSizeOptions target, EdgeLabelSize fallback) {
    var style = edge.style();
    var font = new TextStyle(style.fontSize(), style.bold());
    double width = target.mode() == SizeMode.WRAP
        ? Math.floor(target.maxWidth()) - 2 * target.padding()
        : Double.POSITIVE_INFINITY;
    var lines = wrapper.wrap(edge.label(), font, width, target.wrapMode());
    boolean grow = target.mode() == SizeMode.GROW_ONLY;
    return Box.rectangle(lines, target.padding(),
        grow ? Math.max(fallback.width(), target.minWidth()) : target.minWidth(),
        grow ? Math.max(fallback.height(), target.minHeight()) : target.minHeight());
  }
}
