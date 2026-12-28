import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Exports a system overview and a payment workflow as tabs in one draw.io document. */
public final class MultiPageDiagram {
  public static void main(String[] args) throws Exception {
    var overview = Diagrams.diagram("Internal overview").node("api", "API").node("db", "Storage")
        .edge("api", "db", "Reads").build();
    var payments = Diagrams.diagram("Internal payment workflow")
        .group("services", "Payment services",
            services -> services.group("processing", "Transaction processing",
                processing -> processing.node("api", "Payment API")))
        .node("bank", "Bank").edge("api", "bank", "Submits payment").build();

    var document = Diagrams.document().page("overview", "Overview", overview)
        .page("payments", "Payments", payments).build();
    var result = DrawioExporter.builder().autoSize().build().exportDocument(document);

    var output = Path.of(args.length == 0 ? "target/multi-page.drawio" : args[0]);
    Files.createDirectories(output.toAbsolutePath().getParent());
    Files.writeString(output, result.xml(), StandardCharsets.UTF_8);
    Files.writeString(Path.of(output + ".url"),
        "https://app.diagrams.net/?splash=0" + result.drawioFragment(), StandardCharsets.UTF_8);
  }
}
