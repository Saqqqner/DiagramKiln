package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedEdgeLabel;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.layout.LayoutEngine;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashSet;
import java.util.List;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class AutoSizeExportTest {
  private final DiagramData data = Diagrams.diagram("Page").node("a", "A").node("b", "B")
      .edge("a", "b", "Link").build();
  private final RecordingEngine engine = new RecordingEngine();
  private final DrawioExporter.Builder b = DrawioExporter.builder().layout(engine);
  private final EdgeLabelSize manual = new EdgeLabelSize(220, 70);
  private final String legacyXml = """
      <?xml version="1.0" encoding="UTF-8" standalone="no"?>
      <mxfile compressed="false">
          <diagram id="page-1" name="Page">
              <mxGraphModel>
                  <root>
                      <mxCell id="0"/>
                      <mxCell id="1" parent="0"/>
                      <mxCell id="node-0" parent="1" style="shape=rectangle;rounded=0;\
      arcSize=15.0;absoluteArcSize=0;fillColor=#FFFFFF;whiteSpace=wrap;html=0;\
      strokeColor=#000000;strokeWidth=1.0;dashed=0;fontColor=#000000;fontSize=12.0;fontStyle=0;\
      " value="A" vertex="1">
                          <mxGeometry as="geometry" height="60.0" width="160.0" x="0.0"\s\
      y="0.0"/>
                      </mxCell>
                      <mxCell id="node-1" parent="1" style="shape=rectangle;rounded=0;\
      arcSize=15.0;absoluteArcSize=0;fillColor=#FFFFFF;whiteSpace=wrap;html=0;\
      strokeColor=#000000;strokeWidth=1.0;dashed=0;fontColor=#000000;fontSize=12.0;fontStyle=0;\
      " value="B" vertex="1">
                          <mxGeometry as="geometry" height="60.0" width="160.0" x="400.0"\s\
      y="0.0"/>
                      </mxCell>
                      <mxCell edge="1" id="edge-0" parent="1" source="node-0"\s\
      style="noEdgeStyle=1;orthogonalLoop=0;rounded=0;arcSize=20.0;jumpStyle=none;jumpSize=6.0;\
      endSize=6.0;exitPerimeter=0;entryPerimeter=0;startArrow=none;endArrow=block;startFill=1;\
      endFill=1;whiteSpace=wrap;html=0;strokeColor=#000000;strokeWidth=1.0;dashed=0;\
      fontColor=#000000;fontSize=12.0;fontStyle=0;exitX=1.0;exitY=0.5;entryX=0.0;entryY=0.5;"\s\
      target="node-1" value="Link">
                          <mxGeometry as="geometry" relative="1"/>
                      </mxCell>
                  </root>
              </mxGraphModel>
          </diagram>
      </mxfile>
      """.replace("\n", System.lineSeparator());

  @Test
  void roundTrip() throws Exception {
    var nested = Diagrams.diagram("Статус 🚀")
        .group("outer", "Заказы",
            g -> g.group("inside", "Проверка & <оплата>", inner -> inner.node("in", "Вход 🚀"))
                .group("next", "Доставка", next -> next.node("out", "Выход")))
        .edge("in", "out", "Готово & 100% + 🚀").build();
    var export = b.autoSize().build().export(nested);
    assertEquals(export.xml(), decode(export.drawioFragment()));
    assertEquals(1, engine.layoutCalls());
    assertTrue(export.xml().contains("html=0"));
  }

  @Test
  void wrappedHeaderAndLabelUseParentRelativeGeometry() throws Exception {
    var grouped = Diagrams.diagram("Page").group("g", "AB",
        g -> g.node("a", "A", 100, 40).node("b", "B", 100, 40).edge("a", "b", "C")).build();
    var sizing = AutoSizeOptions.builder().groupHeaders(g -> g.padding(0).maxWidth(80))
        .edgeLabels(e -> e.padding(0))
        .measurer((line, style) -> new TextMetrics(80 * line.length(), 24)).build();
    var layout = new RecordingEngine() {
      public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
          EdgeLabelSize size) {
        var geometry = new LayoutResult(List.of(new PositionedNode("g", 100, 100, 500, 300),
            new PositionedNode("a", 140, 180, 100, 40), new PositionedNode("b", 400, 180, 100, 40)),
            List.of(new RoutedEdge(0, List.of(new Point(240, 200), new Point(280, 200),
                new Point(280, 300), new Point(400, 300), new Point(400, 200)))));
        return new LabeledLayoutResult(geometry,
            List.of(new PositionedEdgeLabel(0, 280, 228, 80, 24)));
      }
    };
    var xml = b.layout(layout).autoSize(sizing).build().toXml(grouped);
    var document = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(xml)));
    var cells = document.getElementsByTagName("mxCell");
    var group = (Element) cells.item(2);
    assertEquals("A\nB", group.getAttribute("value"));
    assertTrue(group.getAttribute("style").contains("startSize=48.0;"));
    var edge = (Element) cells.item(5);
    assertEquals(group.getAttribute("id"), edge.getAttribute("parent"));
    var points = (Element) edge.getElementsByTagName("Array").item(0);
    var bend = (Element) points.getElementsByTagName("mxPoint").item(0);
    assertEquals(180, Double.parseDouble(bend.getAttribute("x")));
    assertEquals(100, Double.parseDouble(bend.getAttribute("y")));
    var geometry = (Element) edge.getElementsByTagName("mxGeometry").item(0);
    assertEquals("0", geometry.getAttribute("relative"));
    // The label center (320, 240) is 40 pixels below the endpoint midpoint (320, 200).
    var offset = (Element) edge.getElementsByTagName("mxPoint").item(0);
    assertEquals("offset", offset.getAttribute("as"));
    assertEquals(0, Double.parseDouble(offset.getAttribute("x")));
    assertEquals(40, Double.parseDouble(offset.getAttribute("y")));
  }

  @Test
  void precedence() {
    assertEquals(legacyXml, b.build().toXml(data));
    var saved = b.autoSize().build();
    var disabled = b.withoutEdgeLabels().build();
    saved.toXml(data);
    assertTrue(engine.lastWasLabeled());
    assertEquals(new EdgeLabelSize(120, 24), engine.fallback);
    assertInstanceOf(SizedDiagramEdge.class, engine.input.edges().get(0));
    disabled.toXml(data);
    assertFalse(engine.lastWasLabeled());
    assertInstanceOf(SizedDiagramNode.class, engine.input.nodes().get(0));
    assertEquals(legacyXml, b.withoutAutoSize().build().toXml(data));
    assertThrows(IllegalArgumentException.class, () -> b.autoSize(null));
  }

  @Test
  void automaticEdgesUseAndRestoreTheLastActiveManualFallback() {
    var edges = AutoSizeOptions.builder().edgeLabels(e -> e.mode(SizeMode.GROW_ONLY)).build();
    var automatic = b.edgeLabels(manual).autoSize(edges).build();
    var restored = b.withoutAutoSize().build();
    automatic.toXml(data);
    assertEquals(manual, engine.fallback);
    assertEquals(manual,
        assertInstanceOf(SizedDiagramEdge.class, engine.input.edges().get(0)).labelSize());
    restored.toXml(data);
    assertEquals(manual, engine.fallback);
    assertFalse(engine.input.edges().get(0) instanceof SizedDiagramEdge);

    b.withoutEdgeLabels().autoSize(edges).build().toXml(data);
    assertEquals(new EdgeLabelSize(120, 24), engine.fallback);
    assertEquals(legacyXml, b.withoutEdgeLabels().build().toXml(data));
    b.autoSize(edges).edgeLabels(manual).build().toXml(data);
    assertEquals(manual, engine.fallback);
    assertFalse(engine.input.edges().get(0) instanceof SizedDiagramEdge);
  }

  @Test
  void targetsAreReplacedAndManualPlacementKeepsNodeAndHeaderSettings() {
    var grouped = Diagrams.diagram("Page").group("g", "Header", g -> g.node("a", "A"))
        .node("b", "B").edge("a", "b", "Link").build();
    b.autoSize().autoSize(AutoSizeOptions.builder().nodes(n -> n.padding(0)).build()).build()
        .toXml(grouped);
    assertFalse(engine.lastWasLabeled());
    assertFalse(engine.input.nodes().get(0) instanceof GroupHeaderLayout);
    assertInstanceOf(SizedDiagramNode.class, engine.input.nodes().get(1));

    b.autoSize(AutoSizeOptions.builder().groupHeaders(g -> g.padding(0)).build()).build()
        .toXml(grouped);
    assertFalse(engine.lastWasLabeled());
    assertInstanceOf(GroupHeaderLayout.class, engine.input.nodes().get(0));
    assertFalse(engine.input.nodes().get(1) instanceof SizedDiagramNode);

    var all = AutoSizeOptions.builder().nodes(n -> n.mode(SizeMode.FIT_CONTENT).padding(5))
        .groupHeaders(g -> g.padding(1)).edgeLabels(e -> e.padding(2))
        .measurer((line, style) -> new TextMetrics(50, 20)).build();
    b.autoSize(all).edgeLabels(manual).build().toXml(grouped);
    assertEquals(manual, engine.fallback);
    assertFalse(engine.input.edges().get(0) instanceof SizedDiagramEdge);
    assertEquals(52,
        assertInstanceOf(GroupHeaderLayout.class, engine.input.nodes().get(0)).minimumWidth());
    assertEquals(60,
        assertInstanceOf(SizedDiagramNode.class, engine.input.nodes().get(1)).size().width());
  }

  @Test
  void combinedExportUsesOneLayoutPerCallAndLeavesEmptyEdgesUnmeasured() {
    var empty = Diagrams.diagram("Page").node("a", "A").node("b", "B").edge("a", "b", "").build();
    var exporter = b.autoSize().build();
    var first = exporter.export(empty);
    assertEquals(1, engine.calls);
    assertTrue(engine.lastWasLabeled());
    assertFalse(engine.input.edges().get(0) instanceof SizedDiagramEdge);
    assertEquals(first.xml(), exporter.toXml(empty));
    assertEquals(first.drawioFragment(), exporter.toDrawioFragment(empty));
    assertEquals(3, engine.calls);
  }

  @Test
  void capturesApplicationPropertiesOnceAndSerializesThePreparedTextAndStyle() {
    for (var mode : TextWrapMode.values()) {
      var reads = new HashSet<String>();
      DiagramNode node = new DiagramNode() {
        public String id() {
          assertTrue(reads.add("id"));
          return "a";
        }
        public NodeStyle style() {
          assertTrue(reads.add("style"));
          return NodeStyle.builder().bold(true).fontSize(19).build();
        }
        public String label() {
          assertTrue(reads.add("label"));
          return "<&";
        }
      };
      var sizing = AutoSizeOptions.builder()
          .nodes(n -> n.minWidth(1).maxWidth(10).padding(0).wrapMode(mode))
          .measurer((line, style) -> {
            assertEquals(new TextStyle(19, true), style);
            return new TextMetrics(line.length() * 10, 20);
          }).build();
      var xml = b.autoSize(sizing).build()
          .toXml(new DefaultDiagram("Page", List.of(node), List.of()));
      assertEquals(3, reads.size());
      assertTrue(xml.contains("fontSize=19.0;fontStyle=1;"));
      assertTrue(xml.contains(mode == TextWrapMode.EXPLICIT ? "&lt;&#10;&amp;" : "&lt;&amp;"), xml);
    }
  }

  @Test
  void validatesMeasuredResultsAndPreservesLegacyEngineDiagnostics() {
    var nodes = AutoSizeOptions.builder().nodes(n -> n.padding(0)).build();
    LayoutEngine legacy = (diagram, options) -> fixed();
    assertThrows(UnsupportedOperationException.class,
        () -> b.layout(legacy).autoSize().build().toXml(data));
    var mismatch = assertThrows(IllegalArgumentException.class,
        () -> b.autoSize(nodes).build().toXml(data));
    assertTrue(mismatch.getMessage().contains("measured node"));
    var ordinary = assertThrows(IllegalArgumentException.class,
        () -> b.layout((diagram, options) -> null).build().toXml(data));
    assertEquals("Layout engine returned null", ordinary.getMessage());
    LayoutEngine broken = new RecordingEngine() {
      public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
          EdgeLabelSize size) {
        return null;
      }
    };
    var labeled = assertThrows(IllegalArgumentException.class,
        () -> b.layout(broken).autoSize().build().toXml(data));
    assertEquals("Layout engine returned null labeled result", labeled.getMessage());
  }

  private String decode(String fragment) throws Exception {
    assertTrue(fragment.startsWith("#R"));
    var compressed = Base64.getDecoder()
        .decode(URLDecoder.decode(fragment.substring(2), StandardCharsets.UTF_8));
    var inflater = new Inflater(true);
    try (var input = new InflaterInputStream(new ByteArrayInputStream(compressed), inflater)) {
      var encoded = new String(input.readAllBytes(), StandardCharsets.US_ASCII);
      return URLDecoder.decode(encoded.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
    finally {
      inflater.end();
    }
  }

  private LayoutResult fixed() {
    return new LayoutResult(
        List.of(new PositionedNode("a", 0, 0, 160, 60), new PositionedNode("b", 400, 0, 160, 60)),
        List.of(new RoutedEdge(0, List.of(new Point(160, 30), new Point(400, 30)))));
  }

  private class RecordingEngine implements LayoutEngine {
    private DiagramData input;
    private EdgeLabelSize fallback;
    private int calls;

    int layoutCalls() {
      return calls;
    }

    boolean lastWasLabeled() {
      return fallback != null;
    }

    public LayoutResult layout(DiagramData diagram, LayoutOptions options) {
      calls++;
      input = diagram;
      fallback = null;
      if (diagram.equals(data)) {
        return fixed();
      }
      return new ElkLayout().layout(diagram, options);
    }

    public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
        EdgeLabelSize size) {
      calls++;
      input = diagram;
      fallback = size;
      return new ElkLayout().layoutWithEdgeLabels(diagram, options, size);
    }
  }
}
