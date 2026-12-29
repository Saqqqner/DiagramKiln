package io.github.saqqqner.diagramkiln.layout;

import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.geometry.PortLocation;

import org.eclipse.elk.core.options.CoreOptions;
import org.eclipse.elk.core.options.PortConstraints;
import org.eclipse.elk.core.options.PortSide;
import org.eclipse.elk.graph.ElkConnectableShape;
import org.eclipse.elk.graph.ElkNode;
import org.eclipse.elk.graph.ElkPort;
import org.eclipse.elk.graph.util.ElkGraphUtil;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

final class ElkPorts {
  private final Map<ElkNode, Map<String, ElkPort>> byNode = new IdentityHashMap<>();
  private final Map<ElkPort, PortLocation> locations = new IdentityHashMap<>();

  ElkConnectableShape endpoint(ElkNode elk, DiagramNode node, Anchor anchor, int edgeIndex,
      boolean source) {
    if (anchor.kind() == Anchor.Kind.AUTO)
      return elk;
    String key = anchor.kind() == Anchor.Kind.NAMED
        ? "named:" + anchor.name().orElseThrow()
        : "inline:" + edgeIndex + (source ? ":source" : ":target");
    return pin(elk, key, PortLocation.resolve(node, anchor));
  }

  PortLocation location(ElkConnectableShape endpoint) {
    return locations.get(endpoint);
  }

  ElkPort pin(ElkNode node, String key, PortLocation location) {
    return byNode.computeIfAbsent(node, ignored -> new HashMap<>()).computeIfAbsent(key,
        ignored -> create(node, location));
  }

  private ElkPort create(ElkNode node, PortLocation location) {
    node.setProperty(CoreOptions.PORT_CONSTRAINTS, PortConstraints.FIXED_POS);
    var port = ElkGraphUtil.createPort(node);
    port.setDimensions(0, 0);
    var position = location.boxPoint(
        new PositionedNode(node.getIdentifier(), 0, 0, node.getWidth(), node.getHeight()));
    port.setLocation(position.x(), position.y());
    port.setProperty(CoreOptions.PORT_SIDE, switch (location.side()) {
      case LEFT -> PortSide.WEST;
      case RIGHT -> PortSide.EAST;
      case TOP -> PortSide.NORTH;
      case BOTTOM -> PortSide.SOUTH;
    });
    locations.put(port, location);
    return port;
  }
}
