import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.EdgeWithPorts;
import io.github.saqqqner.diagramkiln.NodeWithPorts;
import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.config.Port;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.LayoutResult;
import io.github.saqqqner.diagramkiln.dto.Point;
import io.github.saqqqner.diagramkiln.dto.PositionedNode;
import io.github.saqqqner.diagramkiln.dto.RoutedEdge;
import io.github.saqqqner.diagramkiln.layout.PortResolver;
import java.io.StringReader;
import java.util.List;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.xpath.XPathFactory;
import org.junit.jupiter.api.Test;
import org.xml.sax.InputSource;

class PortConsumerTest {
  @Test
  void resolvesDtoAndFluentAnchorsInCustomLayout() throws Exception {
    var dto = new DefaultDiagram("DTO",
        List.of(
            new Service("api", "API",
                List.of(Port.on("out", Side.RIGHT), Port.on("spare", Side.RIGHT))),
            new DefaultNode("db", "Ledger")),
        List.of(new Connection("api", "db", Anchor.named("out"), Anchor.auto())));
    var fluent = Diagrams.fluent("Fluent").node("api", "API")
        .node("db", "Ledger", n -> n.port("input", 0, 0.8))
        .edge("api", "db", e -> e.from(1, 0.25).toPort("input")).build();
    var document = Diagrams.document().page("dto", "DTO", dto).page("fluent", "Fluent", fluent)
        .build();
    var exporter = DrawioExporter.builder().layout((data, options) -> {
      var source = new PositionedNode("api", 10, 20, 100, 60);
      var target = new PositionedNode("db", 150, 20, 120, 80);
      var edge = (EdgeWithPorts) data.edges().get(0);
      Point start = PortResolver.resolve(source, data.nodes().get(0), edge.sourceAnchor());
      Point end = edge.targetAnchor().kind() == Anchor.Kind.AUTO
          ? new Point(150, 60)
          : PortResolver.resolve(target, data.nodes().get(1), edge.targetAnchor());
      return new LayoutResult(List.of(source, target),
          List.of(new RoutedEdge(0, List.of(start, end))));
    }).build();

    var result = exporter.exportDocument(document);

    var xml = DocumentBuilderFactory.newInstance().newDocumentBuilder()
        .parse(new InputSource(new StringReader(result.xml())));
    var xpath = XPathFactory.newInstance().newXPath();
    assertEquals(2, xml.getElementsByTagName("diagram").getLength());
    String dtoStyle = xpath.evaluate("/mxfile/diagram[@id='dto']//mxCell[@edge='1']/@style", xml);
    assertTrue(dtoStyle.contains("exitX=1.0;"));
    assertTrue(dtoStyle.contains("exitY=0.3333333333333333;"));
    assertTrue(dtoStyle.contains("entryX=0.0;"));
    assertTrue(dtoStyle.contains("entryY=0.5;"));
    String fluentStyle = xpath.evaluate("/mxfile/diagram[@id='fluent']//mxCell[@edge='1']/@style",
        xml);
    assertTrue(fluentStyle.contains("exitX=1.0;"));
    assertTrue(fluentStyle.contains("exitY=0.25;"));
    assertTrue(fluentStyle.contains("entryX=0.0;"));
    assertTrue(fluentStyle.contains("entryY=0.8;"));
  }

  private record Service(String id, String label, List<Port> ports) implements NodeWithPorts {
  }

  private record Connection(String sourceId, String targetId, Anchor sourceAnchor,
      Anchor targetAnchor) implements EdgeWithPorts {
  }
}
