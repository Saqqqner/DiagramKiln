package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.TextStyle;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import java.util.List;

final class NodeSizer {
  private static final int SAMPLES = 16;
  private final TextWrapper wrapper;

  NodeSizer(TextWrapper wrapper) {
    this.wrapper = wrapper;
  }

  Box size(String text, NodeStyle style, TargetSizeOptions target, NodeSize base) {
    return size(text, style, target, base, false).box();
  }

  IconFit sizeWithIcon(String text, NodeStyle style, TargetSizeOptions target, NodeSize base) {
    var match = size(text, style, target, base, true);
    return new IconFit(match.box(), match.content());
  }

  private Candidate size(String text, NodeStyle style, TargetSizeOptions target, NodeSize base,
      boolean icon) {
    boolean grow = target.mode() == SizeMode.GROW_ONLY;
    double minWidth = grow ? Math.max(base.width(), target.minWidth()) : target.minWidth();
    double minHeight = grow ? Math.max(base.height(), target.minHeight()) : target.minHeight();
    double pad = target.padding();
    double cap = Box.widthLimit(target);
    if (icon && text.isEmpty()) {
      return iconOnly(style, pad, minWidth, minHeight, cap);
    }
    var font = new TextStyle(style.fontSize(), style.bold());
    double inset = icon ? IconContent.TEXT_INSET : 0;
    if (plainRectangle(style)) {
      var rows = wrapper.wrap(text, font, cap - 2 * pad - inset, target.wrapMode());
      var content = icon ? iconContent(rows) : null;
      return new Candidate(bounds(rows, content, pad, minWidth, minHeight), rows, content);
    }

    var natural = wrapper.wrap(text, font, Double.POSITIVE_INFINITY, target.wrapMode());
    double naturalWidth = widest(natural);
    if (target.mode() != SizeMode.WRAP) {
      double padded = naturalWidth + inset + 2 * pad;
      double limit = unwrappedLimit(style, padded, minWidth);
      return search(style, natural, icon, pad, minWidth, minHeight, limit, null);
    }

    // Force one cluster per row, including clusters whose advance is zero.
    double clusterWidth = widest(wrapper.wrap(text, font, -1, target.wrapMode()));
    // Reserve a whole pixel across both tips. Subpixel gaps can require enormous heights.
    double usable = style.shape() == NodeShape.RECTANGLE ? cap : cap - 1;
    double upper = Math.min(naturalWidth, usable - 2 * pad - inset);
    double lower = Math.min(clusterWidth, upper);
    Candidate best = null;
    Lines previous = null;
    for (int i = SAMPLES - 1; i >= 0; i--) {
      double inner = sample(lower, upper, i);
      Lines rows = inner == naturalWidth
          ? natural
          : wrapper.wrap(text, font, inner, target.wrapMode());
      if (!rows.equals(previous)) {
        best = search(style, rows, icon, pad, minWidth, minHeight, cap, best);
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
          ShapeFit.minimumWidth(style, clusterWidth + inset + 2 * pad));
      best = search(style, retry, icon, pad, minWidth, minHeight, required, null);
    }
    return best;
  }

  private Candidate iconOnly(NodeStyle style, double pad, double minWidth, double minHeight,
      double cap) {
    var content = new IconContent(0, 0, false);
    var rows = new Lines("", List.of(), false);
    var bounds = bounds(rows, content, pad, minWidth, minHeight);
    if (plainRectangle(style)) {
      return new Candidate(bounds, rows, content);
    }
    var fit = new ShapeFit(style, content.width(), content.height(), pad);
    double unwrapped = unwrappedLimit(style, content.width() + 2 * pad, minWidth);
    double limit = Math.max(fit.minimumWidth(), Math.min(cap, unwrapped));
    return search(rows, bounds, fit, content, limit, null);
  }

  private boolean plainRectangle(NodeStyle style) {
    return style.shape() == NodeShape.RECTANGLE && (!style.rounded() || style.arcSize() == 0);
  }

  private double unwrappedLimit(NodeStyle style, double paddedWidth, double minWidth) {
    return Math.max(Math.ceil(minWidth),
        Math.max(ShapeFit.minimumWidth(style, paddedWidth), Math.ceil(2 * paddedWidth)));
  }

  private double widest(Lines lines) {
    return lines.rows().stream().mapToDouble(row -> row.width()).max().orElseThrow();
  }

  private IconContent iconContent(Lines rows) {
    double width = 0;
    double height = 0;
    for (var row : rows.rows()) {
      width = Math.max(width, row.width());
      height += row.lineHeight();
    }
    return new IconContent(width, height, true);
  }

  private Box bounds(Lines rows, IconContent content, double pad, double minWidth,
      double minHeight) {
    return content == null
        ? Box.rectangle(rows, pad, minWidth, minHeight)
        : new Box(rows.value(), Math.ceil(Math.max(minWidth, content.width() + 2 * pad)),
            Math.ceil(Math.max(minHeight, content.height() + 2 * pad)));
  }

  private Candidate search(NodeStyle style, Lines rows, boolean icon, double pad, double minWidth,
      double minHeight, double limit, Candidate best) {
    var content = icon ? iconContent(rows) : null;
    var bounds = bounds(rows, content, pad, minWidth, minHeight);
    var fit = content == null
        ? new ShapeFit(style, rows, pad)
        : new ShapeFit(style, content.width(), content.height(), pad);
    return search(rows, bounds, fit, content, limit, best);
  }

  private Candidate search(Lines rows, Box bounds, ShapeFit fit, IconContent content, double limit,
      Candidate best) {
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
      var candidate = new Candidate(new Box(rows.value(), width, height), rows, content);
      if (!Double.isFinite(width * height)) {
        throw new IllegalArgumentException("Shape area overflow");
      }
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

  private record Candidate(Box box, int rowCount, boolean forcedBreak, IconContent content) {
    Candidate(Box box, Lines rows, IconContent content) {
      this(box, rows.rows().size(), rows.forcedBreak(), content);
    }

    boolean betterThan(Candidate other) {
      double area = box.width() * box.height();
      double otherArea = other.box.width() * other.box.height();
      // Spend at most 25% extra area to keep words intact.
      if (forcedBreak != other.forcedBreak) {
        return forcedBreak ? area < otherArea / 1.25 : area / 1.25 <= otherArea;
      }
      if (area != otherArea) {
        return area < otherArea;
      }
      return rowCount != other.rowCount
          ? rowCount < other.rowCount
          : box.width() < other.box.width();
    }
  }
}
