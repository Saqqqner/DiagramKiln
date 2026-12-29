package io.github.saqqqner.diagramkiln;

import static io.github.saqqqner.diagramkiln.DocumentFragmentTest.decode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.io.StringReader;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

class InteractiveDocumentTest {
  @Test
  void roundTripAndReuse() throws Exception {
    String url = "https://example.com/api?q=diagram%20kiln&from=overview#authentication";
    var overview = Diagrams.fluent("Overview")
        .node("api", "API Gateway",
            n -> n.shape(NodeShape.RECTANGLE).fillColor("#DBEAFE").rounded(true).icon(Icons.SERVER)
                .link(url).tooltip("<b>API</b> & \"quotes\"\n支払い"))
        .group("core", "Processing", g -> g.bold(true), contents -> contents.group("services",
            "Services",
            services -> services.node("pay", "Payment",
                n -> n.icon(Icons.CREDIT_CARD).linkToPage("payments").tooltip("Payment details"))))
        .edge("api", "pay", e -> e.label("Submit").dashed(true)).build();
    var detail = Diagrams.fluent("Payments").node("db", "Ledger", n -> n.icon(Icons.DATABASE))
        .build();
    var document = Diagrams.document().page("overview", "Overview", overview)
        .page("payments", "Payment details", detail).build();
    var exporter = DrawioExporter.builder().theme(Themes.MODERN).autoSize().build();

    var result = exporter.exportDocument(document);

    assertEquals(result.xml(), decode(result.drawioFragment()));
    assertEquals(result.xml(), exporter.exportDocument(document).xml());
    var parsed = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(result.xml())));
    assertEquals(2, parsed.getElementsByTagName("diagram").getLength());

    var xpath = XPathFactory.newInstance().newXPath();
    String root = "/mxfile/diagram[@id='overview']/mxGraphModel/root/";
    String gateway = root + "object[@label='API Gateway']";
    String payment = root + "object[@label='Payment']";
    String submit = root + "mxCell[@value='Submit']";
    assertEquals(url, xpath.evaluate(gateway + "/@link", parsed));
    assertEquals("&lt;b&gt;API&lt;/b&gt; &amp; &quot;quotes&quot;<br>支払い",
        xpath.evaluate(gateway + "/@tooltip", parsed));
    assertEquals("data:page/id,payments", xpath.evaluate(payment + "/@link", parsed));
    assertEquals(xpath.evaluate(root + "mxCell[@value='Services']/@id", parsed),
        xpath.evaluate(payment + "/mxCell/@parent", parsed));
    assertEquals(xpath.evaluate(gateway + "/@id", parsed),
        xpath.evaluate(submit + "/@source", parsed));
    assertEquals(xpath.evaluate(payment + "/@id", parsed),
        xpath.evaluate(submit + "/@target", parsed));
    assertTrue(xpath.evaluate(submit + "/@style", parsed).contains("dashed=1;"));
    assertEquals("Ledger", xpath.evaluate(
        "/mxfile/diagram[@id='payments']/mxGraphModel/root/mxCell[@vertex='1'][1]/@value", parsed));
  }
}
