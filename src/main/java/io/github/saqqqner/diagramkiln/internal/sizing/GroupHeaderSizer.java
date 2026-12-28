package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.TextStyle;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;

final class GroupHeaderSizer {
  private final TextWrapper wrapper;

  GroupHeaderSizer(TextWrapper wrapper) {
    this.wrapper = wrapper;
  }

  Box size(DiagramGroup group, TargetSizeOptions target) {
    var style = group.groupStyle();
    var font = new TextStyle(style.fontSize(), style.bold());
    double width = target.mode() == SizeMode.WRAP
        ? Math.floor(target.maxWidth()) - 2 * target.padding()
        : Double.POSITIVE_INFINITY;
    var lines = wrapper.wrap(group.label(), font, width, target.wrapMode());
    return Box.rectangle(lines, target.padding(), target.minWidth(),
        Math.max(style.headerHeight(), target.minHeight()));
  }
}
