package io.github.saqqqner.diagramkiln.internal.validation;

import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.EdgeWithPorts;
import io.github.saqqqner.diagramkiln.NodeWithPorts;
import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.Port;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Captures valid declarations and checks selectors in a complete page. */
final class PortValidator {
  private PortValidator() {
  }

  static List<Port> capturePorts(List<Port> ports, String nodeId) {
    if (ports == null)
      throw new IllegalArgumentException("node " + nodeId + " ports must not be null");

    var captured = new ArrayList<Port>(ports.size());
    var names = new HashSet<String>();
    for (var port : ports) {
      if (port == null)
        throw new IllegalArgumentException("node " + nodeId + " ports must not contain null");
      if (!names.add(port.name()))
        throw new IllegalArgumentException(
            "node " + nodeId + " declares duplicate port '" + port.name() + "'");
      captured.add(port);
    }
    return List.copyOf(captured);
  }

  static Anchor requireAnchor(Anchor anchor, int index, String end, String nodeId) {
    if (anchor == null)
      throw new IllegalArgumentException(endpoint(index, end, nodeId) + " anchor must not be null");
    return anchor;
  }

  static IllegalArgumentException unknownNode(int index, String end, String nodeId, Anchor anchor) {
    if (anchor.kind() == Anchor.Kind.AUTO)
      return new IllegalArgumentException("Unknown " + end + " node: " + nodeId);
    return new IllegalArgumentException(
        endpoint(index, end, nodeId) + " is unknown and cannot select " + anchor);
  }

  static void validate(DiagramIndex index) {
    var names = new HashMap<String, Set<String>>();
    var edges = index.edges();
    for (int i = 0; i < edges.size(); i++) {
      if (edges.get(i) instanceof EdgeWithPorts edge) {
        validateEnd(index.node(edge.sourceId()), edge.sourceAnchor(), i, "source", names);
        validateEnd(index.node(edge.targetId()), edge.targetAnchor(), i, "target", names);
      }
    }
  }

  private static void validateEnd(DiagramNode node, Anchor anchor, int index, String end,
      Map<String, Set<String>> names) {
    if (anchor.kind() == Anchor.Kind.AUTO)
      return;
    String nodeId = node.id();
    if (node instanceof DiagramGroup)
      throw new IllegalArgumentException(
          endpoint(index, end, nodeId) + " is a group and cannot select " + anchor);
    if (anchor.kind() == Anchor.Kind.NAMED) {
      String name = anchor.name().orElseThrow();
      if (!names.computeIfAbsent(nodeId, unused -> portNames(node)).contains(name))
        throw new IllegalArgumentException(
            endpoint(index, end, nodeId) + " has no port named '" + name + "'");
    }
  }

  private static Set<String> portNames(DiagramNode node) {
    if (!(node instanceof NodeWithPorts ported))
      return Set.of();
    var names = new HashSet<String>();
    for (var port : ported.ports())
      names.add(port.name());
    return names;
  }

  private static String endpoint(int index, String end, String nodeId) {
    return "edge " + index + " " + end + " node " + nodeId;
  }
}
