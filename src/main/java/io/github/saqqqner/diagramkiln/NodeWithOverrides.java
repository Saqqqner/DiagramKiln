package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;

/**
 * A leaf node that selects individual style properties. Unselected properties inherit from the
 * exporter's theme. Capture reads the selection once and uses it as the node's appearance input.
 * Groups cannot implement this capability.
 */
public interface NodeWithOverrides extends DiagramNode {
  /** {@return the immutable selection of node style properties, never null} */
  NodeStyleOverrides nodeOverrides();

  /**
   * Returns this node's selected properties applied to the library defaults.
   *
   * @return the complete node appearance for standalone use
   * @throws IllegalArgumentException
   *           if the selection is null
   */
  @Override
  default NodeStyle style() {
    var overrides = nodeOverrides();
    if (overrides == null)
      throw new IllegalArgumentException("node overrides must not be null");
    return overrides.applyTo(NodeStyle.defaults());
  }
}
