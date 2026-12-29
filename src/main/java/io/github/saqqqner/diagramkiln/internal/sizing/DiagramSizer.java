package io.github.saqqqner.diagramkiln.internal.sizing;

import io.github.saqqqner.diagramkiln.DiagramData;
import io.github.saqqqner.diagramkiln.DiagramEdge;
import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.GroupHeaderLayout;
import io.github.saqqqner.diagramkiln.LayoutDiagramNode;
import io.github.saqqqner.diagramkiln.NodeWithPresentation;
import io.github.saqqqner.diagramkiln.SizedDiagramEdge;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.dto.SizedEdge;
import io.github.saqqqner.diagramkiln.dto.SizedLayoutNode;
import io.github.saqqqner.diagramkiln.dto.SizedNode;
import io.github.saqqqner.diagramkiln.internal.style.EdgeFeatures;
import io.github.saqqqner.diagramkiln.internal.style.LeafFeatures;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;

/** Per-export traversal of a validated immutable snapshot. */
public final class DiagramSizer {
  private final AutoSizeOptions sizing;
  private final NodeSize base;
  private final EdgeLabelSize fallback;
  private final GroupFactory groups;
  private final NodeSizer nodes;
  private final EdgeLabelSizer labels;
  private final GroupHeaderSizer headers;
  private final Set<String> leafIds = new HashSet<>();
  private final Set<Integer> edgeIndices = new HashSet<>();
  private final Map<String, Double> headerWidths = new HashMap<>();
  private final Map<String, IconContent> iconContents = new HashMap<>();
  private int nextEdge;

  /** Provides access to the package-private group constructor at the exporter boundary. */
  @FunctionalInterface
  public interface GroupFactory {
    GroupHeaderLayout create(String id, String label, DiagramData children, GroupStyle style,
        double minimumWidth);
  }

  private DiagramSizer(LayoutOptions layout, AutoSizeOptions sizing, EdgeLabelSize fallback,
      GroupFactory groups) {
    this.sizing = sizing;
    base = new NodeSize(layout.nodeWidth(), layout.nodeHeight());
    this.fallback = fallback;
    this.groups = groups;
    var wrapper = new TextWrapper(sizing.measurer());
    nodes = new NodeSizer(wrapper);
    labels = new EdgeLabelSizer(wrapper);
    headers = new GroupHeaderSizer(wrapper);
  }

  /** Prepares an immutable snapshot returned by DiagramValidator.snapshot. */
  public static PreparedDiagram prepare(DefaultDiagram snapshot, LayoutOptions layout,
      AutoSizeOptions sizing, EdgeLabelSize fallback, GroupFactory groups) {
    var sizer = new DiagramSizer(layout, sizing, fallback, groups);
    var data = sizer.visit(snapshot);
    return new PreparedDiagram(data, sizer.leafIds, sizer.edgeIndices, sizer.headerWidths,
        sizer.iconContents);
  }

  private DefaultDiagram visit(DiagramData data) {
    // Match DiagramIndex, counting even empty and explicitly sized edges before descending.
    var edges = new ArrayList<DiagramEdge>();
    for (var edge : data.edges()) {
      edges.add(edge(edge, nextEdge++));
    }
    var children = new ArrayList<DiagramNode>();
    for (var node : data.nodes()) {
      children.add(node instanceof DiagramGroup group ? group(group) : leaf(node));
    }
    return new DefaultDiagram(data.sectionName(), children, edges);
  }

  private DiagramEdge edge(DiagramEdge edge, int index) {
    var target = sizing.edgeLabels();
    if (target.isEmpty() || edge instanceof SizedDiagramEdge || edge.label().isEmpty()) {
      return edge;
    }
    var box = measure("edge " + index, () -> labels.size(edge, target.get(), fallback));
    edgeIndices.add(index);
    var replacement = new SizedEdge(edge.sourceId(), edge.targetId(), box.value(), edge.style(),
        new EdgeLabelSize(box.width(), box.height()));
    return EdgeFeatures.copy(edge, replacement);
  }

  private DiagramGroup group(DiagramGroup group) {
    var children = visit(group.diagram());
    var style = group.groupStyle();
    var target = sizing.groupHeaders();
    if (target.isEmpty() || group.label().isEmpty()) {
      return new DefaultGroup(group.id(), group.label(), children, style);
    }
    var box = measure("group " + group.id(), () -> headers.size(group, target.get()));
    var effective = new GroupStyle(style.fillColor(), style.strokeColor(), style.strokeWidth(),
        style.dashed(), style.fontColor(), style.fontSize(), style.bold(), box.height());
    headerWidths.put(group.id(), box.width());
    return groups.create(group.id(), box.value(), children, effective, box.width());
  }

  private DiagramNode leaf(DiagramNode node) {
    var target = sizing.nodes();
    if (target.isEmpty() || node instanceof SizedDiagramNode) {
      return node;
    }
    String label = node.label();
    boolean hasIcon = node instanceof NodeWithPresentation presented
        && presented.presentation().icon().isPresent();
    if (!hasIcon && label.isEmpty()) {
      return node;
    }
    String id = node.id();
    var style = node.style();
    String context = "node " + id;
    Box box;
    if (hasIcon) {
      var fit = measure(context, () -> nodes.sizeWithIcon(label, style, target.get(), base));
      iconContents.put(id, fit.content());
      box = fit.box();
    }
    else {
      box = measure(context, () -> nodes.size(label, style, target.get(), base));
    }
    leafIds.add(id);
    var size = new NodeSize(box.width(), box.height());
    DiagramNode replacement = node instanceof LayoutDiagramNode constrained
        ? new SizedLayoutNode(id, box.value(), style, size, constrained.layout())
        : new SizedNode(id, box.value(), style, size);
    return LeafFeatures.copy(node, replacement);
  }

  private <T> T measure(String context, Supplier<T> measurement) {
    try {
      return measurement.get();
    }
    catch (IllegalArgumentException ex) {
      throw new IllegalArgumentException("Cannot size " + context + ": " + ex.getMessage(), ex);
    }
  }
}
