package io.github.saqqqner.diagramkiln.internal.validation;

import io.github.saqqqner.diagramkiln.DiagramData;
import io.github.saqqqner.diagramkiln.DiagramEdge;
import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.EdgeWithOverrides;
import io.github.saqqqner.diagramkiln.EdgeWithPorts;
import io.github.saqqqner.diagramkiln.GroupHeaderLayout;
import io.github.saqqqner.diagramkiln.GroupWithOverrides;
import io.github.saqqqner.diagramkiln.LayoutDiagramNode;
import io.github.saqqqner.diagramkiln.NodeWithOverrides;
import io.github.saqqqner.diagramkiln.NodeWithPorts;
import io.github.saqqqner.diagramkiln.NodeWithPresentation;
import io.github.saqqqner.diagramkiln.SizedDiagramEdge;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultEdge;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.LayoutNode;
import io.github.saqqqner.diagramkiln.dto.SizedEdge;
import io.github.saqqqner.diagramkiln.dto.SizedLayoutNode;
import io.github.saqqqner.diagramkiln.dto.SizedNode;
import io.github.saqqqner.diagramkiln.internal.style.EdgeFeatures;
import io.github.saqqqner.diagramkiln.internal.style.LeafFeatures;
import io.github.saqqqner.diagramkiln.internal.style.OverrideSnapshots;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

/**
 * Validates arbitrary DTO implementations and reads each property into a stable snapshot.
 */
public final class DiagramValidator {
  private DiagramValidator() {
  }

  public static DefaultDiagram snapshot(DiagramData data) {
    var result = capture(data);
    var index = new DiagramIndex(result);
    var edges = index.edges();
    for (int i = 0; i < edges.size(); i++) {
      var edge = edges.get(i);
      if (index.node(edge.sourceId()) == null)
        throw PortValidator.unknownNode(i, "source", edge.sourceId(),
            edge instanceof EdgeWithPorts anchored ? anchored.sourceAnchor() : Anchor.auto());
      if (index.node(edge.targetId()) == null)
        throw PortValidator.unknownNode(i, "target", edge.targetId(),
            edge instanceof EdgeWithPorts anchored ? anchored.targetAnchor() : Anchor.auto());
    }
    PortValidator.validate(index);
    return result;
  }

  public static DefaultDiagram capture(DiagramData data) {
    return capture(data, new Capture());
  }

  private static DefaultDiagram capture(DiagramData data, Capture capture) {
    if (data == null)
      throw new IllegalArgumentException("diagram must not be null");
    if (!capture.active.add(data))
      throw new IllegalArgumentException("Cyclic diagram ownership");
    String name = text(data.sectionName(), "sectionName");
    var inputNodes = data.nodes();
    var inputEdges = data.edges();
    if (inputNodes == null || inputEdges == null) {
      throw new IllegalArgumentException("nodes and edges must not be null");
    }
    // Index this container's edges before the children, as DiagramIndex does.
    int edgeIndex = capture.nextEdge;
    capture.nextEdge += inputEdges.size();
    var nodes = new ArrayList<DiagramNode>();
    var edges = new ArrayList<DiagramEdge>();
    for (var node : inputNodes) {
      if (node == null)
        throw new IllegalArgumentException("nodes must not contain null");
      String id = id(node.id(), "node.id");
      nodes.add(node instanceof DiagramGroup group
          ? captureGroup(id, group, capture)
          : captureLeaf(id, node));
    }
    for (var edge : inputEdges) {
      if (edge == null)
        throw new IllegalArgumentException("edges must not contain null");
      edges.add(captureEdge(edge, edgeIndex++));
    }
    capture.active.remove(data);
    return new DefaultDiagram(name, nodes, edges);
  }

  private static DiagramGroup captureGroup(String id, DiagramGroup group, Capture capture) {
    String context = "group " + id;
    if (group instanceof SizedDiagramNode)
      throw new IllegalArgumentException(context + " must not declare a leaf size");
    if (group instanceof LayoutDiagramNode)
      throw new IllegalArgumentException(context + " must not declare a leaf layout");
    if (group instanceof NodeWithOverrides)
      throw new IllegalArgumentException(context + " must not declare leaf overrides");
    if (group instanceof NodeWithPresentation)
      throw new IllegalArgumentException(context + " must not declare leaf presentation");
    if (group instanceof NodeWithPorts)
      throw new IllegalArgumentException(context + " must not declare ports");
    var nested = capture(group.diagram(), capture);
    if (group instanceof GroupWithOverrides selected) {
      var overrides = require(selected.groupOverrides(), context + " overrides");
      String label = text(group.label(), "group.label");
      return OverrideSnapshots.group(id, label, nested, overrides);
    }
    var style = require(group.groupStyle(), context + " style");
    String label = text(group.label(), "group.label");
    // Only the sealed library implementation already owns immutable prepared children.
    return group instanceof GroupHeaderLayout ? group : new DefaultGroup(id, label, nested, style);
  }

  private static DiagramNode captureLeaf(String id, DiagramNode node) {
    String context = "node " + id;
    var overrides = node instanceof NodeWithOverrides selected
        ? require(selected.nodeOverrides(), context + " overrides")
        : null;
    var style = overrides == null ? require(node.style(), context + " style") : null;
    String label = text(node.label(), "node.label");
    var layout = node instanceof LayoutDiagramNode configured
        ? require(configured.layout(), context + " layout")
        : null;
    var size = node instanceof SizedDiagramNode sized
        ? require(sized.size(), context + " size")
        : null;
    var presentation = node instanceof NodeWithPresentation presented
        ? require(presented.presentation(), context + " presentation")
        : null;
    var ports = node instanceof NodeWithPorts ported
        ? PortValidator.capturePorts(ported.ports(), id)
        : null;
    DiagramNode snapshot;
    if (overrides != null) {
      snapshot = OverrideSnapshots.node(id, label, overrides, size, layout);
    }
    else if (size == null) {
      snapshot = layout == null
          ? new DefaultNode(id, label, style)
          : new LayoutNode(id, label, style, layout);
    }
    else {
      snapshot = layout == null
          ? new SizedNode(id, label, style, size)
          : new SizedLayoutNode(id, label, style, size, layout);
    }
    if (presentation != null)
      snapshot = LeafFeatures.attach(snapshot, presentation);
    return ports == null ? snapshot : LeafFeatures.withPorts(snapshot, ports);
  }

  private static DiagramEdge captureEdge(DiagramEdge edge, int index) {
    String source = id(edge.sourceId(), "edge.sourceId");
    String target = id(edge.targetId(), "edge.targetId");
    String context = "edge " + source + " -> " + target;
    var overrides = edge instanceof EdgeWithOverrides selected
        ? require(selected.edgeOverrides(), context + " overrides")
        : null;
    var style = overrides == null ? require(edge.style(), "edge style") : null;
    String label = text(edge.label(), "edge.label");
    var size = edge instanceof SizedDiagramEdge sized
        ? require(sized.labelSize(), context + " label size")
        : null;
    DiagramEdge snapshot;
    if (overrides != null) {
      snapshot = OverrideSnapshots.edge(source, target, label, overrides, size);
    }
    else {
      snapshot = size == null
          ? new DefaultEdge(source, target, label, style)
          : new SizedEdge(source, target, label, style, size);
    }
    if (edge instanceof EdgeWithPorts anchored) {
      return EdgeFeatures.attach(snapshot,
          PortValidator.requireAnchor(anchored.sourceAnchor(), index, "source", source),
          PortValidator.requireAnchor(anchored.targetAnchor(), index, "target", target));
    }
    return snapshot;
  }

  private static <T> T require(T value, String field) {
    if (value == null)
      throw new IllegalArgumentException(field + " must not be null");
    return value;
  }

  /**
   * Validates nonblank XML 1.0 text without changing its spelling or whitespace.
   *
   * @param value
   *          text to validate
   * @param field
   *          field description for validation errors
   * @return the supplied text
   * @throws IllegalArgumentException
   *           if the text is null, blank or contains a character forbidden in XML 1.0
   */
  public static String id(String value, String field) {
    text(value, field);
    if (value.isBlank())
      throw new IllegalArgumentException(field + " must not be blank");
    return value;
  }

  private static String text(String value, String field) {
    if (value == null)
      throw new IllegalArgumentException(field + " must not be null");
    boolean valid = value.codePoints()
        .allMatch(c -> c == 9 || c == 10 || c == 13 || (c >= 0x20 && c <= 0xD7FF)
            || (c >= 0xE000 && c <= 0xFFFD) || (c >= 0x10000 && c <= 0x10FFFF));
    if (!valid)
      throw new IllegalArgumentException(field + " contains a character forbidden in XML 1.0");
    return value;
  }

  private static final class Capture {
    private final Set<DiagramData> active = Collections.newSetFromMap(new IdentityHashMap<>());
    private int nextEdge;
  }
}
