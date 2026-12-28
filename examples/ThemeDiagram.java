import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/** Exports the same two-tab order diagram with each preset theme. */
public final class ThemeDiagram {
  public static void main(String[] args) throws Exception {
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
        .page("orders", "Orders", orders).build();

    var destination = Path.of(args.length == 0 ? "target/themes" : args[0]);
    Files.createDirectories(destination);
    var presets = Map.of("DEFAULT", Themes.DEFAULT, "MINIMAL", Themes.MINIMAL, "MODERN",
        Themes.MODERN, "PASTEL", Themes.PASTEL, "DARK", Themes.DARK, "MONOCHROME",
        Themes.MONOCHROME);
    for (var preset : presets.entrySet()) {
      var exporter = DrawioExporter.builder().theme(preset.getValue()).autoSize().build();
      var output = destination.resolve(preset.getKey() + ".drawio");
      Files.writeString(output, exporter.documentToXml(document), StandardCharsets.UTF_8);
    }
  }
}
