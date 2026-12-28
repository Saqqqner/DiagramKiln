package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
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
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class ThemedDocumentTest {
  @Test
  void themedPages() throws Exception {
    var square = NodeStyle.builder().rounded(false).buildOverrides();
    var decision = NodeStyle.builder().shape(NodeShape.DIAMOND).bold(true).buildOverrides();
    var retry = EdgeStyle.builder().dashed(true).buildOverrides();
    var overview = Diagrams.diagram("Order overview").nodeWithOverrides("start", "New", square)
        .node("done", "Shipped", 160, 60).edge("start", "done", "Dispatch").build();
    var orders = Diagrams.diagram("Order workflow")
        .group("payments", "Payments",
            group -> group.group("intake", "Intake",
                nested -> nested.nodeWithOverrides("start", "New", square)))
        .nodeWithOverrides("check", "Paid?", decision).edge("start", "check", "Check payment")
        .edgeWithOverrides("check", "start", "Retry", retry).build();
    var document = Diagrams.document().page("overview", "Overview", overview)
        .page("orders", "注文 & 支払い", orders).build();
    var engine = new CountingEngine();
    var sizing = AutoSizeOptions.builder()
        .nodes(n -> n.mode(SizeMode.FIT_CONTENT).minWidth(1).minHeight(1).padding(0))
        .groupHeaders(g -> g.padding(0))
        .edgeLabels(e -> e.mode(SizeMode.FIT_CONTENT).minWidth(1).minHeight(1).padding(0))
        .measurer(
            (line, style) -> new TextMetrics(line.length() * style.fontSize(), style.fontSize()))
        .build();
    var builder = DrawioExporter.builder().layout(engine).autoSize(sizing);
    var modern = themeWithMetrics(Themes.MODERN, 14, 12, 42);
    var pastel = themeWithMetrics(Themes.PASTEL, 20, 16, 54);
    var firstExporter = builder.theme(modern).build();

    var first = firstExporter.exportDocument(document);
    var second = builder.theme(pastel).build().exportDocument(document);

    assertEquals(4, engine.calls);
    assertNotEquals(first.xml(), second.xml());
    assertDocument(first, modern);
    assertDocument(second, pastel);
    assertEquals(first, firstExporter.exportDocument(document));
  }

  private DiagramTheme themeWithMetrics(DiagramTheme base, int nodeFont, int edgeFont,
      int headerHeight) {
    return DiagramTheme.builder()
        .node(NodeStyle.builder().fontSize(nodeFont).buildOverrides().applyTo(base.node()))
        .group(
            GroupStyle.builder().headerHeight(headerHeight).buildOverrides().applyTo(base.group()))
        .edge(EdgeStyle.builder().fontSize(edgeFont).buildOverrides().applyTo(base.edge())).build();
  }

  private void assertDocument(DrawioExport result, DiagramTheme theme) throws Exception {
    assertEquals(result.xml(), decodeFragment(result.drawioFragment()));
    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(result.xml())));
    var tabs = parsed.getElementsByTagName("diagram");
    assertEquals(2, tabs.getLength());
    var overview = (Element) tabs.item(0);
    var orders = (Element) tabs.item(1);
    assertEquals("overview", overview.getAttribute("id"));
    assertEquals("Overview", overview.getAttribute("name"));
    assertEquals("orders", orders.getAttribute("id"));
    assertEquals("注文 & 支払い", orders.getAttribute("name"));
    assertStart(cell(overview, "node-0"), "1", theme.node());
    assertDimensions(cell(overview, "node-1"), 160, 60);
    assertEdge(overview, "edge-0", "node-0", "node-1", "Dispatch", theme.edge());

    var outer = cell(orders, "node-0");
    var inner = cell(orders, "node-1");
    assertEquals("Payments", outer.getAttribute("value"));
    assertEquals("Intake", inner.getAttribute("value"));
    assertEquals("node-0", inner.getAttribute("parent"));
    for (var group : new Element[]
    {outer, inner
    }) {
      assertStyle(group, "startSize", theme.group().headerHeight());
      assertStyle(group, "fillColor", theme.group().fillColor());
    }
    assertStart(cell(orders, "node-2"), "node-1", theme.node());
    var check = cell(orders, "node-3");
    assertEquals("Paid?", check.getAttribute("value"));
    assertStyle(check, "shape", "rhombus");
    assertStyle(check, "fontStyle", 1);
    assertStyle(check, "fillColor", theme.node().fillColor());
    assertEdge(orders, "edge-0", "node-2", "node-3", "Check payment", theme.edge());
    assertEdge(orders, "edge-1", "node-3", "node-2", "Retry", theme.edge());
    assertStyle(cell(orders, "edge-1"), "dashed", 1);
  }

  private void assertStart(Element start, String parent, NodeStyle style) {
    assertEquals("New", start.getAttribute("value"));
    assertEquals(parent, start.getAttribute("parent"));
    assertStyle(start, "rounded", 0);
    assertStyle(start, "fillColor", style.fillColor());
    assertStyle(start, "fontSize", style.fontSize());
    assertDimensions(start, 3 * style.fontSize(), style.fontSize());
  }

  private void assertEdge(Element tab, String id, String source, String target, String label,
      EdgeStyle style) {
    var edge = cell(tab, id);
    assertEquals("1", edge.getAttribute("parent"));
    assertEquals(source, edge.getAttribute("source"));
    assertEquals(target, edge.getAttribute("target"));
    assertEquals(label, edge.getAttribute("value"));
    assertStyle(edge, "fontSize", style.fontSize());
    assertStyle(edge, "strokeColor", style.strokeColor());
    assertDimensions(edge, label.length() * style.fontSize(), style.fontSize());
    assertTrue(edge.getAttribute("style").contains("exitX="));
    assertTrue(edge.getAttribute("style").contains("exitY="));
    assertTrue(edge.getAttribute("style").contains("entryX="));
    assertTrue(edge.getAttribute("style").contains("entryY="));
  }

  private void assertStyle(Element cell, String key, Object value) {
    var style = cell.getAttribute("style");
    assertTrue(style.contains(key + "=" + value + ";"), style);
  }

  private void assertDimensions(Element cell, double width, double height) {
    var geometry = (Element) cell.getElementsByTagName("mxGeometry").item(0);
    assertEquals(width, Double.parseDouble(geometry.getAttribute("width")));
    assertEquals(height, Double.parseDouble(geometry.getAttribute("height")));
  }

  private Element cell(Element tab, String id) {
    var cells = tab.getElementsByTagName("mxCell");
    for (int i = 0; i < cells.getLength(); i++) {
      var cell = (Element) cells.item(i);
      if (id.equals(cell.getAttribute("id")))
        return cell;
    }
    throw new AssertionError("Missing cell " + id + " on tab " + tab.getAttribute("id"));
  }

  private String decodeFragment(String fragment) throws Exception {
    assertTrue(fragment.startsWith("#R"));
    assertFalse(fragment.contains("+"));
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

  private static final class CountingEngine implements LayoutEngine {
    private final ElkLayout delegate = new ElkLayout();
    private int calls;

    @Override
    public LayoutResult layout(DiagramData diagram, LayoutOptions options) {
      throw new AssertionError("Expected labeled layout for every page");
    }

    @Override
    public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
        EdgeLabelSize fallback) {
      calls++;
      return delegate.layoutWithEdgeLabels(diagram, options, fallback);
    }
  }
}
