package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.Port;

import java.util.List;

/**
 * Optional capability for a leaf that declares named attachment points. Names are unique within
 * this leaf, with exact, case-sensitive matching.
 */
public interface NodeWithPorts extends DiagramNode {
  /**
   * Supplies port declarations in declaration order. The library snapshots the supplied list when
   * capturing the diagram.
   *
   * @return the non-null list of non-null declarations, which can be empty
   */
  List<Port> ports();
}
