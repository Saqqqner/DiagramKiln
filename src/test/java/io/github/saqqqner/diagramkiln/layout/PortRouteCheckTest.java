package io.github.saqqqner.diagramkiln.layout;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.internal.geometry.PortLocation;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;

import org.junit.jupiter.api.Test;

import java.util.List;

class PortRouteCheckTest {
  private static final PositionedNode BOUNDS = new PositionedNode("n", 0, 0, 100, 60);
  private static final PortLocation RIGHT = new PortLocation(Side.RIGHT, 0);
  private static final Point RIGHT_CORNER = new Point(100, 0);

  @Test
  void wrongCornerAndDirection() {
    var ellipse = new DefaultNode("n", "N", NodeStyle.builder().shape(NodeShape.ELLIPSE).build());
    assertEquals(new Point(50, 0), RIGHT.project(BOUNDS, ellipse));
    assertEquals(RIGHT.project(BOUNDS, ellipse),
        new PortLocation(Side.LEFT, 0).project(BOUNDS, ellipse));

    var error = assertThrows(IllegalArgumentException.class, () -> PortRouteCheck.raw(7, true,
        List.of(new Point(0, 0), new Point(-10, 0)), BOUNDS, RIGHT));
    for (String detail : List.of("7", "source", "RIGHT", "expected", "actual"))
      assertTrue(error.getMessage().contains(detail), error::getMessage);

    assertThrows(IllegalArgumentException.class,
        () -> PortRouteCheck.raw(0, true, List.of(RIGHT_CORNER, new Point(90, 0)), BOUNDS, RIGHT));
    assertThrows(IllegalArgumentException.class,
        () -> PortRouteCheck.raw(0, false, List.of(new Point(90, 0), RIGHT_CORNER), BOUNDS, RIGHT));
  }

  @Test
  void walksPastDuplicateTerminalPointsAtBothEndsOfALoop() {
    var loop = List.of(RIGHT_CORNER, RIGHT_CORNER, new Point(100, 0.00001), new Point(120, 0),
        new Point(120, -20), new Point(130, -20), new Point(130, 0), RIGHT_CORNER, RIGHT_CORNER);
    assertDoesNotThrow(() -> PortRouteCheck.raw(0, true, loop, BOUNDS, RIGHT));
    assertDoesNotThrow(() -> PortRouteCheck.raw(0, false, loop, BOUNDS, RIGHT));
  }

  @Test
  void checksBothLegsIndependentlyAndRejectsAnAllCoincidentRoute() {
    var loop = List.of(RIGHT_CORNER, new Point(120, 0), new Point(120, -20), new Point(100, -20),
        RIGHT_CORNER);
    assertDoesNotThrow(() -> PortRouteCheck.raw(0, true, loop, BOUNDS, RIGHT));
    assertThrows(IllegalArgumentException.class,
        () -> PortRouteCheck.raw(0, false, loop, BOUNDS, RIGHT));
    assertThrows(IllegalArgumentException.class,
        () -> PortRouteCheck.raw(0, true, List.of(RIGHT_CORNER, RIGHT_CORNER), BOUNDS, RIGHT));
  }

  @Test
  void usesInclusivePerAxisToleranceForRawPointsAndTangents() {
    for (double offset : new double[]
    {Math.nextDown(0.00001), 0.00001
    }) {
      assertDoesNotThrow(() -> PortRouteCheck.raw(0, true,
          List.of(new Point(100, offset), new Point(110, offset)), BOUNDS, RIGHT));
      assertDoesNotThrow(() -> PortRouteCheck.raw(0, true,
          List.of(RIGHT_CORNER, new Point(110, offset)), BOUNDS, RIGHT));
    }
    double outside = Math.nextUp(0.00001);
    assertThrows(IllegalArgumentException.class, () -> PortRouteCheck.raw(0, true,
        List.of(new Point(100, outside), new Point(110, outside)), BOUNDS, RIGHT));
    assertThrows(IllegalArgumentException.class, () -> PortRouteCheck.raw(0, true,
        List.of(RIGHT_CORNER, new Point(110, outside)), BOUNDS, RIGHT));

    var left = new PortLocation(Side.LEFT, 0);
    var corner = new Point(0, 0);
    assertDoesNotThrow(() -> PortRouteCheck.raw(0, true,
        List.of(new Point(-0.00001, 0.00001), new Point(-1, 0.00001)), BOUNDS, left));
    assertThrows(IllegalArgumentException.class, () -> PortRouteCheck.raw(0, true,
        List.of(new Point(-outside, 0), new Point(-1, 0)), BOUNDS, left));
    assertThrows(IllegalArgumentException.class,
        () -> PortRouteCheck.raw(0, true, List.of(corner, new Point(-0.00001, 0)), BOUNDS, left));
    assertDoesNotThrow(
        () -> PortRouteCheck.raw(0, true, List.of(corner, new Point(-outside, 0)), BOUNDS, left));
  }
}
