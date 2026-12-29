package io.github.saqqqner.diagramkiln.layout;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.Direction;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import io.github.saqqqner.diagramkiln.internal.geometry.NodeGeometry;
import io.github.saqqqner.diagramkiln.internal.geometry.PortLocation;
import io.github.saqqqner.diagramkiln.internal.validation.EdgeLabelGeometryValidator;
import io.github.saqqqner.diagramkiln.internal.validation.GeometryValidator;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class PortLayoutTest {
  private static final double EPSILON = 0.00001;
  private static final EdgeLabelSize LABEL = new EdgeLabelSize(40.5, 12.25);

  @ParameterizedTest
  @EnumSource(Direction.class)
  void checksBothEndsOfSamePortLoopsAndKeepsParallelAndReverseEdges(Direction direction) {
    var data = Diagrams.fluent("Repeated").group("g", "Group",
        g -> g.node("a", "A", n -> n.size(100.2, 60.5).port("inline:0:source", Side.RIGHT))
            .node("b", "B", n -> n.size(85.3, 43.2).port("shared", Side.LEFT))
            .edge("a", "b", e -> e.label("Inline").from(0, 0.25).toPort("shared"))
            .edge("a", "b", e -> e.label("Parallel").fromPort("inline:0:source").toPort("shared"))
            .edge("b", "a", e -> e.label("Reverse").fromPort("shared").toPort("inline:0:source"))
            .edge("a", "a",
                e -> e.label("Loop").fromPort("inline:0:source").toPort("inline:0:source")))
        .build();
    var options = LayoutOptions.builder().direction(direction).groupPadding(18.25).build();
    var result = new ElkLayout().layoutWithEdgeLabels(data, options, LABEL);
    EdgeLabelGeometryValidator.validate(data, result);
    var a = node(result.geometry(), "a");
    var b = node(result.geometry(), "b");
    var left = new Point(a.x(), a.y() + a.height() * 0.25);
    var right = new Point(a.x() + a.width(), a.y() + a.height() * 0.5);
    var shared = new Point(b.x(), b.y() + b.height() * 0.5);
    var edges = result.geometry().edges();
    assertEquals(List.of(0, 1, 2, 3), edges.stream().map(RoutedEdge::edgeIndex).toList());
    assertRoute(edges.get(0), left, shared);
    assertRoute(edges.get(1), right, shared);
    assertRoute(edges.get(2), shared, right);
    assertRoute(edges.get(3), right, right);
    var loop = edges.get(3).points();
    var location = new PortLocation(Side.RIGHT, 0.5);
    PortRouteCheck.raw(3, true, loop, a, location);
    PortRouteCheck.raw(3, false, loop, a, location);
  }

  @ParameterizedTest
  @EnumSource(Direction.class)
  void allowsPinnedLeafToConnectToAutomaticGroup(Direction direction) {
    var data = Diagrams.fluent("Group connection").node("leaf", "Leaf")
        .group("g", "Group", g -> g.node("child", "Child"))
        .edge("leaf", "g", e -> e.label("Group").from(Side.TOP)).build();
    var result = new ElkLayout().layoutWithEdgeLabels(data,
        LayoutOptions.builder().direction(direction).build(), LABEL);
    EdgeLabelGeometryValidator.validate(data, result);
    var route = result.geometry().edges().get(0);
    PortRouteCheck.raw(0, true, route.points(), node(result.geometry(), "leaf"),
        new PortLocation(Side.TOP, 0.5));
  }

  @ParameterizedTest
  @CsvSource(
  {"true, 0.000009, true", "true, 0.00001, true", "true, 0.000011, false", "false, 0.000009, true",
      "false, 0.00001, true", "false, 0.000011, false"
  })
  void comparesFinalPinnedPointWithInclusivePixelTolerance(boolean source, double error,
      boolean accepted) {
    var data = Diagrams.fluent("Final geometry").node("a", "A").node("b", "B")
        .edge(source ? "a" : "b", source ? "b" : "a", e -> {
          if (source)
            e.from(0, 0);
          else
            e.to(0, 0);
        }).build();
    var pinned = new Point(0, error);
    var automatic = new Point(130, 20);
    var layout = new LayoutResult(
        List.of(new PositionedNode("a", 0, 0, 100, 40), new PositionedNode("b", 130, 0, 90, 40)),
        List.of(
            new RoutedEdge(0, source ? List.of(pinned, automatic) : List.of(automatic, pinned))));
    if (accepted)
      assertDoesNotThrow(() -> GeometryValidator.validate(data, layout));
    else {
      var errorResult = assertThrows(IllegalArgumentException.class,
          () -> GeometryValidator.validate(data, layout));
      assertTrue(errorResult.getMessage().contains(source ? "source" : "target"));
    }
  }

  @Test
  void rejectsTinyShapePointWithinPixelToleranceButOffBoundary() {
    var data = Diagrams.fluent("Tiny").node("a", "A").node("b", "B")
        .edge("a", "b", e -> e.from(0, 0.5)).build();
    var a = new PositionedNode("a", 0, 0, 0.000004, 0.000004);
    var interior = new Point(0.000002, 0.000002);
    var expected = PortResolver.resolve(a, data.nodes().get(0), Anchor.at(0, 0.5));
    assertPoint(expected, interior);
    var layout = new LayoutResult(List.of(a, new PositionedNode("b", 130, 0, 90, 40)),
        List.of(new RoutedEdge(0, List.of(interior, new Point(130, 20)))));
    assertFalse(NodeGeometry.onBoundary(interior, a, data.nodes().get(0)));
    var failure = assertThrows(IllegalArgumentException.class,
        () -> GeometryValidator.validate(data, layout));
    assertTrue(failure.getMessage().contains("source boundary"));
  }

  private static PositionedNode node(LayoutResult result, String id) {
    return result.nodes().stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow();
  }

  private static void assertRoute(RoutedEdge edge, Point source, Point target) {
    var points = edge.points();
    assertPoint(source, points.get(0));
    assertPoint(target, points.get(points.size() - 1));
  }

  private static void assertPoint(Point expected, Point actual) {
    assertEquals(expected.x(), actual.x(), EPSILON);
    assertEquals(expected.y(), actual.y(), EPSILON);
  }
}
