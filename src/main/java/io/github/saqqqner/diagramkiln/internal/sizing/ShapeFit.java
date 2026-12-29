package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;

final class ShapeFit {
  private final NodeStyle style;
  private final double[] horizontal;
  private final double[] vertical;
  private final double widest;

  ShapeFit(NodeStyle style, Lines rows, double pad) {
    this.style = style;
    horizontal = new double[rows.rows().size()];
    vertical = new double[horizontal.length];
    double height = 0;
    for (var row : rows.rows()) {
      height += row.lineHeight();
    }
    // Store twice each farthest corner's distance from the center, once per arrangement.
    double y = -height / 2;
    double max = 0;
    for (int i = 0; i < horizontal.length; i++) {
      var row = rows.rows().get(i);
      horizontal[i] = row.width() + 2 * pad;
      max = Math.max(max, horizontal[i]);
      double bottom = y + row.lineHeight();
      vertical[i] = 2 * (Math.max(-y, bottom) + pad);
      y = bottom;
    }
    widest = max;
  }

  ShapeFit(NodeStyle style, double contentWidth, double contentHeight, double pad) {
    this.style = style;
    widest = contentWidth + 2 * pad;
    horizontal = new double[]
    {widest
    };
    vertical = new double[]
    {contentHeight + 2 * pad
    };
  }

  static boolean contains(NodeStyle style, Lines rows, double pad, double width, double height) {
    return new ShapeFit(style, rows, pad).contains(width, height);
  }

  double minimumWidth() {
    return minimumWidth(style, widest);
  }

  static double minimumWidth(NodeStyle style, double widest) {
    double pixels = Math.ceil(widest);
    return style.shape() == NodeShape.RECTANGLE
        ? pixels
        : Math.max(pixels + 1, Math.ceil(Math.nextUp(widest)));
  }

  double minimumHeight(double width, double floor) {
    if (contains(width, floor)) {
      return floor;
    }
    double low;
    double high = floor;
    do {
      low = high;
      high *= 2;
      if (!Double.isFinite(high)) {
        throw new IllegalArgumentException("Shape height overflow");
      }
    }
    while (!contains(width, high));
    while (true) {
      double middle = Math.floor(low + (high - low) / 2);
      // Adjacent representable values can be more than one pixel apart.
      if (middle <= low || middle >= high) {
        return high;
      }
      if (contains(width, middle)) {
        high = middle;
      }
      else {
        low = middle;
      }
    }
  }

  private boolean contains(double width, double height) {
    if (width < widest || (width == widest && style.shape() != NodeShape.RECTANGLE)) {
      return false;
    }
    double diameter = style.rounded()
        ? Math.min(width, height) * Math.min(1, style.arcSize() / 50)
        : 0;
    for (int i = 0; i < horizontal.length; i++) {
      double x = horizontal[i];
      double y = vertical[i];
      if (y > height) {
        return false;
      }
      double u = x / width;
      double v = y / height;
      boolean inside = switch (style.shape()) {
        case DIAMOND -> u + v <= 1;
        case ELLIPSE -> u * u + v * v <= 1;
        case RECTANGLE -> Math.hypot(Math.max(0, diameter - (width - x)),
            Math.max(0, diameter - (height - y))) <= diameter;
      };
      if (!inside) {
        return false;
      }
    }
    return true;
  }
}
