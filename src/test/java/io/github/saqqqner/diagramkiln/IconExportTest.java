package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class IconExportTest {
  private static final String ROOT = "/mxfile/diagram/mxGraphModel/root/";
  private static final double EPSILON = 0.00001;
  private static final TextMeasurer UNUSED = (line, style) -> {
    throw new AssertionError("Unexpected text measurement for " + line);
  };

  @Test
  void measuredOffsets() throws Exception {
    var measurerCalls = new AtomicInteger();
    var beforeWrite = new AtomicInteger();
    var sizing = AutoSizeOptions.builder()
        .nodes(n -> n.mode(SizeMode.GROW_ONLY).minWidth(1).minHeight(1).padding(2))
        .measurer((line, style) -> {
          measurerCalls.incrementAndGet();
          return new TextMetrics(10 * line.length(), 14);
        }).build();
    var data = Diagrams.fluent("Overview")
        .node("api", "ABCD\nA", n -> n.shape(NodeShape.DIAMOND).icon(Icons.SERVER)).build();
    var exporter = DrawioExporter.builder().autoSize(sizing).layout((diagram, options) -> {
      beforeWrite.set(measurerCalls.get());
      return new ElkLayout().layout(diagram, options);
    }).build();

    String xml = exporter.toXml(data);
    var vertex = element(xml, ROOT + "mxCell[@id='node-0']");
    double width = number(geometry(vertex), "width");
    double centerX = width / 2.0;
    var glyphBounds = geometry(element(xml, ROOT + "mxCell[@parent='node-0']"));
    var style = vertex.getAttribute("style");
    double textLeft = styleNumber(style, "spacingLeft");
    double textWidth = width - textLeft - styleNumber(style, "spacingRight");
    assertEquals(160, width);
    assertEquals(centerX - 33, number(glyphBounds, "x"), EPSILON);
    assertEquals(centerX - 7, textLeft, EPSILON);
    assertEquals(40, textWidth, EPSILON);
    assertTrue(beforeWrite.get() > 0);
    assertEquals(beforeWrite.get(), measurerCalls.get());
  }

  @ParameterizedTest
  @EnumSource(TextWrapMode.class)
  void preservesWrappingAndLocalMetricsForSameNodeIdOnEachPage(TextWrapMode mode) throws Exception {
    var sizing = AutoSizeOptions.builder().nodes(
        n -> n.mode(SizeMode.WRAP).wrapMode(mode).maxWidth(70).padding(2).minWidth(1).minHeight(1))
        .measurer((line, style) -> new TextMetrics(10 * line.length(), 14)).build();
    var overview = Diagrams.fluent("Overview").node("repeat", "ABCDEFGH", n -> n.icon(Icons.SERVER))
        .build();
    var detail = Diagrams.fluent("Detail").node("repeat", "AB", n -> n.icon(Icons.DATABASE))
        .build();
    var document = Diagrams.document().page("overview", "Page", overview)
        .page("detail", "Page", detail).build();
    String xml = DrawioExporter.builder().autoSize(sizing).build().documentToXml(document);
    var first = element(xml, "/mxfile/diagram[1]/mxGraphModel/root/mxCell[@id='node-0']");
    var second = element(xml, "/mxfile/diagram[2]/mxGraphModel/root/mxCell[@id='node-0']");
    assertEquals(mode == TextWrapMode.EXPLICIT ? "ABCD\nEFGH" : "ABCDEFGH",
        first.getAttribute("value"));
    assertEquals("AB", second.getAttribute("value"));
    assertEquals(40, textWidth(first), EPSILON);
    assertEquals(20, textWidth(second), EPSILON);
    assertTrue(first.getAttribute("style").contains("whiteSpace=wrap;html=0;"));
  }

  @Test
  void usesCustomFinalBoundsForLongFixedLabelAndReportsInsufficientStrip() throws Exception {
    String label = "A label too long to measure or to fit on one line".repeat(12);
    var fixed = Diagrams.fluent("Graph")
        .node("fixed", label, n -> n.icon(Icons.DATABASE).shape(NodeShape.DIAMOND).size(5, 5))
        .build();
    var sizing = AutoSizeOptions.builder().nodes(n -> n.padding(0)).measurer(UNUSED).build();
    var exporter = DrawioExporter.builder().autoSize(sizing)
        .layout((diagram, options) -> fixedBounds(80, 40)).build();

    String xml = exporter.toXml(fixed);
    var vertex = element(xml, ROOT + "mxCell[@id='node-0']");
    var bounds = geometry(element(xml, ROOT + "mxCell[@parent='node-0']"));
    assertEquals(label, vertex.getAttribute("value"));
    assertTrue(vertex.getAttribute("style").contains("shape=rhombus;"));
    assertEquals("left", styleValue(vertex.getAttribute("style"), "align"));
    assertEquals(20, number(bounds, "x"), EPSILON);
    assertEquals(10, number(bounds, "y"), EPSILON);
    assertEquals(14, textWidth(vertex), EPSILON);

    var document = Diagrams.document().page("narrow", "Page", fixed).build();
    for (double width : List.of(39.0, 52.0)) {
      var narrow = DrawioExporter.builder().autoSize(sizing)
          .layout((diagram, options) -> fixedBounds(width, 40)).build();
      var failure = assertThrows(IllegalArgumentException.class,
          () -> narrow.documentToXml(document));
      assertTrue(failure.getMessage().contains("fixed"), failure.getMessage());
      assertTrue(failure.getMessage().contains("narrow"), failure.getMessage());
    }
  }

  @Test
  void centersIconWhenDiamondStripIsExactlyGlyphWidth() throws Exception {
    var diagram = Diagrams.fluent("Graph")
        .node("fixed", "", n -> n.icon(Icons.SERVER).shape(NodeShape.DIAMOND)).build();
    var exporter = DrawioExporter.builder().layout((diagramData, options) -> fixedBounds(100, 25))
        .build();

    String xml = exporter.toXml(diagram);
    var glyphBounds = geometry(element(xml, ROOT + "mxCell[@parent='node-0']"));
    assertEquals(40, number(glyphBounds, "x"), EPSILON);
    assertEquals(2.5, number(glyphBounds, "y"), EPSILON);
  }

  @Test
  void rejectsLabelWhenDiamondStripFitsOnlyGlyphAndGap() {
    var diagram = Diagrams.fluent("Graph")
        .node("fixed", "Label", n -> n.icon(Icons.SERVER).shape(NodeShape.DIAMOND)).build();
    var exporter = DrawioExporter.builder().layout((diagramData, options) -> fixedBounds(46, 46))
        .build();

    var failure = assertThrows(IllegalArgumentException.class, () -> exporter.toXml(diagram));
    assertTrue(failure.getMessage().contains("fixed"), failure.getMessage());
  }

  @Test
  void placesMeasuredLabelWhenDiamondStripExactlyFitsTheContent() throws Exception {
    var diagram = Diagrams.fluent("Graph")
        .node("measured", "A", n -> n.icon(Icons.SERVER).shape(NodeShape.DIAMOND)).build();
    var sizing = AutoSizeOptions.builder()
        .nodes(n -> n.mode(SizeMode.GROW_ONLY).minWidth(1).minHeight(1).padding(0))
        .measurer((line, style) -> new TextMetrics(4, 20)).build();

    String xml = DrawioExporter.builder().nodeSize(150, 25).autoSize(sizing).build().toXml(diagram);
    var vertex = element(xml, ROOT + "mxCell[@id='node-0']");
    var glyphBounds = geometry(element(xml, ROOT + "mxCell[@parent='node-0']"));
    assertEquals(150, number(geometry(vertex), "width"), EPSILON);
    assertEquals(25, number(geometry(vertex), "height"), EPSILON);
    assertEquals(60, number(glyphBounds, "x"), EPSILON);
    assertEquals(4, textWidth(vertex), EPSILON);
  }

  @Test
  void embedsArtworkInResolvedColorAndPreservesNestedTerminalsAndLink() throws Exception {
    var diagram = Diagrams.fluent("Graph")
        .group("core", "Core",
            g -> g.node("api", "API",
                n -> n.icon(Icons.SERVER).link("https://example.com/api?one=1&two=2#method")
                    .tooltip("Public endpoint")))
        .node("ledger", "", n -> n.shape(NodeShape.ELLIPSE).icon(Icons.DATABASE).size(60, 44))
        .node("payment", "Pay", n -> n.rounded(true).icon(Icons.CREDIT_CARD))
        .edge("api", "ledger", e -> e.label("Read")).edge("ledger", "payment").build();
    for (var exporter : List.of(DrawioExporter.builder().theme(Themes.DARK).build(), DrawioExporter
        .builder().edgeLabels(new EdgeLabelSize(100, 25)).theme(Themes.DARK).build())) {
      String xml = exporter.toXml(diagram);
      var api = element(xml, ROOT + "object[@id='node-1']");
      assertEquals("https://example.com/api?one=1&two=2#method", api.getAttribute("link"));
      assertEquals("Public endpoint", api.getAttribute("tooltip"));
      var apiCell = (Element) api.getElementsByTagName("mxCell").item(0);
      assertEquals("node-0", apiCell.getAttribute("parent"));
      assertEquals("1", styleValue(apiCell.getAttribute("style"), "tooltipCell"));
      var ledger = element(xml, ROOT + "mxCell[@id='node-2']");
      assertTrue(ledger.getAttribute("style").contains("shape=ellipse;"));
      assertFalse(ledger.getAttribute("style").contains("spacing="));
      assertEquals("", ledger.getAttribute("value"));
      for (int i = 1; i <= 3; i++) {
        var glyph = element(xml, ROOT + "mxCell[@parent='node-" + i + "']");
        assertTrue(glyph.getAttribute("id").startsWith("icon-"));
        assertEquals("0", glyph.getAttribute("connectable"));
        assertEquals("0", styleValue(glyph.getAttribute("style"), "pointerEvents"));
        assertEquals("1", styleValue(glyph.getAttribute("style"), "part"));
        var bounds = geometry(glyph);
        assertEquals(20, number(bounds, "width"));
        assertEquals(20, number(bounds, "height"));
        String encoded = styleValue(glyph.getAttribute("style"), "image");
        assertTrue(encoded.startsWith("data:image/svg+xml,"));
        String artwork = new String(
            Base64.getDecoder().decode(encoded.substring(encoded.indexOf(',') + 1)),
            StandardCharsets.UTF_8);
        assertTrue(artwork.contains("#F8FAFC"));
        assertFalse(artwork.contains("href="));
        if (i == 2) {
          assertEquals(20, number(bounds, "x"));
          assertEquals(12, number(bounds, "y"));
        }
      }
      var edge0 = element(xml, ROOT + "mxCell[@id='edge-0']");
      var edge1 = element(xml, ROOT + "mxCell[@id='edge-1']");
      assertEquals("node-1", edge0.getAttribute("source"));
      assertEquals("node-2", edge0.getAttribute("target"));
      assertEquals("node-2", edge1.getAttribute("source"));
      assertEquals("node-3", edge1.getAttribute("target"));
    }
  }

  private LayoutResult fixedBounds(double width, double height) {
    return new LayoutResult(List.of(new PositionedNode("fixed", 0, 0, width, height)), List.of());
  }

  private double textWidth(Element cell) {
    var style = cell.getAttribute("style");
    return number(geometry(cell), "width") - styleNumber(style, "spacingLeft")
        - styleNumber(style, "spacingRight");
  }

  private double styleNumber(String style, String key) {
    return Double.parseDouble(styleValue(style, key));
  }

  private String styleValue(String style, String key) {
    for (String part : style.split(";")) {
      if (part.startsWith(key + "=")) {
        return part.substring(key.length() + 1);
      }
    }
    throw new AssertionError("Missing " + key + " in " + style);
  }

  private double number(Element element, String attribute) {
    return Double.parseDouble(element.getAttribute(attribute));
  }

  private Element geometry(Element cell) {
    return (Element) cell.getElementsByTagName("mxGeometry").item(0);
  }

  private Element element(String xml, String query) throws Exception {
    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(xml)));
    var xpath = XPathFactory.newInstance().newXPath();
    var element = (Element) xpath.evaluate(query, parsed, XPathConstants.NODE);
    assertNotNull(element, query);
    return element;
  }
}
