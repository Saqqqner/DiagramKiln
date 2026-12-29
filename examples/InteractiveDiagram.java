import io.github.saqqqner.diagramkiln.DiagramData;
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Exports a service overview with links, tooltips and embedded icons. */
public final class InteractiveDiagram {
  private static final String COMMA_PAGE = "target,comma";
  private static final String PERCENT_PAGE = "target%percent";
  private static final String HASH_PAGE = "target#hash";
  private static final String SPACED_PAGE = " target with spaces ";
  private static final String UNICODE_PAGE = "支払い🚀";

  public static void main(String[] args) throws Exception {
    String documentation = "https://example.com/api?q=diagram%20kiln&from=overview#authentication";
    String hint = "<b>API</b> & \"quotes\"\n支払い 🚀";
    var overview = Diagrams.fluent("Overview")
        .node("api", "API Gateway",
            n -> n.shape(NodeShape.RECTANGLE).fillColor("#DBEAFE").rounded(true).icon(Icons.SERVER)
                .link(documentation).tooltip(hint))
        .group("core", "Processing", g -> g.bold(true),
            contents -> contents
                .group("services", "Services",
                    services -> services.node("pay", "Payment",
                        n -> n.icon(Icons.CREDIT_CARD).linkToPage("payments")
                            .tooltip("Payment details"))))
        .group("navigation", "Page links",
            links -> links
                .node("comma", "Comma target",
                    n -> n.icon(Icons.SERVER).linkToPage(COMMA_PAGE).tooltip(hint))
                .node("percent", "Percent target",
                    n -> n.icon(Icons.DATABASE).linkToPage(PERCENT_PAGE).tooltip(hint))
                .node("hash", "Hash target",
                    n -> n.icon(Icons.CREDIT_CARD).linkToPage(HASH_PAGE).tooltip(hint))
                .node("spaces", "Surrounding spaces target",
                    n -> n.icon(Icons.SERVER).linkToPage(SPACED_PAGE).tooltip(hint))
                .node("unicode", "Unicode target",
                    n -> n.icon(Icons.DATABASE).linkToPage(UNICODE_PAGE).tooltip(hint)))
        .edge("api", "pay", e -> e.label("Submit").dashed(true)).build();
    var payments = Diagrams.fluent("Payments").node("db", "Ledger", n -> n.icon(Icons.DATABASE))
        .build();

    // Targets use the same visible title and appear in a different order than their links.
    var document = Diagrams.document().page("overview", "Overview", overview)
        .page(HASH_PAGE, "Target", marker("HASH PAGE"))
        .page(UNICODE_PAGE, "Target", marker("UNICODE PAGE 🚀"))
        .page("payments", "Payment details", payments)
        .page(PERCENT_PAGE, "Target", marker("PERCENT PAGE"))
        .page(COMMA_PAGE, "Target", marker("COMMA PAGE"))
        .page(SPACED_PAGE, "Target", marker("SURROUNDING SPACES PAGE")).build();
    var result = DrawioExporter.builder().theme(Themes.MODERN).autoSize().build()
        .exportDocument(document);

    var output = Path.of(args[0]);
    Files.createDirectories(output.toAbsolutePath().getParent());
    Files.writeString(output, result.xml(), StandardCharsets.UTF_8);
    Files.writeString(Path.of(args[0] + ".url"),
        "https://app.diagrams.net/?splash=0" + result.drawioFragment(), StandardCharsets.UTF_8);
  }

  private static DiagramData marker(String label) {
    return Diagrams.fluent(label).node("marker", label).build();
  }
}
