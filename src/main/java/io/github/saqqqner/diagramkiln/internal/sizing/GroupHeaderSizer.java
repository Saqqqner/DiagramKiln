package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.TextStyle;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;

final class GroupHeaderSizer {
  private final TextWrapper wrapper;

  GroupHeaderSizer(TextWrapper wrapper) {
    this.wrapper = wrapper;
  }

  Box size(DiagramGroup group, TargetSizeOptions target) {
    var style = group.groupStyle();
    var font = new TextStyle(style.fontSize(), style.bold());
    double width = Box.widthLimit(target) - 2 * target.padding();
    var lines = wrapper.wrap(group.label(), font, width, target.wrapMode());
    return Box.rectangle(lines, target.padding(), target.minWidth(),
        Math.max(style.headerHeight(), target.minHeight()));
  }
}
