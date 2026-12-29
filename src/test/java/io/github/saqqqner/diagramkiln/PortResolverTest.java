package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.Port;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.geometry.NodeGeometry;
import io.github.saqqqner.diagramkiln.internal.geometry.PortLocation;
import io.github.saqqqner.diagramkiln.layout.PortResolver;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;

import org.junit.jupiter.api.Test;

import java.util.List;

class PortResolverTest {
  @Test
  void translatedTopRightProjectsToTheTopTipOnEitherShape() {
    var bounds = new PositionedNode("n", 100, 0, 100.2, 60);
    var anchor = Anchor.at(1, 0);
    for (var shape : List.of(NodeShape.ELLIPSE, NodeShape.DIAMOND)) {
      var node = node(shape);
      var location = PortLocation.resolve(node, anchor);
      assertEquals(Side.RIGHT, location.side());
      assertEquals(0, location.fraction());
      assertPoint(200.2, 0, location.boxPoint(bounds));
      assertPoint(150.1, 0, location.project(bounds, node));
      assertPoint(150.1, 0, PortResolver.resolve(bounds, node, anchor));
    }
  }

  @Test
  void allBoxCornersUseTheLateralSideAfterFractionalTranslation() {
    var bounds = new PositionedNode("n", 100.125, -2.75, 100.2, 60.5);
    for (var shape : List.of(NodeShape.ELLIPSE, NodeShape.DIAMOND)) {
      var node = node(shape);
      assertCorner(bounds, node, Anchor.at(0, 0), Side.LEFT, 100.125, -2.75);
      assertCorner(bounds, node, Anchor.at(1, 0), Side.RIGHT, 200.325, -2.75);
      assertCorner(bounds, node, Anchor.at(0, 1), Side.LEFT, 100.125, 57.75);
      assertCorner(bounds, node, Anchor.at(1, 1), Side.RIGHT, 200.325, 57.75);
    }
  }

  @Test
  void bothLateralCornersReachTheSameTipWhenTheHalfWidthNeedsRounding() {
    var bounds = new PositionedNode("n", 0, 0, 3 * Double.MIN_VALUE, 60);
    for (var shape : List.of(NodeShape.ELLIPSE, NodeShape.DIAMOND)) {
      var node = node(shape);
      var left = PortResolver.resolve(bounds, node, Anchor.at(0, 0));
      var right = PortResolver.resolve(bounds, node, Anchor.at(1, 0));
      assertEquals(new Point(2 * Double.MIN_VALUE, 0), left);
      assertEquals(left, right);
      assertTrue(NodeGeometry.onBoundary(right, bounds, node));
    }
  }

  @Test
  void midpointSelectionsUseThePhysicalSidesOfARectangle() {
    var bounds = new PositionedNode("n", 10.25, -2.5, 120, 60);
    var node = node(NodeShape.RECTANGLE);
    assertPoint(10.25, 27.5, PortResolver.resolve(bounds, node, Anchor.on(Side.LEFT)));
    assertPoint(130.25, 27.5, PortResolver.resolve(bounds, node, Anchor.on(Side.RIGHT)));
    assertPoint(70.25, -2.5, PortResolver.resolve(bounds, node, Anchor.on(Side.TOP)));
    assertPoint(70.25, 57.5, PortResolver.resolve(bounds, node, Anchor.on(Side.BOTTOM)));
  }

  @Test
  void noncentralSelectionsPreserveTangentAcrossAllFourNormals() {
    var bounds = new PositionedNode("n", 10.25, -2.5, 120, 60);
    var ellipse = node(NodeShape.ELLIPSE);
    assertProjection(bounds, ellipse, Anchor.at(0, 0.2), 22.25, 9.5);
    assertProjection(bounds, ellipse, Anchor.at(1, 0.2), 118.25, 9.5);
    assertProjection(bounds, ellipse, Anchor.at(0.2, 0), 34.25, 3.5);
    assertProjection(bounds, ellipse, Anchor.at(0.2, 1), 34.25, 51.5);
    var diamond = node(NodeShape.DIAMOND);
    assertProjection(bounds, diamond, Anchor.at(0, 0.2), 46.25, 9.5);
    assertProjection(bounds, diamond, Anchor.at(1, 0.2), 94.25, 9.5);
    assertProjection(bounds, diamond, Anchor.at(0.2, 0), 34.25, 15.5);
    assertProjection(bounds, diamond, Anchor.at(0.2, 1), 34.25, 39.5);
  }

  @Test
  void topPointWithinPixelToleranceOfARoundedCornerProjectsVertically() {
    var bounds = new PositionedNode("n", 100.25, 12.5, 100, 60);
    var node = new DefaultNode("n", "N", NodeStyle.builder().rounded(true).build());
    var anchor = Anchor.at(0.00000005, 0);
    var location = PortLocation.resolve(node, anchor);
    assertEquals(Side.TOP, location.side());
    assertPoint(100.250005, 12.5, location.boxPoint(bounds));
    var projected = PortResolver.resolve(bounds, node, anchor);
    assertEquals(100.250005, projected.x());
    assertEquals(21.4905131683, projected.y(), 1e-9);
    assertTrue(NodeGeometry.onBoundary(projected, bounds, node));
  }

  @Test
  void topSelectionCanRoundToTheCornerInPageCoordinatesAndKeepItsSide() {
    var bounds = new PositionedNode("n", 100.25, 12.5, 100, 60);
    var node = new DefaultNode("n", "N", NodeStyle.builder().rounded(true).build());
    assertProjection(bounds, node, Anchor.at(Double.MIN_VALUE, 0), 100.25, 21.5);
    assertProjection(bounds, node, Anchor.at(0, 0), 109.25, 12.5);
  }

  @Test
  void roundedProjectionUsesTheEffectiveRadiusOnTheSelectedSide() {
    var bounds = new PositionedNode("n", 20.125, -10.25, 100, 60);
    var node = new DefaultNode("n", "N", NodeStyle.builder().rounded(true).arcSize(75).build());
    assertProjection(bounds, node, Anchor.at(0, 0.2), 26.125, 1.75);
    assertProjection(bounds, node, Anchor.at(1, 0.8), 114.125, 37.75);
    assertProjection(bounds, node, Anchor.at(0.12, 0), 32.125, -4.25);
    assertProjection(bounds, node, Anchor.at(0.88, 1), 108.125, 43.75);
    assertProjection(bounds, node, Anchor.on(Side.TOP), 70.125, -10.25);
  }

  @Test
  void sideSlotsCountUnusedDeclarationsAndIgnoreOtherSidesAndExactPoints() {
    var bounds = new PositionedNode("n", 10, 10, 120, 60);
    var node = new DeclaredNode("n",
        List.of(Port.on(" Right ", Side.RIGHT), Port.on("top-1", Side.TOP),
            Port.at("precise", 1, 0.1), Port.on("right-2", Side.RIGHT),
            Port.on("top-2", Side.TOP)));
    var first = PortLocation.resolve(node, Anchor.named(" Right "));
    var second = PortLocation.resolve(node, Anchor.named("right-2"));
    assertEquals(Side.RIGHT, first.side());
    assertEquals(1.0 / 3, first.fraction());
    assertEquals(Side.RIGHT, second.side());
    assertEquals(2.0 / 3, second.fraction());
    assertPoint(130, 30, PortResolver.resolve(bounds, node, Anchor.named(" Right ")));
    assertPoint(130, 50, PortResolver.resolve(bounds, node, Anchor.named("right-2")));
    assertPoint(130, 16, PortResolver.resolve(bounds, node, Anchor.named("precise")));
    assertPoint(130, 40, PortResolver.resolve(bounds, node, Anchor.on(Side.RIGHT)));
    assertPoint(50, 10, PortResolver.resolve(bounds, node, Anchor.named("top-1")));
    assertPoint(90, 10, PortResolver.resolve(bounds, node, Anchor.named("top-2")));
  }

  @Test
  void namedSelectionIsExactAndLocalToTheIncidentLeaf() {
    var bounds = new PositionedNode("n", 0, 0, 100, 60);
    var node = new DeclaredNode("n", List.of(Port.on(" HTTP ", Side.RIGHT)));
    var otherNode = new DeclaredNode("other", List.of(Port.on(" HTTP ", Side.LEFT)));
    var otherBounds = new PositionedNode("other", 200, 0, 100, 60);
    assertPoint(100, 30, PortResolver.resolve(bounds, node, Anchor.named(" HTTP ")));
    assertPoint(200, 30, PortResolver.resolve(otherBounds, otherNode, Anchor.named(" HTTP ")));
    assertThrows(IllegalArgumentException.class,
        () -> PortResolver.resolve(bounds, node, Anchor.named("HTTP")));
    assertThrows(IllegalArgumentException.class,
        () -> PortResolver.resolve(bounds, node, Anchor.named(" http ")));
    assertThrows(IllegalArgumentException.class,
        () -> PortResolver.resolve(bounds, new DefaultNode("n", "N"), Anchor.named(" HTTP ")));
  }

  @Test
  void publicResolverRequiresAPositionedLeafAndAnExplicitSelection() {
    var bounds = new PositionedNode("n", 0, 0, 100, 60);
    var node = node(NodeShape.RECTANGLE);
    var group = new DefaultGroup("n", Diagrams.diagram("Group").build());
    var anchor = Anchor.on(Side.RIGHT);
    assertThrows(IllegalArgumentException.class, () -> PortResolver.resolve(bounds, node, null));
    assertThrows(IllegalArgumentException.class, () -> PortResolver.resolve(bounds, null, anchor));
    assertThrows(IllegalArgumentException.class, () -> PortResolver.resolve(null, node, anchor));
    assertThrows(IllegalArgumentException.class,
        () -> PortResolver.resolve(bounds, node, Anchor.auto()));
    assertThrows(IllegalArgumentException.class, () -> PortResolver.resolve(bounds, group, anchor));
  }

  private static void assertCorner(PositionedNode bounds, DiagramNode node, Anchor anchor,
      Side side, double boxX, double y) {
    var location = PortLocation.resolve(node, anchor);
    assertEquals(side, location.side());
    assertPoint(boxX, y, location.boxPoint(bounds));
    assertProjection(bounds, node, anchor, 150.225, y);
  }

  private static void assertProjection(PositionedNode bounds, DiagramNode node, Anchor anchor,
      double x, double y) {
    var projected = PortResolver.resolve(bounds, node, anchor);
    assertPoint(x, y, projected);
    assertTrue(NodeGeometry.onBoundary(projected, bounds, node));
  }

  private static void assertPoint(double x, double y, Point point) {
    assertEquals(x, point.x(), 1e-9);
    assertEquals(y, point.y(), 1e-9);
  }

  private static DiagramNode node(NodeShape shape) {
    return new DefaultNode("n", "N", NodeStyle.builder().shape(shape).build());
  }

  private record DeclaredNode(String id, List<Port> ports) implements NodeWithPorts {
    @Override
    public String label() {
      return id;
    }
  }
}
