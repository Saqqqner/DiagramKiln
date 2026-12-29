package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.Direction;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramIndex;
import io.github.saqqqner.diagramkiln.internal.validation.EdgeLabelGeometryValidator;
import io.github.saqqqner.diagramkiln.internal.validation.GeometryValidator;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.layout.LayoutEngine;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import java.io.StringReader;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class PortExportTest {
  private static final double EPSILON = 0.00001;
  private static final EdgeLabelSize LABEL = new EdgeLabelSize(40.5, 12.25);
  private static final String API_LABEL = "Gateway endpoint";
  private static final String HEADER = "Wide header for the nested pinned service";
  private static final double MEASURED_WIDTH = 23.45;
  private static final double MEASURED_HEIGHT = 37.25;

  @ParameterizedTest
  @CsvSource(
  {"RIGHT, false, false", "RIGHT, false, true", "RIGHT, true, false", "RIGHT, true, true",
      "DOWN, false, false", "DOWN, false, true", "DOWN, true, false", "DOWN, true, true"
  })
  void mixedNestedMatrix(Direction direction, boolean reversed, boolean labeled) throws Exception {
    var data = mixedDiagram(reversed);
    for (boolean resized : new boolean[]
    {false, true
    }) {
      var elk = new ElkLayout();
      var layout = new LayoutEngine() {
        @Override
        public LayoutResult layout(DiagramData diagram, LayoutOptions options) {
          assertFalse(labeled);
          var geometry = elk.layout(diagram, options);
          assertMixedGeometry(diagram, geometry, reversed, resized);
          return geometry;
        }

        @Override
        public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
            EdgeLabelSize fallback) {
          assertTrue(labeled);
          var result = elk.layoutWithEdgeLabels(diagram, options, fallback);
          assertMixedGeometry(diagram, result.geometry(), reversed, resized);
          EdgeLabelGeometryValidator.validate(diagram, result);
          assertEquals(List.of(0, 1, 2, 3),
              result.labels().stream().map(label -> label.edgeIndex()).sorted().toList());
          assertTrue(result.labels().stream().allMatch(label -> label.x() >= 0 && label.y() >= 0
              && label.width() == LABEL.width() && label.height() == LABEL.height()));
          return result;
        }
      };
      var exporter = DrawioExporter.builder().layoutOptions(LayoutOptions.builder()
          .direction(direction).nodeSize(114.5, 68.25).groupPadding(18.25).build()).layout(layout);
      if (resized) {
        exporter.autoSize(AutoSizeOptions.builder()
            .nodes(n -> n.mode(SizeMode.FIT_CONTENT).padding(0))
            .groupHeaders(g -> g.mode(SizeMode.FIT_CONTENT).padding(0))
            .measurer(
                (line, style) -> new TextMetrics(MEASURED_WIDTH * line.length(), MEASURED_HEIGHT))
            .build());
      }
      if (labeled)
        exporter.edgeLabels(LABEL);

      var document = parse(exporter.build().toXml(data));
      var group = cell(document, "node-0");
      var api = cell(document, "node-1");
      var cross = cell(document, "edge-0");
      var inbound = cell(document, "edge-1");
      var local = cell(document, "edge-3");
      assertEquals(group.getAttribute("id"), api.getAttribute("parent"));
      assertEquals(group.getAttribute("id"), local.getAttribute("parent"));
      assertEquals("1", cross.getAttribute("parent"));
      assertEquals("node-1", cross.getAttribute(reversed ? "target" : "source"));
      assertXmlAnchor(cross, reversed, 1, 0.5);
      assertXmlAnchor(inbound, !reversed, 0, 0.75);
      assertXmlAnchor(local, reversed, 1, 0.5);
      assertEquals(labeled ? "0" : "1", geometry(local).getAttribute("relative"));
      if (resized) {
        assertEquals(Math.ceil(MEASURED_WIDTH * API_LABEL.length()), geometryNumber(api, "width"),
            EPSILON);
        assertEquals(Math.ceil(MEASURED_HEIGHT), geometryNumber(api, "height"), EPSILON);
        if (direction == Direction.DOWN) {
          // The retry pads both sides by half the width needed for the header.
          assertTrue(geometryNumber(api, "x") >= MEASURED_WIDTH * HEADER.length() / 2 - EPSILON);
        }
      }
    }
  }

  @ParameterizedTest
  @CsvSource(
  {"RECTANGLE, false", "RECTANGLE, true", "ELLIPSE, false", "DIAMOND, false"
  })
  void writesProjectedXmlAnchorsAfterFractionalLayout(NodeShape shape, boolean rounded)
      throws Exception {
    double nearCorner = 0.00000005;
    var data = Diagrams.fluent("Edges")
        .group("g", "Group",
            g -> g.node("a", "A",
                n -> n.shape(shape).rounded(rounded).arcSize(20).size(100.2, 60.5)
                    .tooltip("Wrapped terminal")))
        .node("b", "B").node("c", "C").node("d", "D").node("e", "E").node("f", "F")
        .edge("a", "b", e -> e.from(1, 0)).edge("c", "a", e -> e.to(0, 0))
        .edge("a", "d", e -> e.from(1, 1)).edge("e", "a", e -> e.to(0, 1))
        .edge("a", "f", e -> e.from(nearCorner, 0)).build();
    var doc = parse(DrawioExporter.builder()
        .layoutOptions(LayoutOptions.builder().nodeSize(90.3, 54.2).groupPadding(18.25).build())
        .build().toXml(data));
    var wrapper = (Element) doc.getElementsByTagName("object").item(0);
    assertEquals("node-1", wrapper.getAttribute("id"));
    double sideInset = rounded ? 12.1 / 100.2 : 0;
    double leftX = shape == NodeShape.RECTANGLE ? sideInset : 0.5;
    double rightX = shape == NodeShape.RECTANGLE ? 1 - sideInset : 0.5;
    assertXmlAnchor(cell(doc, "edge-0"), false, rightX, 0);
    assertXmlAnchor(cell(doc, "edge-1"), true, leftX, 0);
    assertXmlAnchor(cell(doc, "edge-2"), false, rightX, 1);
    assertXmlAnchor(cell(doc, "edge-3"), true, leftX, 1);
    assertEquals(wrapper.getAttribute("id"), cell(doc, "edge-0").getAttribute("source"));
    assertEquals(wrapper.getAttribute("id"), cell(doc, "edge-1").getAttribute("target"));
    var near = cell(doc, "edge-4");
    double topY = switch (shape) {
      case RECTANGLE -> {
        double radius = 12.1;
        double dx = nearCorner * 100.2;
        yield rounded ? (radius - Math.sqrt(dx * (2 * radius - dx))) / 60.5 : 0;
      }
      case ELLIPSE -> 0.5 - Math.sqrt(nearCorner * (1 - nearCorner));
      case DIAMOND -> 0.5 - nearCorner;
    };
    assertXmlAnchor(near, false, nearCorner, topY);
    assertEquals(nearCorner, styleNumber(near, "exitX"), 1e-10);
  }

  @Test
  void unusedPortDeclarationsPreserveExactAutomaticXml() {
    var ordinary = Diagrams.fluent("Control").node("a", "A").node("b", "B")
        .edge("a", "b", e -> e.label("Automatic")).build();
    var declared = Diagrams.fluent("Control")
        .node("a", "A", n -> n.port("unused", Side.LEFT).port("exact", 0.25, 1))
        .node("b", "B", n -> n.port("unused", Side.BOTTOM))
        .edge("a", "b", e -> e.label("Automatic")).build();
    var exporter = DrawioExporter.create();
    assertEquals(exporter.toXml(ordinary), exporter.toXml(declared));
  }

  @Test
  void failsOnSecondPageWithWrongBoundaryPointBeforeLayingOutThirdPage() {
    var document = Diagrams.document().page("first", "First", simplePage("First", Side.RIGHT))
        .page("second", "Second", simplePage("Second", Side.LEFT))
        .page("third", "Third", simplePage("Third", Side.RIGHT)).build();
    var seen = new ArrayList<String>();
    var exporter = DrawioExporter.builder().layout((diagram, options) -> {
      seen.add(diagram.sectionName());
      return customGeometry();
    }).build();
    var failure = assertThrows(IllegalArgumentException.class,
        () -> exporter.documentToXml(document));
    assertTrue(failure.getMessage().contains("Page 'second'"));
    assertTrue(failure.getMessage().contains("Edge 0 source"));
    assertEquals(List.of("First", "Second"), seen);
  }

  @Test
  void propagatesCustomEngineExceptionsUnchanged() {
    var original = new IllegalArgumentException("engine failure");
    var document = Diagrams.document().page("page", "Page", simplePage("Page", Side.RIGHT)).build();
    var exporter = DrawioExporter.builder().layout((data, options) -> {
      throw original;
    }).build();
    assertSame(original,
        assertThrows(IllegalArgumentException.class, () -> exporter.documentToXml(document)));
  }

  private static DiagramData mixedDiagram(boolean reversed) {
    var graph = Diagrams.fluent("Matrix").group("g", HEADER, g -> {
      g.node("api", API_LABEL, n -> n.port("service", Side.RIGHT)).node("internal", "Internal");
      directed(g, "api", "internal", reversed, e -> namedEnd(e.label("Local"), reversed));
    }).node("external", "External").node("inbound", "Inbound").node("auto", "Automatic");
    directed(graph, "api", "external", reversed, e -> namedEnd(e.label("Cross"), reversed));
    directed(graph, "inbound", "api", reversed, e -> {
      e.label("Inline");
      if (reversed)
        e.from(0, 0.75);
      else
        e.to(0, 0.75);
    });
    directed(graph, "api", "auto", reversed, e -> e.label("Auto"));
    return graph.build();
  }

  private static void namedEnd(EdgeOptions edge, boolean reversed) {
    if (reversed)
      edge.toPort("service");
    else
      edge.fromPort("service");
  }

  private static void directed(FluentDiagramBuilder graph, String source, String target,
      boolean reversed, Consumer<EdgeOptions> configure) {
    graph.edge(reversed ? target : source, reversed ? source : target, configure);
  }

  private static void assertMixedGeometry(DiagramData data, LayoutResult geometry, boolean reversed,
      boolean resized) {
    GeometryValidator.validate(data, geometry);
    assertEquals(List.of(0, 1, 2, 3),
        geometry.edges().stream().map(RoutedEdge::edgeIndex).sorted().toList());
    var index = new DiagramIndex(data);
    assertEquals("g", index.edgeParentId(index.edges().get(3)));
    var api = geometry.nodes().stream().filter(n -> n.id().equals("api")).findFirst().orElseThrow();
    assertEquals(resized ? Math.ceil(MEASURED_WIDTH * API_LABEL.length()) : 114.5, api.width(),
        EPSILON);
    assertEquals(resized ? Math.ceil(MEASURED_HEIGHT) : 68.25, api.height(), EPSILON);
    for (var edge : geometry.edges()) {
      int i = edge.edgeIndex();
      if (i == 2)
        continue;
      boolean left = i == 1;
      boolean source = left == reversed;
      var points = edge.points();
      var end = points.get(source ? 0 : points.size() - 1);
      assertEquals(api.x() + (left ? 0 : api.width()), end.x(), EPSILON);
      assertEquals(api.y() + api.height() * (left ? 0.75 : 0.5), end.y(), EPSILON);
      var neighbor = firstDistinctPoint(points, source, end);
      assertEquals(end.y(), neighbor.y(), EPSILON);
      assertTrue((neighbor.x() - end.x()) * (left ? -1 : 1) > EPSILON);
    }
  }

  private static Point firstDistinctPoint(List<Point> points, boolean source, Point terminal) {
    int step = source ? 1 : -1;
    for (int i = source ? 1 : points.size() - 2; i >= 0 && i < points.size(); i += step) {
      var point = points.get(i);
      if (Math.abs(point.x() - terminal.x()) > EPSILON
          || Math.abs(point.y() - terminal.y()) > EPSILON)
        return point;
    }
    throw new AssertionError("Route has no distinct point from " + terminal);
  }

  private static DiagramData simplePage(String caption, Side side) {
    return Diagrams.fluent(caption).node("a", "A").node("b", "B").edge("a", "b", e -> e.from(side))
        .build();
  }

  private static LayoutResult customGeometry() {
    return new LayoutResult(
        List.of(new PositionedNode("a", 0, 0, 100, 40), new PositionedNode("b", 130, 0, 90, 40)),
        List.of(new RoutedEdge(0, List.of(new Point(100, 20), new Point(130, 5)))));
  }

  private static void assertXmlAnchor(Element cell, boolean target, double x, double y) {
    String prefix = target ? "entry" : "exit";
    assertEquals(x, styleNumber(cell, prefix + "X"), EPSILON);
    assertEquals(y, styleNumber(cell, prefix + "Y"), EPSILON);
    assertEquals(0, styleNumber(cell, "exitPerimeter"));
    assertEquals(0, styleNumber(cell, "entryPerimeter"));
  }

  private static Document parse(String xml) throws Exception {
    var factory = DocumentBuilderFactory.newInstance();
    factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
    return factory.newDocumentBuilder().parse(new InputSource(new StringReader(xml)));
  }

  private static Element cell(Document document, String id) {
    var cells = document.getElementsByTagName("mxCell");
    for (int i = 0; i < cells.getLength(); i++) {
      var cell = (Element) cells.item(i);
      if (id.equals(cell.getAttribute("id")))
        return cell;
    }
    throw new AssertionError("Missing cell " + id);
  }

  private static Element geometry(Element cell) {
    return (Element) cell.getElementsByTagName("mxGeometry").item(0);
  }

  private static double geometryNumber(Element cell, String key) {
    return Double.parseDouble(geometry(cell).getAttribute(key));
  }

  private static double styleNumber(Element cell, String key) {
    for (String term : cell.getAttribute("style").split(";")) {
      if (term.startsWith(key + "="))
        return Double.parseDouble(term.substring(key.length() + 1));
    }
    throw new AssertionError("Missing style property " + key);
  }
}
