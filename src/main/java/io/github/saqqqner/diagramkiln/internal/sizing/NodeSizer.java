package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.TextStyle;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;

final class NodeSizer {
  private static final int SAMPLES = 16;
  private final TextWrapper wrapper;

  NodeSizer(TextWrapper wrapper) {
    this.wrapper = wrapper;
  }

  Box size(String text, NodeStyle style, TargetSizeOptions target, NodeSize base) {
    var font = new TextStyle(style.fontSize(), style.bold());
    boolean grow = target.mode() == SizeMode.GROW_ONLY;
    double minWidth = grow ? Math.max(base.width(), target.minWidth()) : target.minWidth();
    double minHeight = grow ? Math.max(base.height(), target.minHeight()) : target.minHeight();
    double pad = target.padding();
    boolean wrap = target.mode() == SizeMode.WRAP;
    double cap = wrap
        ? Math.max(Math.ceil(minWidth), Math.floor(target.maxWidth()))
        : Double.POSITIVE_INFINITY;
    if (style.shape() == NodeShape.RECTANGLE && (!style.rounded() || style.arcSize() == 0)) {
      var rows = wrapper.wrap(text, font, cap - 2 * pad, target.wrapMode());
      return Box.rectangle(rows, pad, minWidth, minHeight);
    }

    var natural = wrapper.wrap(text, font, Double.POSITIVE_INFINITY, target.wrapMode());
    double naturalWidth = widest(natural);
    if (!wrap) {
      double limit = Math.max(Math.ceil(minWidth), Math.ceil(2 * (naturalWidth + 2 * pad)));
      return search(style, natural, pad, minWidth, minHeight, limit, null).box();
    }

    // Force one cluster per row, including clusters whose advance is zero.
    double clusterWidth = widest(wrapper.wrap(text, font, -1, target.wrapMode()));
    // At a pointed tip an exact-width row cannot fit at any height.
    double usable = style.shape() == NodeShape.RECTANGLE ? cap : Math.nextDown(cap);
    double upper = Math.min(naturalWidth, usable - 2 * pad);
    double lower = Math.min(clusterWidth, upper);
    Candidate best = null;
    Lines previous = null;
    for (int i = SAMPLES - 1; i >= 0; i--) {
      double inner = sample(lower, upper, i);
      Lines rows = inner == naturalWidth
          ? natural
          : wrapper.wrap(text, font, inner, target.wrapMode());
      if (!rows.equals(previous)) {
        best = search(style, rows, pad, minWidth, minHeight, cap, best);
        previous = rows;
      }
      if (inner == lower) {
        break;
      }
    }
    if (best == null) {
      var retry = upper == clusterWidth
          ? previous
          : wrapper.wrap(text, font, clusterWidth, target.wrapMode());
      double required = Math.max(Math.ceil(minWidth),
          ShapeFit.minimumWidth(style, clusterWidth + 2 * pad));
      best = search(style, retry, pad, minWidth, minHeight, required, null);
    }
    return best.box();
  }

  private double widest(Lines lines) {
    return lines.rows().stream().mapToDouble(row -> row.width()).max().orElseThrow();
  }

  private Candidate search(NodeStyle style, Lines rows, double pad, double minWidth,
      double minHeight, double limit, Candidate best) {
    // Prefer legal line breaks. When every arrangement splits a token, optimize area as usual.
    if (best != null && !best.forcedBreak() && rows.forcedBreak()) {
      return best;
    }
    var bounds = Box.rectangle(rows, pad, minWidth, minHeight);
    var fit = new ShapeFit(style, rows, pad);
    double first = Math.max(bounds.width(), fit.minimumWidth());
    if (!Double.isFinite(limit)) {
      throw new IllegalArgumentException("Shape width overflow");
    }
    if (first > limit) {
      return best;
    }
    double previous = 0;
    for (int i = 0; i < SAMPLES; i++) {
      double width = Math.ceil(sample(first, limit, i));
      if (width == previous) {
        continue;
      }
      previous = width;
      double height = fit.minimumHeight(width, bounds.height());
      var candidate = new Candidate(new Box(rows.value(), width, height), rows.rows().size(),
          rows.forcedBreak());
      if (best == null || candidate.betterThan(best)) {
        best = candidate;
      }
      if (height == bounds.height() || width == limit) {
        break;
      }
    }
    return best;
  }

  private double sample(double first, double last, int index) {
    return index == SAMPLES - 1 ? last : first + (last - first) * (index / (SAMPLES - 1.0));
  }

  private record Candidate(Box box, int rowCount, boolean forcedBreak) {
    Candidate {
      if (!Double.isFinite(box.width() * box.height())) {
        throw new IllegalArgumentException("Shape area overflow");
      }
    }

    boolean betterThan(Candidate other) {
      if (forcedBreak != other.forcedBreak) {
        return !forcedBreak;
      }
      double area = box.width() * box.height();
      double otherArea = other.box.width() * other.box.height();
      if (area != otherArea) {
        return area < otherArea;
      }
      return rowCount != other.rowCount
          ? rowCount < other.rowCount
          : box.width() < other.box.width();
    }
  }
}
