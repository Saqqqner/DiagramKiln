package io.github.saqqqner.diagramkiln.layout;

import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.geometry.PortLocation;

import java.util.List;

final class PortRouteCheck {
  private static final double TOLERANCE = 0.00001;

  private PortRouteCheck() {
  }

  static void raw(int edgeIndex, boolean source, List<Point> absolute, PositionedNode bounds,
      PortLocation expected) {
    Point box = expected.boxPoint(bounds);
    String context = "Edge " + edgeIndex + (source ? " source" : " target") + " " + expected.side();
    if (absolute.isEmpty())
      throw new IllegalArgumentException(
          context + " expected raw box point " + box + ", actual route has no points");

    int step = source ? 1 : -1;
    int end = source ? 0 : absolute.size() - 1;
    Point terminal = absolute.get(end);
    if (!nearZero(terminal.x() - box.x()) || !nearZero(terminal.y() - box.y()))
      throw new IllegalArgumentException(
          context + " expected raw box point " + box + ", actual " + terminal);

    for (int i = end + step; i >= 0 && i < absolute.size(); i += step) {
      Point next = absolute.get(i);
      double dx = next.x() - terminal.x();
      double dy = next.y() - terminal.y();
      if (nearZero(dx) && nearZero(dy))
        continue;

      boolean outward = switch (expected.side()) {
        case LEFT -> -dx > TOLERANCE && nearZero(dy);
        case RIGHT -> dx > TOLERANCE && nearZero(dy);
        case TOP -> -dy > TOLERANCE && nearZero(dx);
        case BOTTOM -> dy > TOLERANCE && nearZero(dx);
      };
      if (!outward)
        throw new IllegalArgumentException(context + " expected an outward normal at " + box
            + ", actual segment from " + terminal + " to " + next);
      return;
    }
    throw new IllegalArgumentException(context + " expected an outward normal at " + box
        + ", actual route has no distinct point from " + terminal);
  }

  private static boolean nearZero(double value) {
    return Math.abs(value) <= TOLERANCE;
  }
}
