package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.layout.LayoutEngine;
import io.github.saqqqner.diagramkiln.style.DiagramTheme;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class ThemeExportTest {
  private static final TextMeasurer BY_FONT_SIZE = (line,
      style) -> new TextMetrics(line.length() * style.fontSize(), style.fontSize());
  private static final String LEGACY_XML = """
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
                          <mxGeometry as="geometry" height="40.0" width="110.0" x="0.0"\s\
      y="0.0"/>
                      </mxCell>
                  </root>
              </mxGraphModel>
          </diagram>
      </mxfile>
      """.replace("\n", System.lineSeparator());

  @Test
  void themeBeforeMeasurement() throws Exception {
    var original = new DefaultDiagram("Page", List.of(new DefaultNode("a", "ABCD")), List.of());
    var style = NodeStyle.builder().fontSize(16).build();
    var theme = DiagramTheme.builder().node(style).build();
    var sizing = AutoSizeOptions.builder()
        .nodes(n -> n.mode(SizeMode.FIT_CONTENT).minWidth(1).minHeight(1).padding(0))
        .measurer(BY_FONT_SIZE).build();
    var engineInput = new AtomicReference<DiagramData>();
    var elk = new ElkLayout();
    var builder = DrawioExporter.builder().layout((diagram, options) -> {
      engineInput.set(diagram);
      return elk.layout(diagram, options);
    });

    String xml = builder.theme(theme).autoSize(sizing).build().toXml(original);

    var measured = assertInstanceOf(SizedDiagramNode.class, engineInput.get().nodes().get(0));
    assertEquals(new NodeSize(64, 16), measured.size());
    assertEquals(style, measured.style());
    assertFalse(measured instanceof NodeWithOverrides);
    var cell = cell(parse(xml), "node-0");
    assertDimensions(cell, 64, 16);
    assertTrue(cell.getAttribute("style").contains("fontSize=16.0;"));
    builder.theme(Themes.DEFAULT).withoutAutoSize();
    assertEquals(xml, builder.autoSize(sizing).theme(theme).build().toXml(original));
  }

  @Test
  void defaultThemePreservesLegacyOutputAndBuilderChangesAffectOnlyLaterExporters() {
    var original = Diagrams.diagram("Page").node("a", "A").build();
    var builder = DrawioExporter.builder().nodeSize(110, 40)
        .layout((diagram, options) -> new LayoutResult(
            List.of(new PositionedNode("a", 0, 0, options.nodeWidth(), options.nodeHeight())),
            List.of()));
    assertEquals(LEGACY_XML, builder.build().toXml(original));
    assertSame(builder, builder.theme(Themes.MODERN));
    var modern = builder.build();
    String modernXml = modern.toXml(original);
    var reset = builder.theme(Themes.DEFAULT).build();
    assertThrows(IllegalArgumentException.class, () -> builder.theme(null));
    assertEquals(LEGACY_XML, builder.build().toXml(original));

    assertTrue(modernXml.contains("fillColor=#EFF6FF;"));
    assertEquals(LEGACY_XML, reset.toXml(original));
    assertEquals(modernXml, modern.toXml(original));
  }

  @Test
  void themedShapeControlsParallelCrossGroupAttachmentsWithoutAutoSizing() throws Exception {
    var original = Diagrams.diagram("Page").group("g", "Group", g -> g.node("a", "A"))
        .node("b", "B", NodeStyle.defaults()).edge("a", "b", "First").edge("a", "b", "Second")
        .build();
    var theme = DiagramTheme.builder().node(NodeStyle.builder().shape(NodeShape.DIAMOND).build())
        .group(GroupStyle.builder().headerHeight(54).build()).build();
    var exporter = DrawioExporter.builder().nodeSize(100, 80).theme(theme).build();
    var xml = exporter.toXml(original);
    var page = parse(xml);
    var a = cell(page, "node-1");
    var b = cell(page, "node-2");
    assertEquals("node-0", a.getAttribute("parent"));
    assertTrue(a.getAttribute("style").contains("shape=rhombus;"));
    assertTrue(b.getAttribute("style").contains("shape=rectangle;"));
    assertDimensions(a, 100, 80);
    assertTrue(cell(page, "node-0").getAttribute("style").contains("startSize=54.0;"));

    for (String id : List.of("edge-0", "edge-1")) {
      var edge = cell(page, id);
      assertEquals("1", edge.getAttribute("parent"));
      assertEquals("node-1", edge.getAttribute("source"));
      assertEquals("node-2", edge.getAttribute("target"));
      double x = styleNumber(edge, "exitX");
      double y = styleNumber(edge, "exitY");
      assertEquals(0.5, Math.abs(x - 0.5) + Math.abs(y - 0.5), 1e-8);
      assertTrue(x < 1, "Parallel route attaches away from the diamond's right corner");
    }

    var legacy = parse(DrawioExporter.builder().nodeSize(100, 80).build().toXml(original));
    assertEquals(1, styleNumber(cell(legacy, "edge-0"), "exitX"));
    assertEquals(1, styleNumber(cell(legacy, "edge-1"), "exitX"));
    assertEquals(xml, exporter.toXml(original));
  }

  @Test
  void themedHeadersAndEdgesReachLayoutAndSurviveBothFragmentExports() throws Exception {
    var pinnedLabel = new EdgeLabelSize(94, 29);
    var dashed = EdgeStyle.builder().dashed(true).buildOverrides();
    var original = Diagrams.diagram("生産 🚀")
        .group("outer", "Header", g -> g.group("inner", "Inner", i -> i.node("a", "A", 100, 60)))
        .node("b", "B", 90, 50).edgeWithOverrides("a", "b", "入 & +", dashed)
        .edgeWithOverrides("a", "b", "Pinned", dashed, pinnedLabel).build();
    var theme = DiagramTheme.builder()
        .group(GroupStyle.builder().fontSize(18).headerHeight(54).bold(true).build())
        .edge(EdgeStyle.builder().fontSize(20).strokeColor("#123456").build()).build();
    var sizing = AutoSizeOptions.builder().nodes(n -> n.padding(0)).groupHeaders(g -> g.padding(0))
        .edgeLabels(e -> e.mode(SizeMode.FIT_CONTENT).padding(0)).measurer(BY_FONT_SIZE).build();
    var elk = new ElkLayout();
    LayoutEngine recording = new LayoutEngine() {
      @Override
      public LayoutResult layout(DiagramData diagram, LayoutOptions options) {
        throw new AssertionError("Automatic edge sizing must use labeled layout");
      }

      @Override
      public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
          EdgeLabelSize fallback) {
        var group = assertInstanceOf(GroupHeaderLayout.class, diagram.nodes().get(0));
        assertEquals(theme.group(), group.groupStyle());
        assertEquals(108, group.minimumWidth());
        var measured = assertInstanceOf(SizedDiagramEdge.class, diagram.edges().get(0));
        assertEquals(new EdgeLabelSize(100, 20), measured.labelSize());
        assertEquals("#123456", measured.style().strokeColor());
        assertTrue(measured.style().dashed());
        assertFalse(measured instanceof EdgeWithOverrides);
        var pinned = assertInstanceOf(SizedDiagramEdge.class, diagram.edges().get(1));
        assertEquals(pinnedLabel, pinned.labelSize());
        return elk.layoutWithEdgeLabels(diagram, options, fallback);
      }
    };
    var exporter = DrawioExporter.builder().theme(theme).autoSize(sizing).layout(recording).build();

    var result = exporter.export(original);

    var page = parse(result.xml());
    var group = cell(page, "node-0");
    assertTrue(group.getAttribute("style").contains("startSize=54.0;"));
    var inner = cell(page, "node-1");
    assertTrue(Double.parseDouble(geometry(inner).getAttribute("y")) >= 54);
    var a = cell(page, "node-2");
    assertEquals("node-1", a.getAttribute("parent"));
    assertDimensions(a, 100, 60);
    assertDimensions(cell(page, "node-3"), 90, 50);
    var measured = cell(page, "edge-0");
    assertEquals("入 & +", measured.getAttribute("value"));
    assertEquals("1", measured.getAttribute("parent"));
    assertTrue(measured.getAttribute("style").contains("fontSize=20.0;"));
    assertDimensions(measured, 100, 20);
    assertDimensions(cell(page, "edge-1"), 94, 29);
    assertEquals(result.xml(), decode(result.drawioFragment()));
    assertEquals(result.xml(), decode(exporter.toDrawioFragment(original)));
  }

  private Document parse(String xml) throws Exception {
    return DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(xml)));
  }

  private Element cell(Document document, String id) {
    var cells = document.getElementsByTagName("mxCell");
    for (int i = 0; i < cells.getLength(); i++) {
      var cell = (Element) cells.item(i);
      if (id.equals(cell.getAttribute("id")))
        return cell;
    }
    throw new AssertionError("Missing cell " + id);
  }

  private Element geometry(Element cell) {
    return (Element) cell.getElementsByTagName("mxGeometry").item(0);
  }

  private void assertDimensions(Element cell, double width, double height) {
    var geometry = geometry(cell);
    assertEquals(width, Double.parseDouble(geometry.getAttribute("width")));
    assertEquals(height, Double.parseDouble(geometry.getAttribute("height")));
  }

  private double styleNumber(Element cell, String key) {
    for (String term : cell.getAttribute("style").split(";")) {
      if (term.startsWith(key + "="))
        return Double.parseDouble(term.substring(key.length() + 1));
    }
    throw new AssertionError("Missing style property " + key);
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
}
