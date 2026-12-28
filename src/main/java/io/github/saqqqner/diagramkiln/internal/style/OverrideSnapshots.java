package io.github.saqqqner.diagramkiln.internal.style;

import io.github.saqqqner.diagramkiln.DiagramData;
import io.github.saqqqner.diagramkiln.DiagramEdge;
import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.EdgeWithOverrides;
import io.github.saqqqner.diagramkiln.GroupWithOverrides;
import io.github.saqqqner.diagramkiln.LayoutDiagramNode;
import io.github.saqqqner.diagramkiln.NodeWithOverrides;
import io.github.saqqqner.diagramkiln.SizedDiagramEdge;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.EdgeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.GroupStyleOverrides;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;

/** Immutable snapshots carrying selected styles and the original element capabilities. */
public final class OverrideSnapshots {
  private OverrideSnapshots() {
  }

  /** Creates a leaf with the supplied selection and optional size and layout metadata. */
  public static DiagramNode node(String id, String label, NodeStyleOverrides overrides,
      NodeSize size, NodeLayout layout) {
    if (id == null || label == null || overrides == null)
      throw new IllegalArgumentException("node id, label and overrides must not be null");
    if (size == null)
      return layout == null
          ? new Leaf(id, label, overrides)
          : new LayoutLeaf(id, label, overrides, layout);
    return layout == null
        ? new SizedLeaf(id, label, overrides, size)
        : new SizedLayoutLeaf(id, label, overrides, size, layout);
  }

  /** Creates a group with the supplied selection and already captured immutable children. */
  public static DiagramGroup group(String id, String label, DiagramData children,
      GroupStyleOverrides overrides) {
    if (id == null || label == null || children == null || overrides == null)
      throw new IllegalArgumentException(
          "group id, label, children and overrides must not be null");
    return new Group(id, label, children, overrides);
  }

  /** Creates an edge with the supplied selection and optional label size. */
  public static DiagramEdge edge(String source, String target, String label,
      EdgeStyleOverrides overrides, EdgeLabelSize size) {
    if (source == null || target == null || label == null || overrides == null)
      throw new IllegalArgumentException("edge endpoints, label and overrides must not be null");
    return size == null
        ? new Edge(source, target, label, overrides)
        : new SizedEdge(source, target, label, overrides, size);
  }

  private record Leaf(String id, String label,
      NodeStyleOverrides nodeOverrides) implements NodeWithOverrides {
  }

  private record SizedLeaf(String id, String label, NodeStyleOverrides nodeOverrides,
      NodeSize size) implements NodeWithOverrides, SizedDiagramNode {
  }

  private record LayoutLeaf(String id, String label, NodeStyleOverrides nodeOverrides,
      NodeLayout layout) implements NodeWithOverrides, LayoutDiagramNode {
  }

  private record SizedLayoutLeaf(String id, String label, NodeStyleOverrides nodeOverrides,
      NodeSize size,
      NodeLayout layout) implements NodeWithOverrides, SizedDiagramNode, LayoutDiagramNode {
  }

  private record Group(String id, String label, DiagramData diagram,
      GroupStyleOverrides groupOverrides) implements GroupWithOverrides {
  }

  private record Edge(String sourceId, String targetId, String label,
      EdgeStyleOverrides edgeOverrides) implements EdgeWithOverrides {
  }

  private record SizedEdge(String sourceId, String targetId, String label,
      EdgeStyleOverrides edgeOverrides,
      EdgeLabelSize labelSize) implements EdgeWithOverrides, SizedDiagramEdge {
  }
}
