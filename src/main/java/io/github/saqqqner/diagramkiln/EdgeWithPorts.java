package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.Anchor;

/**
 * Optional capability for a connection that selects attachment points independently at each end.
 * Leaf endpoints support all selection modes. Group endpoints require {@link Anchor#auto()}.
 */
public interface EdgeWithPorts extends DiagramEdge {
  /**
   * {@return the non-null selection for the source endpoint}
   */
  Anchor sourceAnchor();

  /**
   * {@return the non-null selection for the target endpoint}
   */
  Anchor targetAnchor();
}
