package io.github.saqqqner.diagramkiln;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.Inflater;
import java.util.zip.InflaterInputStream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class InteractiveCellTest {
  @Test
  void standalonePageLinkFailsBeforeLayout() {
    var linked = Diagrams.fluent("Source").node("origin", "Start", n -> n.linkToPage("destination"))
        .build();
    var calls = new AtomicInteger();
    var exporter = DrawioExporter.builder().layout((diagram, options) -> {
      calls.incrementAndGet();
      return new LayoutResult(List.of(new PositionedNode("origin", 0, 0, 160, 60)), List.of());
    }).build();

    var failure = assertThrows(IllegalArgumentException.class, () -> exporter.toXml(linked));
    assertTrue(failure.getMessage().contains("origin"), failure.getMessage());
    assertTrue(failure.getMessage().contains("destination"), failure.getMessage());
    assertEquals(0, calls.get());
  }

  @Test
  void forwardCyclesAndSelfLinksSurviveTabReorderingAndRenaming() throws Exception {
    var first = Diagrams.fluent("First").node("forward", "Forward", n -> n.linkToPage("b"))
        .node("self", "Same page", n -> n.linkToPage("a")).build();
    var second = Diagrams.fluent("Second").node("return", "Return", n -> n.linkToPage("a")).build();
    var duplicateTitles = Diagrams.document().page("a", "Page", first).page("b", "Page", second)
        .build();
    var reordered = Diagrams.document().page("b", "Renamed second", second)
        .page("a", "Renamed first", first).build();
    var exporter = DrawioExporter.create();

    for (var document : List.of(duplicateTitles, reordered)) {
      String xml = exporter.documentToXml(document);
      assertEquals("data:page/id,b", wrapper(xml, "a", "node-0").getAttribute("link"));
      assertEquals("data:page/id,a", wrapper(xml, "a", "node-1").getAttribute("link"));
      assertEquals("data:page/id,a", wrapper(xml, "b", "node-0").getAttribute("link"));
    }
  }

  @Test
  void rejectsCaseMismatchedTargetInNestedGroupWithContext() {
    var linked = Diagrams.fluent("Source").group("outer", "Outer", g -> g.group("inner", "Inner",
        h -> h.node("origin", "Nested start", n -> n.linkToPage("DETAIL")))).build();
    var builder = Diagrams.document().page("overview", "Page", linked).page("detail", "Page",
        Diagrams.fluent("Detail").build());

    var failure = assertThrows(IllegalArgumentException.class, builder::build);
    assertTrue(failure.getMessage().contains("overview"), failure.getMessage());
    assertTrue(failure.getMessage().contains("origin"), failure.getMessage());
    assertTrue(failure.getMessage().contains("DETAIL"), failure.getMessage());
  }

  @ParameterizedTest
  @ValueSource(strings =
  {"a,b", "a%b", "a#b", " leading", "trailing ", "支払い🚀"
  })
  void keepsExactPageIdInNativeLink(String target) throws Exception {
    var linked = Diagrams.fluent("Source").node("origin", "Start", n -> n.linkToPage(target))
        .build();
    var document = Diagrams.document().page("a", "Same title", linked)
        .page(target, "Same title", Diagrams.fluent("Target").build()).build();

    var export = DrawioExporter.create().exportDocument(document);
    assertEquals("data:page/id," + target,
        wrapper(export.xml(), "a", "node-0").getAttribute("link"));
    assertEquals(target, element(export.xml(), "/mxfile/diagram[2]").getAttribute("id"));
    assertEquals(export.xml(), decode(export.drawioFragment()));
  }

  @ParameterizedTest
  @ValueSource(strings =
  {"detail\ttab", "detail\rreturn", "detail\nline"
  })
  void rejectsLinkToPageIdsTheEditorStripsDuringNavigation(String target) throws Exception {
    var empty = Diagrams.fluent("Target").build();
    var linked = Diagrams.fluent("Source").node("origin", "Start", n -> n.linkToPage(target))
        .build();
    var unlinked = Diagrams.document().page(target, "Page", empty).build();
    assertEquals(target, element(DrawioExporter.create().documentToXml(unlinked), "/mxfile/diagram")
        .getAttribute("id"));

    var builder = Diagrams.document().page("overview", "Page", linked).page(target, "Page", empty);
    var failure = assertThrows(IllegalArgumentException.class, builder::build);
    assertTrue(failure.getMessage().contains("overview"), failure.getMessage());
    assertTrue(failure.getMessage().contains("origin"), failure.getMessage());
    assertTrue(failure.getMessage().contains(target), failure.getMessage());
    assertTrue(failure.getMessage().contains("draw.io"), failure.getMessage());
  }

  @Test
  void preservesNestedGeometryAndEdgeReferencesForInteractiveCells() throws Exception {
    var url = "https://example.com/支払い?q=x%20y&next=%25#part";
    var label = "入 <b>API</b> &lt;";
    var hint = "<b>API</b> & \"quotes\" 'one' &lt;\r\n日本語\r第三\n🚀";
    var diagram = Diagrams.fluent("Graph")
        .group("group", "Group", g -> g.node("api", label, n -> n.link(url).tooltip(hint)))
        .node("target", "Target", n -> n.tooltip("Hint only")).node("plain", "Plain")
        .edge("api", "target", e -> e.label("Cross-group")).build();
    var labeledExporter = DrawioExporter.builder().edgeLabels(new EdgeLabelSize(100, 25)).build();
    for (var exporter : List.of(DrawioExporter.create(), labeledExporter)) {
      var export = exporter.export(diagram);
      String xml = export.xml();
      assertEquals(xml, decode(export.drawioFragment()));
      var api = wrapper(xml, "page-1", "node-1");
      assertEquals(label, api.getAttribute("label"));
      assertEquals(url, api.getAttribute("link"));
      assertEquals(
          "&lt;b&gt;API&lt;/b&gt; &amp; &quot;quotes&quot; &#39;one&#39; &amp;lt;<br>日本語<br>第三<br>🚀",
          api.getAttribute("tooltip"));
      var cells = api.getElementsByTagName("mxCell");
      assertEquals(1, cells.getLength());
      var vertex = (Element) cells.item(0);
      assertEquals(api, vertex.getParentNode());
      assertEquals("1", vertex.getAttribute("vertex"));
      assertEquals("node-0", vertex.getAttribute("parent"));
      assertFalse(vertex.hasAttribute("id"));
      assertFalse(vertex.hasAttribute("value"));
      assertTrue(vertex.getAttribute("style").contains("html=0;"));
      var geometry = (Element) vertex.getElementsByTagName("mxGeometry").item(0);
      assertEquals("geometry", geometry.getAttribute("as"));
      assertEquals("160.0", geometry.getAttribute("width"));
      var rootPath = "/mxfile/diagram/mxGraphModel/root/";
      var cross = element(xml, rootPath + "mxCell[@id='edge-0']");
      assertEquals("1", cross.getAttribute("parent"));
      assertEquals("node-1", cross.getAttribute("source"));
      assertEquals("node-2", cross.getAttribute("target"));
      var hinted = wrapper(xml, "page-1", "node-2");
      assertEquals("Hint only", hinted.getAttribute("tooltip"));
      assertFalse(hinted.hasAttribute("link"));
      assertEquals("Plain", element(xml, rootPath + "mxCell[@id='node-3']").getAttribute("value"));
    }
  }

  private Element wrapper(String xml, String page, String id) throws Exception {
    return element(xml,
        "/mxfile/diagram[@id='" + page + "']/mxGraphModel/root/object[@id='" + id + "']");
  }

  private Element element(String xml, String query) throws Exception {
    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(xml)));
    var xpath = XPathFactory.newInstance().newXPath();
    var element = (Element) xpath.evaluate(query, parsed, XPathConstants.NODE);
    assertNotNull(element, query);
    return element;
  }

  private String decode(String fragment) throws Exception {
    assertTrue(fragment.startsWith("#R"));
    var compressed = Base64.getDecoder()
        .decode(URLDecoder.decode(fragment.substring(2), StandardCharsets.UTF_8));
    var inflater = new Inflater(true);
    try (var bytes = new InflaterInputStream(new ByteArrayInputStream(compressed), inflater)) {
      return URLDecoder.decode(new String(bytes.readAllBytes(), StandardCharsets.US_ASCII),
          StandardCharsets.UTF_8);
    }
    finally {
      inflater.end();
    }
  }
}
