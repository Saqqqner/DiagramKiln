package io.github.saqqqner.diagramkiln.internal.geometry;

import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.NodeWithPorts;
import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.Port;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;

import java.util.List;

/**
 * A resolved physical side and a normalized fraction from its top or left end.
 */
public record PortLocation(Side side, double fraction) {
  public static PortLocation resolve(DiagramNode node, Anchor anchor) {
    if (node == null)
      throw new IllegalArgumentException("node must not be null");
    if (anchor == null)
      throw new IllegalArgumentException("anchor must not be null");
    if (node instanceof DiagramGroup)
      throw new IllegalArgumentException("Group " + node.id() + " cannot use explicit anchors");

    return switch (anchor.kind()) {
      case AUTO -> throw new IllegalArgumentException("An explicit anchor is required");
      case SIDE -> new PortLocation(anchor.side().orElseThrow(), 0.5);
      case POINT -> point(anchor);
      case NAMED -> named(node, anchor.name().orElseThrow());
    };
  }

  public Point boxPoint(PositionedNode bounds) {
    double x = bounds.x();
    double y = bounds.y();
    return switch (side) {
      case LEFT -> new Point(x, y + fraction * bounds.height());
      case RIGHT -> new Point(x + bounds.width(), y + fraction * bounds.height());
      case TOP -> new Point(x + fraction * bounds.width(), y);
      case BOTTOM -> new Point(x + fraction * bounds.width(), y + bounds.height());
    };
  }

  public Point project(PositionedNode bounds, DiagramNode node) {
    return NodeGeometry.attachPinned(bounds, node, side, fraction);
  }

  private static PortLocation point(Anchor anchor) {
    double x = anchor.x().orElseThrow();
    double y = anchor.y().orElseThrow();
    if (x == 0)
      return new PortLocation(Side.LEFT, y);
    if (x == 1)
      return new PortLocation(Side.RIGHT, y);
    return new PortLocation(y == 0 ? Side.TOP : Side.BOTTOM, x);
  }

  private static PortLocation named(DiagramNode node, String name) {
    List<Port> ports = node instanceof NodeWithPorts declared ? declared.ports() : List.of();
    Port selected = ports.stream().filter(port -> port.name().equals(name)).findFirst().orElseThrow(
        () -> new IllegalArgumentException("Node " + node.id() + " has no port named " + name));
    Anchor declaration = selected.anchor();
    if (declaration.kind() == Anchor.Kind.POINT)
      return point(declaration);

    Side side = declaration.side().orElseThrow();
    int count = 0;
    int slot = 0;
    for (Port port : ports) {
      if (port.anchor().side().orElse(null) == side) {
        count++;
        if (port.name().equals(name))
          slot = count;
      }
    }
    return new PortLocation(side, slot / (count + 1.0));
  }
}
