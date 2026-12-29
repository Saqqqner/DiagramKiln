import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.config.Side;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Exports a service network with a shared port on a nested, linked gateway. */
public final class PortDiagram {
  public static void main(String[] args) throws Exception {
    var network = Diagrams.fluent("Service network").node("client", "Client")
        .group("edge", "Edge services",
            edge -> edge.group("ingress", "Ingress",
                ingress -> ingress.node("gateway", "API Gateway",
                    n -> n.icon(Icons.SERVER).linkToPage("diagnostics")
                        .tooltip("Open diagnostics for the gateway.\nRequests share one port.")
                        .size(180, 72).port("requests", Side.RIGHT).port("health", Side.RIGHT))))
        .node("orders", "Orders", n -> n.port("input", Side.LEFT))
        .node("inventory", "Inventory", n -> n.port("input", Side.LEFT))
        .edge("client", "gateway", e -> e.label("Submit").to(0, 0.75))
        .edge("gateway", "orders", e -> e.label("Send order").fromPort("requests").toPort("input"))
        .edge("gateway", "inventory",
            e -> e.label("Check stock").fromPort("requests").toPort("input"))
        .build();
    var diagnostics = Diagrams.fluent("Gateway diagnostics").node("probe", "Health probe")
        .node("gateway", "Diagnostics Gateway",
            n -> n.icon(Icons.SERVER).linkToPage("network").tooltip("Return to the service network")
                .size(260, 100).fillColor("#FCE7F3").port("requests", 0, 0.75))
        .edge("probe", "gateway", e -> e.label("Check status").toPort("requests")).build();
    var document = Diagrams.document().page("network", "Service network", network)
        .page("diagnostics", "Gateway diagnostics", diagnostics).build();
    var result = DrawioExporter.builder().theme(Themes.MODERN).autoSize().build()
        .exportDocument(document);

    var output = Path.of(args[0]);
    Files.createDirectories(output.toAbsolutePath().getParent());
    Files.writeString(output, result.xml(), StandardCharsets.UTF_8);
    Files.writeString(Path.of(args[0] + ".url"),
        "https://app.diagrams.net/?splash=0" + result.drawioFragment(), StandardCharsets.UTF_8);
  }
}
