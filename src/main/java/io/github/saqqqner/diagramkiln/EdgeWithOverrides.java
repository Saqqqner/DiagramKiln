package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.EdgeStyleOverrides;

/**
 * An edge that selects individual style properties. Unselected properties inherit from the
 * exporter's theme. Capture reads the selection once and uses it as the edge's appearance input.
 */
public interface EdgeWithOverrides extends DiagramEdge {
  /** {@return the immutable selection of edge style properties, never null} */
  EdgeStyleOverrides edgeOverrides();

  /**
   * Returns this edge's selected properties applied to the library defaults.
   *
   * @return the complete edge appearance for standalone use
   * @throws IllegalArgumentException
   *           if the selection is null
   */
  @Override
  default EdgeStyle style() {
    var overrides = edgeOverrides();
    if (overrides == null)
      throw new IllegalArgumentException("edge overrides must not be null");
    return overrides.applyTo(EdgeStyle.defaults());
  }
}
