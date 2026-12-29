package io.github.saqqqner.diagramkiln;

import static io.github.saqqqner.diagramkiln.DocumentFragmentTest.decode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.io.StringReader;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.w3c.dom.Element;
import org.xml.sax.InputSource;

class PortDocumentTest {
  @Test
  void decoratedTerminals() throws Exception {
    var overview = Diagrams.fluent("Services")
        .group("network", "Network",
            g -> g.node("gateway", "API Gateway",
                n -> n.icon(Icons.SERVER).linkToPage("detail").tooltip("Gateway <hint> & details")
                    .size(180, 72).port("service", Side.RIGHT).port("unused", Side.RIGHT)))
        .node("backend", "Backend")
        .edge("gateway", "backend", e -> e.label("Send").fromPort("service")).build();
    var detail = Diagrams.fluent("Detail")
        .group("network", "Detail network",
            g -> g.node("gateway", "Debug Gateway", n -> n.icon(Icons.SERVER).linkToPage("overview")
                .tooltip("Return to services").fillColor(Themes.DARK.node().fillColor())
                .fontColor(Themes.DARK.node().fontColor()).size(260, 100).port("service", 0, 0.75)))
        .node("backend", "Debug client")
        .edge("backend", "gateway", e -> e.label("Inspect").toPort("service")).build();
    var document = Diagrams.document().page("overview", "Services 🚀", overview)
        .page("detail", "Details 詳細", detail).build();

    var result = DrawioExporter.builder().theme(Themes.MODERN).autoSize().build()
        .exportDocument(document);

    assertEquals(result.xml(), decode(result.drawioFragment()));
    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(result.xml())));
    var tabs = parsed.getElementsByTagName("diagram");
    assertEquals(2, tabs.getLength());
    var first = (Element) tabs.item(0);
    var second = (Element) tabs.item(1);
    assertEquals("Services 🚀", first.getAttribute("name"));
    assertEquals("Details 詳細", second.getAttribute("name"));

    var xpath = XPathFactory.newInstance().newXPath();
    String root = "mxGraphModel/root/";
    var wrapper = element(xpath, root + "object[@label='API Gateway']", first);
    var edge = element(xpath, root + "mxCell[@value='Send' and @edge='1']", first);
    assertEquals(wrapper.getAttribute("id"), edge.getAttribute("source"));
    assertEquals("data:page/id,detail", wrapper.getAttribute("link"));
    assertEquals("Gateway &lt;hint&gt; &amp; details", wrapper.getAttribute("tooltip"));
    assertEquals("180.0", xpath.evaluate("mxCell/mxGeometry/@width", wrapper));
    assertEquals("72.0", xpath.evaluate("mxCell/mxGeometry/@height", wrapper));
    assertTrue(xpath.evaluate("mxCell/@style", wrapper).contains("fillColor=#EFF6FF;"));
    assertEquals(xpath.evaluate(root + "mxCell[@value='Network']/@id", first),
        xpath.evaluate("mxCell/@parent", wrapper));
    assertTrue(
        xpath.evaluate(root + "mxCell[@parent='" + wrapper.getAttribute("id") + "']/@style", first)
            .contains("image=data:image/svg+xml,"));
    assertEquals(1, styleNumber(edge, "exitX"));
    assertEquals(1.0 / 3, styleNumber(edge, "exitY"), 0.00001);
    assertEquals(0, styleNumber(edge, "exitPerimeter"));

    var secondWrapper = element(xpath, root + "object[@label='Debug Gateway']", second);
    var secondEdge = element(xpath, root + "mxCell[@value='Inspect' and @edge='1']", second);
    assertEquals(wrapper.getAttribute("id"), secondWrapper.getAttribute("id"));
    assertEquals(secondWrapper.getAttribute("id"), secondEdge.getAttribute("target"));
    assertEquals("data:page/id,overview", secondWrapper.getAttribute("link"));
    assertEquals("260.0", xpath.evaluate("mxCell/mxGeometry/@width", secondWrapper));
    assertEquals("100.0", xpath.evaluate("mxCell/mxGeometry/@height", secondWrapper));
    assertTrue(xpath.evaluate("mxCell/@style", secondWrapper).contains("fillColor=#1E293B;"));
    assertEquals(0, styleNumber(secondEdge, "entryX"));
    assertEquals(0.75, styleNumber(secondEdge, "entryY"));
    assertEquals(0, styleNumber(secondEdge, "entryPerimeter"));
  }

  private static Element element(XPath xpath, String query, Element tab) throws Exception {
    return (Element) xpath.evaluate(query, tab, XPathConstants.NODE);
  }

  private static double styleNumber(Element cell, String key) {
    String prefix = key + "=";
    for (String term : cell.getAttribute("style").split(";")) {
      if (term.startsWith(prefix))
        return Double.parseDouble(term.substring(prefix.length()));
    }
    throw new AssertionError("Missing style property " + key);
  }
}
