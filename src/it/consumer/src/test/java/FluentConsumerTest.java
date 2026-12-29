import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.NodeOptions;
import io.github.saqqqner.diagramkiln.NodePresentation;
import io.github.saqqqner.diagramkiln.NodeWithPresentation;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.io.StringReader;
import java.util.List;
import java.util.function.Consumer;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Document;
import org.xml.sax.InputSource;

class FluentConsumerTest {
  @Test
  void keepsLegacyNullCallsUnambiguous() {
    var empty = Diagrams.diagram("Empty").build();
    var node = Diagrams.diagram("Node").node("a", "A", null);
    var label = Diagrams.diagram("Label").node("a", "A").edge("a", "a", null);
    var edge = Diagrams.diagram("Edge").node("a", "A").edge("a", "a", "", null);
    var group = Diagrams.diagram("Group").group("g", empty, null);
    var callback = Diagrams.diagram("Callback").group("g", "G", null, g -> {
    });
    for (var builder : List.of(node, label, edge, group, callback)) {
      assertThrows(IllegalArgumentException.class, builder::build);
    }
    var exporter = DrawioExporter.create();
    assertThrows(IllegalArgumentException.class, () -> exporter.export(null));
    assertThrows(IllegalArgumentException.class, () -> exporter.toXml(null));
    assertThrows(IllegalArgumentException.class, () -> exporter.toDrawioFragment(null));
  }

  @Test
  void exportsEquivalentUndecoratedDiagramsFromBothDsls() {
    var legacy = Diagrams.diagram("Services").group("systems", "Systems", g -> g.node("api", "API"))
        .node("db", "Ledger").edge("api", "db", "Read").build();
    var fluent = Diagrams.fluent("Services").group("systems", "Systems", g -> g.node("api", "API"))
        .node("db", "Ledger").edge("api", "db", e -> e.label("Read")).build();
    var exporter = DrawioExporter.create();
    assertEquals(exporter.toXml(legacy), exporter.toXml(fluent));
  }

  @Test
  void reusesFluentOptionsAndSizedNestedDtoUnderBothThemes() throws Exception {
    String url = "https://example.com/api?detail=payment&lang=en#methods";
    var dto = new Service("dto", "Application API",
        NodePresentation.builder().icon(Icons.SERVER).link(url).tooltip("Application DTO").build(),
        new NodeSize(240, 90));
    var detail = Diagrams.diagram("Details").group("services", "Services",
        g -> g.group("payment", "Payment", nested -> nested.nodes(List.of(dto)))).build();

    Consumer<NodeOptions> toDetails = n -> n.rounded(false).icon(Icons.CREDIT_CARD)
        .linkToPage("details").tooltip("Payment details");
    var overview = Diagrams.fluent("Overview")
        .group("links", "Links", g -> g.bold(true),
            contents -> contents.node("pay", "Pay", toDetails).node("retry", "Retry", toDetails))
        .edge("pay", "retry", e -> e.label("Retry payment").dashed(true)).build();
    var doc = Diagrams.document().page("overview", "Overview", overview)
        .page("details", "Payment details", detail).build();

    var lightExporter = DrawioExporter.builder().theme(Themes.DEFAULT).autoSize().build();
    var darkExporter = DrawioExporter.builder().theme(Themes.DARK).autoSize().build();
    var light = lightExporter.exportDocument(doc);
    var dark = darkExporter.exportDocument(doc);
    assertEquals(light, lightExporter.exportDocument(doc));
    assertTrue(light.drawioFragment().startsWith("#R"));
    assertTrue(dark.drawioFragment().startsWith("#R"));

    var lightXml = parse(light.xml());
    var darkXml = parse(dark.xml());
    String root = "/mxfile/diagram[@id='overview']/mxGraphModel/root/";
    String detailRoot = "/mxfile/diagram[@id='details']/mxGraphModel/root/";
    String linkedDto = detailRoot + "object[@label='Application API']";
    for (var xml : List.of(lightXml, darkXml)) {
      for (String label : List.of("Pay", "Retry")) {
        String link = root + "object[@label='" + label + "']";
        assertEquals("data:page/id,details", attribute(xml, link + "/@link"));
        assertEquals("Payment details", attribute(xml, link + "/@tooltip"));
        assertTrue(attribute(xml, link + "/mxCell/@style").contains("rounded=0;"));
      }
      assertTrue(attribute(xml, root + "mxCell[@value='Links']/@style").contains("fontStyle=1;"));
      assertTrue(
          attribute(xml, root + "mxCell[@value='Retry payment']/@style").contains("dashed=1;"));
      assertEquals(url, attribute(xml, linkedDto + "/@link"));
      assertEquals("Application DTO", attribute(xml, linkedDto + "/@tooltip"));
      String groupId = attribute(xml, detailRoot + "mxCell[@value='Payment']/@id");
      assertEquals(groupId, attribute(xml, linkedDto + "/mxCell/@parent"));
      assertEquals("240.0", attribute(xml, linkedDto + "/mxCell/mxGeometry/@width"));
      assertEquals("90.0", attribute(xml, linkedDto + "/mxCell/mxGeometry/@height"));
    }
    assertTrue(attribute(lightXml, linkedDto + "/mxCell/@style")
        .contains("fontColor=" + Themes.DEFAULT.node().fontColor() + ";"));
    assertTrue(attribute(darkXml, linkedDto + "/mxCell/@style")
        .contains("fontColor=" + Themes.DARK.node().fontColor() + ";"));
    String glyph = detailRoot + "mxCell[@parent=" + linkedDto + "/@id]/@style";
    String lightGlyph = attribute(lightXml, glyph);
    String darkGlyph = attribute(darkXml, glyph);
    assertTrue(lightGlyph.contains("image=data:image/svg+xml,"));
    assertTrue(darkGlyph.contains("image=data:image/svg+xml,"));
    assertNotEquals(lightGlyph, darkGlyph);
  }

  private static Document parse(String xml) throws Exception {
    return DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(xml)));
  }

  private static String attribute(Document xml, String query) throws Exception {
    return XPathFactory.newInstance().newXPath().evaluate(query, xml);
  }

  private record Service(String id, String label, NodePresentation presentation,
      NodeSize size) implements NodeWithPresentation, SizedDiagramNode {
  }
}
