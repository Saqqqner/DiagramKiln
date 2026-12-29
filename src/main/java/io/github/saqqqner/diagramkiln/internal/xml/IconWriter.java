package io.github.saqqqner.diagramkiln.internal.xml;

import static io.github.saqqqner.diagramkiln.internal.sizing.IconContent.ICON_SIZE;
import static io.github.saqqqner.diagramkiln.internal.sizing.IconContent.TEXT_INSET;

import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.sizing.IconContent;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import java.util.Optional;
import org.w3c.dom.Element;

final class IconWriter {
  private static final int FIT_ROUNDING_ULPS = 4;

  private IconWriter() {
  }

  record Placement(double left, double top, double textLeft, double textWidth) {
  }

  static Placement place(DiagramNode input, PositionedNode bounds, Optional<IconContent> measured) {
    double top = (bounds.height() - ICON_SIZE) / 2;
    if (top < 0) {
      throw new IllegalArgumentException("Icon does not fit node '" + input.id() + "'");
    }
    double stripWidth = stripWidth(input.style(), bounds);
    double tolerance = FIT_ROUNDING_ULPS * Math.ulp(stripWidth);
    if (ICON_SIZE - stripWidth > tolerance) {
      throw new IllegalArgumentException("Icon does not fit node '" + input.id() + "'");
    }

    boolean hasText = measured.map(IconContent::hasText).orElse(!input.label().isEmpty());
    if (!hasText) {
      return new Placement((bounds.width() - ICON_SIZE) / 2, top, 0, 0);
    }

    double contentWidth = measured.map(IconContent::width).orElse(stripWidth);
    double textWidth = measured.map(IconContent::textWidth).orElse(stripWidth - TEXT_INSET);
    if (measured.isEmpty() && textWidth <= tolerance) {
      throw new IllegalArgumentException(
          "Icon leaves no space for text in node '" + input.id() + "'");
    }
    if (contentWidth - stripWidth > tolerance) {
      throw new IllegalArgumentException("Icon and text do not fit node '" + input.id() + "'");
    }
    double left = (bounds.width() - contentWidth) / 2;
    return new Placement(left, top, left + TEXT_INSET, textWidth);
  }

  private static double stripWidth(NodeStyle style, PositionedNode bounds) {
    // The outlines are horizontally and vertically symmetric. Intersect the top of the strip
    // with the outline to find the width at which all four corners fit.
    double height = bounds.height();
    double width = bounds.width();
    double clearance = height - ICON_SIZE;
    double clearanceRatio = clearance / height;
    return switch (style.shape()) {
      case DIAMOND -> width * clearanceRatio;
      case ELLIPSE -> width * Math.sqrt(clearanceRatio * (1 + ICON_SIZE / height));
      case RECTANGLE -> {
        double radius = style.rounded()
            ? Math.min(width, height) * Math.min(0.5, style.arcSize() / 100)
            : 0;
        double toTop = clearance / 2;
        if (toTop >= radius) {
          yield width;
        }
        double ratio = toTop / radius;
        double inset = radius * (1 - Math.sqrt(Math.max(0, ratio * (2 - ratio))));
        yield width - 2 * inset;
      }
    };
  }

  static void append(Element root, String id, String parent, Icons icon, String fontColor,
      Placement placement) {
    var document = root.getOwnerDocument();
    var cell = document.createElement("mxCell");
    cell.setAttribute("id", id);
    cell.setAttribute("parent", parent);
    cell.setAttribute("vertex", "1");
    cell.setAttribute("connectable", "0");
    cell.setAttribute("style", StyleWriter.icon(IconArtwork.image(icon, fontColor)));
    var geometry = document.createElement("mxGeometry");
    geometry.setAttribute("as", "geometry");
    geometry.setAttribute("x", Double.toString(placement.left()));
    geometry.setAttribute("y", Double.toString(placement.top()));
    geometry.setAttribute("width", Double.toString(ICON_SIZE));
    geometry.setAttribute("height", Double.toString(ICON_SIZE));
    cell.appendChild(geometry);
    root.appendChild(cell);
  }
}
