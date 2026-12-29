package io.github.saqqqner.diagramkiln.layout;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.geometry.NodeGeometry;
import io.github.saqqqner.diagramkiln.internal.geometry.PortLocation;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;

import org.eclipse.elk.alg.layered.options.LayeredMetaDataProvider;
import org.eclipse.elk.core.RecursiveGraphLayoutEngine;
import org.eclipse.elk.core.data.LayoutMetaDataService;
import org.eclipse.elk.core.math.ElkPadding;
import org.eclipse.elk.core.options.CoreOptions;
import org.eclipse.elk.core.options.Direction;
import org.eclipse.elk.core.options.EdgeLabelPlacement;
import org.eclipse.elk.core.options.EdgeRouting;
import org.eclipse.elk.core.options.HierarchyHandling;
import org.eclipse.elk.core.options.PortConstraints;
import org.eclipse.elk.core.options.PortSide;
import org.eclipse.elk.core.options.SizeConstraint;
import org.eclipse.elk.core.util.BasicProgressMonitor;
import org.eclipse.elk.graph.ElkConnectableShape;
import org.eclipse.elk.graph.ElkEdge;
import org.eclipse.elk.graph.ElkNode;
import org.eclipse.elk.graph.util.ElkGraphUtil;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.List;

class ElkMixedPortTest {
  private static final String ALGORITHM = "org.eclipse.elk.layered";
  private static final double TOLERANCE = 0.00001;
  private static final PortLocation RIGHT = new PortLocation(Side.RIGHT, 0.25);
  private static final PortLocation LEFT = new PortLocation(Side.LEFT, 0.75);

  @BeforeAll
  static void registerLayered() {
    var metadata = LayoutMetaDataService.getInstance();
    synchronized (metadata) {
      if (metadata.getAlgorithmData(ALGORITHM) == null)
        metadata.registerLayoutMetaDataProviders(new LayeredMetaDataProvider());
    }
  }

  @Test
  void fixedPortKeysAreLocalToTheirNodeAndPhysicalSidesMapIndependently() {
    var graph = ElkGraphUtil.createGraph();
    var first = leaf(graph, "first");
    var second = leaf(graph, "second");
    var ports = new ElkPorts();
    var north = ports.pin(first, "service", new PortLocation(Side.TOP, 0.2));
    var south = ports.pin(second, "service", new PortLocation(Side.BOTTOM, 0.6));
    assertNotSame(north, south);
    assertSame(first, north.getParent());
    assertSame(second, south.getParent());
    assertSame(north, ports.pin(first, "service", new PortLocation(Side.TOP, 0.2)));
    assertEquals(PortConstraints.FIXED_POS, first.getProperty(CoreOptions.PORT_CONSTRAINTS));
    assertEquals(PortConstraints.FIXED_POS, second.getProperty(CoreOptions.PORT_CONSTRAINTS));
    assertEquals(PortSide.NORTH, north.getProperty(CoreOptions.PORT_SIDE));
    assertEquals(PortSide.SOUTH, south.getProperty(CoreOptions.PORT_SIDE));
    assertEquals(0, north.getWidth());
    assertEquals(0, north.getHeight());
    assertEquals(22.9, north.getX(), TOLERANCE);
    assertEquals(0, north.getY());
    assertEquals(68.7, south.getX(), TOLERANCE);
    assertEquals(68, south.getY());
  }

  @ParameterizedTest
  @CsvSource(
  {"RIGHT, false, false", "RIGHT, false, true", "RIGHT, true, false", "RIGHT, true, true",
      "DOWN, false, false", "DOWN, false, true", "DOWN, true, false", "DOWN, true, true"
  })
  void routesFixedAndAutomaticEndsOnTheSameNestedLeaf(Direction direction, boolean reverse,
      boolean labeled) {
    var graph = ElkGraphUtil.createGraph();
    configure(graph, direction);
    var group = ElkGraphUtil.createNode(graph);
    group.setIdentifier("group");
    configure(group, direction);
    group.setProperty(CoreOptions.PADDING, new ElkPadding(38, 21, 21, 21));
    var api = leaf(group, "api");
    var internal = leaf(group, "internal");
    var external = leaf(graph, "external");
    var inbound = leaf(graph, "inbound");
    var automatic = leaf(graph, "automatic");

    var ports = new ElkPorts();
    var service = ports.pin(api, "service", RIGHT);
    var inline = ports.pin(api, "2-target", LEFT);
    assertEquals(PortSide.EAST, service.getProperty(CoreOptions.PORT_SIDE));
    assertEquals(PortSide.WEST, inline.getProperty(CoreOptions.PORT_SIDE));
    var edges = List.of(connect(service, internal, reverse, labeled),
        connect(ports.pin(api, "service", RIGHT), external, reverse, labeled),
        connect(inbound, inline, reverse, labeled), connect(api, automatic, reverse, labeled));
    assertSame(service, api.getPorts().get(0));
    assertEquals(2, api.getPorts().size());

    new RecursiveGraphLayoutEngine().layout(graph, new BasicProgressMonitor());

    assertSame(group, edges.get(0).getContainingNode());
    assertSame(graph, edges.get(1).getContainingNode());
    var apiBounds = bounds(api);
    assertEquals(114.5, apiBounds.width(), TOLERANCE);
    assertEquals(68, apiBounds.height(), TOLERANCE);
    var apiNode = new DefaultNode("api", "API",
        NodeStyle.builder().shape(NodeShape.ELLIPSE).build());
    for (int i = 0; i < edges.size(); i++) {
      var edge = edges.get(i);
      var points = rawPoints(edge);
      boolean apiSource = (i != 2) != reverse;
      Point actual = points.get(apiSource ? 0 : points.size() - 1);
      if (i < 3) {
        boolean right = i < 2;
        assertEquals(apiBounds.x() + (right ? 114.5 : 0), actual.x(), TOLERANCE, "edge " + i);
        assertEquals(apiBounds.y() + (right ? 17 : 51), actual.y(), TOLERANCE, "edge " + i);
        var location = right ? RIGHT : LEFT;
        PortRouteCheck.raw(i, apiSource, points, apiBounds, location);
        assertTrue(
            NodeGeometry.onBoundary(location.project(apiBounds, apiNode), apiBounds, apiNode));
      }
      else {
        assertOnBox(actual, apiBounds);
        assertTrue(NodeGeometry.onBoundary(NodeGeometry.attach(actual, apiBounds, apiNode),
            apiBounds, apiNode));
      }
      var otherNode = apiSource
          ? ElkGraphUtil.getTargetNode(edge)
          : ElkGraphUtil.getSourceNode(edge);
      assertOnBox(points.get(apiSource ? points.size() - 1 : 0), bounds(otherNode));
      if (labeled)
        assertLabelBounds(edge, graph);
    }
  }

  private static void configure(ElkNode node, Direction direction) {
    node.setProperty(CoreOptions.ALGORITHM, ALGORITHM);
    node.setProperty(CoreOptions.DIRECTION, direction);
    node.setProperty(CoreOptions.HIERARCHY_HANDLING, HierarchyHandling.INCLUDE_CHILDREN);
    node.setProperty(CoreOptions.EDGE_ROUTING, EdgeRouting.ORTHOGONAL);
  }

  private static ElkNode leaf(ElkNode parent, String id) {
    var node = ElkGraphUtil.createNode(parent);
    node.setIdentifier(id);
    node.setProperty(CoreOptions.NODE_SIZE_CONSTRAINTS, SizeConstraint.fixed());
    node.setDimensions(114.5, 68);
    return node;
  }

  private static ElkEdge connect(ElkConnectableShape source, ElkConnectableShape target,
      boolean reverse, boolean labeled) {
    var edge = reverse
        ? ElkGraphUtil.createSimpleEdge(target, source)
        : ElkGraphUtil.createSimpleEdge(source, target);
    if (labeled) {
      var label = ElkGraphUtil.createLabel("message", edge);
      label.setDimensions(45, 13);
      label.setProperty(CoreOptions.EDGE_LABELS_PLACEMENT, EdgeLabelPlacement.CENTER);
      label.setProperty(CoreOptions.EDGE_LABELS_INLINE, false);
    }
    return edge;
  }

  private static Point origin(ElkNode node) {
    double x = 0;
    double y = 0;
    for (var current = node; current.getParent() != null; current = current.getParent()) {
      x += current.getX();
      y += current.getY();
    }
    return new Point(x, y);
  }

  private static PositionedNode bounds(ElkNode node) {
    var offset = origin(node);
    return new PositionedNode(node.getIdentifier(), offset.x(), offset.y(), node.getWidth(),
        node.getHeight());
  }

  private static List<Point> rawPoints(ElkEdge edge) {
    assertEquals(1, edge.getSections().size());
    var section = edge.getSections().get(0);
    var offset = origin(edge.getContainingNode());
    var points = new ArrayList<Point>();
    points.add(new Point(section.getStartX() + offset.x(), section.getStartY() + offset.y()));
    for (var bend : section.getBendPoints())
      points.add(new Point(bend.getX() + offset.x(), bend.getY() + offset.y()));
    points.add(new Point(section.getEndX() + offset.x(), section.getEndY() + offset.y()));
    return points;
  }

  private static void assertOnBox(Point point, PositionedNode bounds) {
    var rectangle = new DefaultNode(bounds.id(), bounds.id());
    assertTrue(NodeGeometry.onBoundary(point, bounds, rectangle), () -> point + " vs " + bounds);
  }

  private static void assertLabelBounds(ElkEdge edge, ElkNode graph) {
    assertEquals(1, edge.getLabels().size());
    var label = edge.getLabels().get(0);
    assertEquals(45, label.getWidth());
    assertEquals(13, label.getHeight());
    var offset = origin(edge.getContainingNode());
    double x = label.getX() + offset.x();
    double y = label.getY() + offset.y();
    assertTrue(x >= 0 && x + label.getWidth() <= graph.getWidth() + TOLERANCE);
    assertTrue(y >= 0 && y + label.getHeight() <= graph.getHeight() + TOLERANCE);
  }
}
