package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LabeledLayoutResult;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.layout.LayoutEngine;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.Inflater;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentFragmentTest {
  @Test
  void pairedUnicodeEncodesAllTabsWithOneLayoutPerPage() throws Exception {
    var first = Diagrams.diagram("First").node("a", "Статус + & 🚀").build();
    var second = Diagrams.diagram("Second").node("a", "Данные + & 😀").build();
    var document = Diagrams.document().page("first", "Обзор + & 🚀", first)
        .page("second", "Оплата + & 😀", second).build();
    var calls = new AtomicInteger();
    var exporter = DrawioExporter.builder().layout((data, options) -> {
      int offset = calls.incrementAndGet() * 20;
      return new LayoutResult(List.of(new PositionedNode("a", offset, 0, 160, 60)), List.of());
    }).build();

    var result = exporter.exportDocument(document);
    assertEquals(2, calls.get());
    String fragment = result.drawioFragment();
    String decoded = decode(fragment);
    assertArrayEquals(result.xml().getBytes(StandardCharsets.UTF_8),
        decoded.getBytes(StandardCharsets.UTF_8));
    assertEquals(fragment, result.drawioFragment());
    assertEquals(decoded, result.xml());
    assertEquals(2, calls.get());

    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(decoded)));
    var tabs = parsed.getElementsByTagName("diagram");
    assertEquals(2, tabs.getLength());
    var firstTab = (Element) tabs.item(0);
    var secondTab = (Element) tabs.item(1);
    assertEquals("Обзор + & 🚀", firstTab.getAttribute("name"));
    assertEquals("Оплата + & 😀", secondTab.getAttribute("name"));
    var xpath = XPathFactory.newInstance().newXPath();
    String vertexLabel = "mxGraphModel/root/mxCell[@vertex='1']/@value";
    assertEquals("Статус + & 🚀", xpath.evaluate(vertexLabel, firstTab));
    assertEquals("Данные + & 😀", xpath.evaluate(vertexLabel, secondTab));
  }

  @Test
  void standaloneFragmentRoundTripsLabeledPages() throws Exception {
    var graph = Diagrams.diagram("Graph").group("g", "Group", g -> g.node("a", "A")).node("b", "B")
        .edge("a", "b", "Cross-group + edge").build();
    var document = Diagrams.document().page("one", "First", graph).page("two", "Second", graph)
        .build();
    var labelCalls = new AtomicInteger();
    var exporter = DrawioExporter.builder().layout(new LayoutEngine() {
      private final ElkLayout delegate = new ElkLayout();

      @Override
      public LayoutResult layout(DiagramData diagram, LayoutOptions options) {
        throw new AssertionError("Expected label-aware layout");
      }

      @Override
      public LabeledLayoutResult layoutWithEdgeLabels(DiagramData diagram, LayoutOptions options,
          EdgeLabelSize fallback) {
        labelCalls.incrementAndGet();
        return delegate.layoutWithEdgeLabels(diagram, options, fallback);
      }
    }).edgeLabels(new EdgeLabelSize(100, 25)).build();

    String fragment = exporter.documentToDrawioFragment(document);
    assertEquals(2, labelCalls.get());
    assertEquals(exporter.documentToXml(document), decode(fragment));
    assertEquals(4, labelCalls.get());
  }

  @Test
  void reexportUsesCapturedDataAfterApplicationDtoChanges() throws Exception {
    var nodes = new ArrayList<DiagramNode>(List.of(new DefaultNode("a", "Captured")));
    var input = new ApplicationDiagram("Application graph", nodes, List.of());
    var document = Diagrams.document().page("dto", "Application", input).build();
    var exporter = DrawioExporter.create();
    var before = exporter.exportDocument(document);

    nodes.set(0, new DefaultNode("a", "Changed"));
    var after = exporter.exportDocument(document);

    assertEquals(before, after);
    assertTrue(decode(after.drawioFragment()).contains("value=\"Captured\""));
  }

  @Test
  void rejectsNullDocumentsAndKeepsLegacyNullCallsUnambiguous() {
    var exporter = DrawioExporter.create();
    assertThrows(IllegalArgumentException.class, () -> exporter.documentToDrawioFragment(null));
    assertThrows(IllegalArgumentException.class, () -> exporter.exportDocument(null));
    assertThrows(IllegalArgumentException.class, () -> exporter.toXml(null));
    assertThrows(IllegalArgumentException.class, () -> exporter.toDrawioFragment(null));
    assertThrows(IllegalArgumentException.class, () -> exporter.export(null));
  }

  private String decode(String fragment) throws Exception {
    assertTrue(fragment.startsWith("#R"));
    assertFalse(fragment.contains("+"));
    assertFalse(fragment.contains("/"));
    byte[] compressed = Base64.getDecoder()
        .decode(URLDecoder.decode(fragment.substring(2), StandardCharsets.UTF_8));
    var inflater = new Inflater(true);
    try {
      inflater.setInput(compressed);
      var output = new ByteArrayOutputStream();
      var buffer = new byte[257];
      while (!inflater.finished()) {
        int count = inflater.inflate(buffer);
        assertTrue(count > 0 || inflater.finished(), "Incomplete raw DEFLATE stream");
        output.write(buffer, 0, count);
      }
      assertEquals(0, inflater.getRemaining());
      String encodedXml = output.toString(StandardCharsets.US_ASCII);
      assertTrue(encodedXml.startsWith("%3C"), "XML must be URI-encoded before compression");
      return URLDecoder.decode(encodedXml.replace("+", "%2B"), StandardCharsets.UTF_8);
    }
    finally {
      inflater.end();
    }
  }

  private record ApplicationDiagram(String sectionName, List<DiagramNode> nodes,
      List<DiagramEdge> edges) implements DiagramData {
  }
}
