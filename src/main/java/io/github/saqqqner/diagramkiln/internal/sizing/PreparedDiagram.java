package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import java.util.Map;
import java.util.Set;

/** Prepared snapshot and the geometry requirements introduced by automatic measurement. */
public record PreparedDiagram(DefaultDiagram data, Set<String> leafIds, Set<Integer> edgeIndices,
    Map<String, Double> headerWidths, Map<String, IconContent> iconContents) {
  public PreparedDiagram(DefaultDiagram data, Set<String> leafIds, Set<Integer> edgeIndices,
      Map<String, Double> headerWidths) {
    this(data, leafIds, edgeIndices, headerWidths, Map.of());
  }

  public PreparedDiagram {
    leafIds = Set.copyOf(leafIds);
    edgeIndices = Set.copyOf(edgeIndices);
    headerWidths = Map.copyOf(headerWidths);
    iconContents = Map.copyOf(iconContents);
  }
}
