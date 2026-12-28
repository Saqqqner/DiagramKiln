import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Exports a release workflow with measured labels and two explicit size overrides. */
public final class AutoSizeDiagram {
  public static void main(String[] args) throws Exception {
    var review = NodeStyle.builder().rounded(true).fillColor("#DAE8FC").build();
    var decision = NodeStyle.builder().shape(NodeShape.DIAMOND).fillColor("#FFF2CC").build();
    var done = NodeStyle.builder().shape(NodeShape.ELLIPSE).fillColor("#D5E8D4").bold(true).build();
    var data = Diagrams.diagram("Release workflow").group("release", "Release management",
        release -> release.group("checks", "Quality assurance and compatibility checks",
            checks -> checks.node("draft", "Prepare release notes and migration guide")
                .node("review", "Проверка\nReview changes & examples", review)
                .node("ready", "Ready to publish?", decision)
                .edge("draft", "review", "Request a technical review of the changes")
                .edge("review", "review", "Revise examples").edge("review", "ready", "Tests passed")
                .edge("review", "ready", "Docs approved"))
            .node("publish", "Publish package", 160, 60)
            .edge("ready", "publish", "Approved", EdgeStyle.defaults(), new EdgeLabelSize(100, 30)))
        .group("archive", "Archive for previous versions", archive -> {
        }).node("announce", "Announce release 🚀", done)
        .edge("publish", "announce", "Notify subscribers")
        .edge("publish", "archive", "Save previous build").build();

    var mode = args.length > 1 ? TextWrapMode.valueOf(args[1]) : TextWrapMode.EXPLICIT;
    var sizing = AutoSizeOptions.builder().nodes(n -> n.maxWidth(200).wrapMode(mode))
        .edgeLabels(e -> e.maxWidth(140).wrapMode(mode))
        .groupHeaders(g -> g.maxWidth(200).wrapMode(mode)).build();
    var result = DrawioExporter.builder().autoSize(sizing).build().export(data);
    var output = Path.of(args.length == 0 ? "target/auto-size.drawio" : args[0]);
    Files.createDirectories(output.toAbsolutePath().getParent());
    Files.writeString(output, result.xml(), StandardCharsets.UTF_8);
    Files.writeString(Path.of(output + ".url"),
        "https://app.diagrams.net/?splash=0" + result.drawioFragment(), StandardCharsets.UTF_8);
  }
}
