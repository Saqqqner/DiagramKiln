package io.github.saqqqner.diagramkiln;

import static io.github.saqqqner.diagramkiln.internal.sizing.PreparedGeometryValidator.validate;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedEdgeLabel;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import io.github.saqqqner.diagramkiln.dto.SizedEdge;
import io.github.saqqqner.diagramkiln.dto.SizedNode;
import io.github.saqqqner.diagramkiln.internal.sizing.PreparedDiagram;
import io.github.saqqqner.diagramkiln.internal.xml.DrawioXmlWriter;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PreparedGeometryValidatorTest {
  private static final double SMALL_DELTA = 0.000001;
  private static final DefaultDiagram DATA = new DefaultDiagram("page",
      List.of(new SizedNode("explicit", "Explicit", new NodeSize(30, 20)),
          new PreparedGroup("group", "Header",
              new DefaultDiagram("children",
                  List.of(new SizedNode("measured", "Measured", new NodeSize(50, 40))),
                  List.of(edge("measured", "measured"))),
              GroupStyle.defaults(), 100)),
      List.of(edge("explicit", "measured")));
  private static final PreparedDiagram PREPARED = new PreparedDiagram(DATA, Set.of("measured"),
      Set.of(1), Map.of("group", 100.0));
  private static final List<RoutedEdge> ROUTES = List.of(
      new RoutedEdge(1, List.of(new Point(120, 60), new Point(170, 60))),
      new RoutedEdge(0, List.of(new Point(31, 60), new Point(120, 60))));
  private static final PositionedEdgeLabel EXPLICIT_LABEL = new PositionedEdgeLabel(0, 60, 50, 21,
      11);

  @Test
  void engineSizes() {
    var explicitResized = geometry(50, 40, 100, 160);
    var measuredResized = geometry(51, 40, 100, 160);
    var labelTooSmall = labels(20, 9);
    var headerTooNarrow = geometry(50, 40, 99, 160);

    assertDoesNotThrow(() -> validate(PREPARED, explicitResized, labels(20, 10)));
    assertThrows(IllegalArgumentException.class,
        () -> validate(PREPARED, measuredResized, labels(20, 10)));
    assertThrows(IllegalArgumentException.class,
        () -> validate(PREPARED, explicitResized, labelTooSmall));
    assertThrows(IllegalArgumentException.class,
        () -> validate(PREPARED, headerTooNarrow, labels(20, 10)));
    assertThrows(IllegalArgumentException.class,
        () -> validate(PREPARED, geometry(50, 41, 100, 160), labels(20, 10)));
    assertThrows(IllegalArgumentException.class,
        () -> validate(PREPARED, explicitResized, labels(21, 10)));
    assertDoesNotThrow(() -> validate(PREPARED,
        geometry(50 + SMALL_DELTA, 40 - SMALL_DELTA, 100 - SMALL_DELTA, 160),
        labels(20 + SMALL_DELTA, 10 - SMALL_DELTA)));
    assertDoesNotThrow(() -> validate(PREPARED, geometry(50, 40, 101, 161), labels(20, 10)));
  }

  @Test
  void identifiesMissingAndNonfiniteMeasuredGeometry() {
    var valid = geometry(50, 40, 100, 160);
    assertInvalid("null", null, labels(20, 10));
    assertInvalid("measured", new LayoutResult(List.of(), ROUTES), labels(20, 10));
    assertInvalid("group", new LayoutResult(List.of(valid.nodes().get(0)), ROUTES), labels(20, 10));
    assertInvalid("edge 1", valid, List.of());
    assertInvalid("null labels", valid, null);
    assertInvalid("measured", geometry(50, Double.NaN, 100, 160), labels(20, 10));
    assertInvalid("group", geometry(50, 40, Double.POSITIVE_INFINITY, 160), labels(20, 10));
    assertInvalid("group", geometry(50, 40, 100, Double.NaN), labels(20, 10));
    assertInvalid("edge 1", valid, labels(Double.NaN, 10));
  }

  @Test
  void writerRetainsStructuralValidationAndLegacyGeometry() {
    var layout = geometry(50, 40, 100, 160);
    var label = labels(20, 10).get(0);
    var writer = new DrawioXmlWriter();
    assertDoesNotThrow(() -> writer.write(DATA, new LabeledLayoutResult(layout, labels(20, 10))));
    var duplicate = assertThrows(IllegalArgumentException.class, () -> writer.write(DATA,
        new LabeledLayoutResult(layout, List.of(label, EXPLICIT_LABEL, label))));
    assertTrue(duplicate.getMessage().contains("Duplicate label for edge 1"));

    var untracked = new PreparedDiagram(DATA, Set.of(), Set.of(), Map.of());
    assertDoesNotThrow(() -> validate(untracked, geometry(51, 41, 99, 161), List.of()));
    assertDoesNotThrow(() -> validate(untracked, layout, labels(21, 11)));
  }

  private static SizedEdge edge(String source, String target) {
    return new SizedEdge(source, target, "Label", EdgeStyle.defaults(), new EdgeLabelSize(20, 10));
  }

  private static List<PositionedEdgeLabel> labels(double width, double height) {
    return List.of(new PositionedEdgeLabel(1, 150, 100, width, height), EXPLICIT_LABEL);
  }

  private static LayoutResult geometry(double width, double height, double groupWidth,
      double groupHeight) {
    return new LayoutResult(List.of(new PositionedNode("measured", 120, 40, width, height),
        new PositionedNode("group", 100, 0, groupWidth, groupHeight),
        new PositionedNode("explicit", 0, 50, 31, 21)), ROUTES);
  }

  private static void assertInvalid(String context, LayoutResult layout,
      List<PositionedEdgeLabel> labels) {
    var error = assertThrows(IllegalArgumentException.class,
        () -> validate(PREPARED, layout, labels));
    assertTrue(error.getMessage().contains(context), error::getMessage);
  }
}
