package io.github.saqqqner.diagramkiln.layout;

import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.geometry.PortLocation;

/**
 * Resolves explicit endpoint selections for custom {@link LayoutEngine} implementations.
 */
public final class PortResolver {
  private PortResolver() {
  }

  /**
   * Projects an explicit selection along its physical side's normal onto the leaf's visible
   * outline. Named selections use declarations on the supplied leaf. Use the leaf data from the
   * layout input so the outline reflects the prepared style.
   *
   * @param bounds
   *          the leaf's final page-coordinate bounds in pixels
   * @param node
   *          the corresponding leaf data
   * @param anchor
   *          a side, point or named selection
   * @return the expected endpoint in absolute page coordinates, in pixels
   * @throws IllegalArgumentException
   *           if an argument is null, the node is a group, or the selection is automatic or names a
   *           port absent from the leaf
   */
  public static Point resolve(PositionedNode bounds, DiagramNode node, Anchor anchor) {
    if (bounds == null)
      throw new IllegalArgumentException("bounds must not be null");
    return PortLocation.resolve(node, anchor).project(bounds, node);
  }
}
