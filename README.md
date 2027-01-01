# DiagramKiln

Generate editable draw.io diagrams from Java code. Describe nodes and connections using
a fluent DSL or your own DTOs; DiagramKiln places them with ELK and exports a `.drawio` file.

Useful for status transitions, workflows and diagrams made of interconnected subsystems.
Requires **Java 17+**.

- Automatic placement and connection routing.
- Nested groups, with connections between nodes or groups at any depth.
- Reusable styles for shapes, colors, arrows and line crossings.
- File export as XML or a compressed `#R` fragment for opening a diagram by URL.
- Plain Java input contracts; no application framework required.

## Install

See the [changelog](CHANGELOG.md) for changes in each version and upcoming features.

This documentation targets **1.2.0**. Published versions are available from
[Maven Central](https://central.sonatype.com/artifact/io.github.saqqqner/diagram-kiln).
Version 1.1.0 was published on October 20, 2026. Until 1.2.0 is published, use 1.1.0
from Central or build the prepared 1.2.0 source locally.

For the 1.2.0 API, add this dependency to your application's `pom.xml`:

```xml
<dependency>
  <groupId>io.github.saqqqner</groupId>
  <artifactId>diagram-kiln</artifactId>
  <version>1.2.0</version>
</dependency>
```

Maven resolves the published artifact and its runtime dependencies automatically.
For an unpublished version, build and install from the matching source checkout:

| Version | Select source | Application dependency coordinates |
| --- | --- | --- |
| 1.2.0 | `git switch --detach 1.2.0` (once tagged) | `io.github.saqqqner:diagram-kiln:1.2.0` |
| 1.1.0 | `git switch --detach 1.1.0` | `io.github.saqqqner:diagram-kiln:1.1.0` |
| Development | `git switch dev` | Use the version in the checkout's POM |
| Historical release | `git switch --detach 1.0.1` | `io.github.saqqqner:diagram-kiln:1.0.1` |

For a prepared release before tagging, use its release branch instead of a nonexistent tag.
Build from the project root on Windows:

```powershell
./mvnw.cmd clean install
```

On Linux/macOS:

```sh
bash ./mvnw clean install
```

The version and groupId must match the source built and installed locally. Java imports
and the automatic module name remain `io.github.saqqqner.diagramkiln`.

The first diagram also works with 1.0.1 and 1.1.0. Sections marked 1.2.0 require the
corresponding API.

## Create your first diagram

Save this as `OrderDiagram.java` in your application and run its `main` method:

```java
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;

public class OrderDiagram {
  public static void main(String[] args) throws Exception {
    var diagram = Diagrams.diagram("Order statuses")
        .node("new", "New")
        .node("paid", "Paid")
        .node("shipped", "Shipped")
        .edge("new", "paid", "Payment received")
        .edge("paid", "shipped", "Dispatch")
        .build();

    String xml = DrawioExporter.create().toXml(diagram);
    Files.writeString(Path.of("order.drawio"), xml, StandardCharsets.UTF_8);
  }
}
```

Open `order.drawio` in draw.io using **File → Open From → Device**.
Positions and routes are calculated automatically. You can edit the resulting nodes,
connections and labels in draw.io.

## Handle invalid diagram data

The DSL validates the graph at `build()`; exporting application DTOs validates them before
layout. Catch `IllegalArgumentException` at that boundary to report invalid input:

```java
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;

public class InvalidDiagramExample {
  public static void main(String[] args) {
    try {
      var diagram = Diagrams.diagram("Order statuses")
          .node("new", "New")
          .edge("new", "missing", "Payment")
          .build();
      String xml = DrawioExporter.create().toXml(diagram);
      System.out.println(xml);
    }
    catch (IllegalArgumentException exception) {
      System.err.println("Cannot create diagram: " + exception.getMessage());
    }
  }
}
```

This prints `Cannot create diagram: Unknown target node: missing`. File-writing failures are
separate I/O errors; handle `IOException` when saving XML in application code.
See [errors and limitations](docs/USER-GUIDE.md#errors-and-limitations) for validation rules.

## Group related elements

Groups can contain nodes and other groups. Connections can cross group boundaries
or connect the groups themselves:

```java
var diagram = Diagrams.diagram("Order processing")
    .group("sales", "Sales", group -> group
        .node("new", "New order")
        .node("paid", "Paid")
        .edge("new", "paid", "Payment"))
    .group("warehouse", "Warehouse", group -> group
        .node("packed", "Packed")
        .node("shipped", "Shipped")
        .edge("packed", "shipped", "Dispatch"))
    .edge("paid", "packed", "Prepare order")
    .edge("sales", "warehouse", "Handover")
    .build();
```

Node and group IDs must be unique across the whole diagram. Use IDs for connections;
labels are the text shown to the reader. Groups can reference nodes declared later.

## Customize appearance and layout

Create styles once and reuse them across diagrams:

```java
import io.github.saqqqner.diagramkiln.config.Direction;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.style.Arrow;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.JumpStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyle;

var status = NodeStyle.builder()
    .fillColor("#DEEBFF").strokeColor("#0052CC")
    .rounded(true).arcSize(12)
    .fontSize(14).bold(true)
    .build();

var transition = EdgeStyle.builder()
    .strokeColor("#34495E").strokeWidth(2)
    .endArrow(Arrow.CLASSIC).endSize(6)
    .rounded(true).jumpStyle(JumpStyle.GAP).jumpSize(6)
    .build();

var diagram = Diagrams.diagram("Order statuses")
    .node("new", "New", status)
    .node("paid", "Paid", status)
    .edge("new", "paid", "Payment", transition)
    .build();

var layout = LayoutOptions.builder()
    .direction(Direction.RIGHT)
    .nodeSize(200, 80)
    .nodeSpacing(50)
    .layerSpacing(100)
    .groupPadding(24)
    .feedbackEdges(true)
    .preserveNodeOrder(true)
    .build();

var exporter = DrawioExporter.builder().layoutOptions(layout).build();
String xml = exporter.toXml(diagram);
```

Layout defaults are left-to-right flow, 160 × 60 pixel nodes, 40 pixel node spacing,
80 pixel layer spacing and 20 pixel group padding. By default, node sizes are fixed.
Increase the node size for long labels.

Enable `feedbackEdges(true)` to route backward transitions around nodes while preserving
flow-side connections. With RIGHT flow, ordinary edges enter on the left and leave on the
right, including backward transitions. This does not pin a shared center point or control
self-loop ports. The default is `false`.

Enable `preserveNodeOrder(true)` to keep declaration order within a layer of each connected
component (top to bottom for RIGHT flow). Layers still follow connections; edge order and
disconnected component packing remain automatic. Preserving node order may add crossings.

For status diagrams, the DSL also offers typed cycle-breaking and node-placement strategies,
alignment, search effort, edge/port spacing and per-node FIRST/LAST layer constraints.
See the [advanced layout example](docs/USER-GUIDE.md#advanced-layered-settings-and-leaf-constraints)
and the runnable [status diagram](examples/OrderStatusDiagram.java).

Override the size of individual nodes without changing the others:

```java
var diagram = Diagrams.diagram("Services")
    .node("api", "API with a longer label", 240, 90)
    .node("db", "Database", status, 180, 110)
    .node("worker", "Worker")
    .edge("api", "db", "Query")
    .build();
```

Ordinary nodes use the global layout size by default. Your own DTOs can implement
`SizedDiagramNode` and return an immutable `NodeSize`; see
[individual sizes](docs/USER-GUIDE.md#individual-node-sizes).

See the [user guide](docs/USER-GUIDE.md) for all style options, group styling and layout details.

## Use your own data

The DSL is optional. Implement `DiagramNode` (`id`, `label`), `DiagramEdge`
(`sourceId`, `targetId`) and `DiagramData` (`sectionName`, `nodes`, `edges`) with your own
classes or records, then pass the data to `exporter.toXml(data)`.

Styles and edge labels have defaults. Use `DiagramGroup` for nested data.
See the [DTO example](docs/USER-GUIDE.md#application-dtos).

## Open a diagram by URL

```java
String fragment = exporter.toDrawioFragment(diagram);
String url = "https://app.diagrams.net/?splash=0" + fragment;
```

The returned fragment is ready to append to the URL; do not encode it again.
Generation runs locally. For large diagrams, use `.drawio` files to avoid URL length limits.

When you need both outputs, reuse one layout and one XML serialization:

```java
var result = exporter.export(diagram);
String xml = result.xml();
String url = "https://app.diagrams.net/?splash=0" + result.drawioFragment();
```

The completed result is immutable. Calling its accessors does not run layout again.

## Export multiple pages (1.2.0)

Use `Diagrams.document()` to assemble existing diagrams as ordered tabs in one editable file.
Register each tab with a stable page ID and a title, then export the built document with
`DrawioExporter.create().exportDocument(document)` to get XML and a URL fragment for all pages.
See the [multi-page guide](docs/USER-GUIDE.md#multi-page-documents-120) and
[runnable example](examples/MultiPageDiagram.java).

## Add links, tooltips and icons (1.2.0)

Use `Diagrams.fluent(...)` to configure nodes, edges and groups with callbacks. A leaf node
can link to a web address or a tab in the same document, display a plain-text tooltip and
include a built-in icon. Application DTOs can provide the same options through
`NodeWithPresentation`. See the [fluent guide](docs/USER-GUIDE.md#fluent-diagrams-and-interactive-nodes-120)
and [runnable example](examples/InteractiveDiagram.java).

## Route connections through named ports (1.2.0)

Declare reusable leaf ports with `n -> n.port("api", Side.RIGHT)` and select them with
`e -> e.fromPort("api")` or `e -> e.toPort("api")` on the corresponding endpoint.
You can also select a side or normalized point inline. Each endpoint with no selection uses
automatic routing. See the [port guide](docs/USER-GUIDE.md#named-ports-and-explicit-connection-points-120)
and [runnable example](examples/PortDiagram.java).

## Apply a reusable theme (1.2.0)

Select a preset with `DrawioExporter.builder().theme(Themes.MODERN).build()` and reuse the
same diagram with different exporters. Elements with omitted styles inherit the theme.
Use `buildOverrides()` with the matching DSL method, such as `nodeWithOverrides`, to set
individual properties while inheriting the rest. The theme applies to every tab in a document.
See the [theme guide](docs/USER-GUIDE.md#themes-and-property-overrides-120) and
[runnable example](examples/ThemeDiagram.java).

## Edge-label placement (1.2.0)

Opt in with `DrawioExporter.builder().edgeLabels(new EdgeLabelSize(160, 30)).build()` to reserve
space for nonempty edge labels during layout. Individual edges can override the fallback size.
This setting uses your pixel estimates. See the
[edge-label guide](docs/USER-GUIDE.md#edge-label-aware-layout-120) for custom engines and examples.

## Automatic sizing (1.2.0)

Use the 1.2.0 dependency from [Install](#install). If 1.2.0 is not yet available
from Maven Central, first install the matching source locally as described there.

Save and run this version of `OrderDiagram.java` with Java 17 or newer. It sizes leaf
nodes, nonempty edge labels and group headers before layout.

```java
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;

public class OrderDiagram {
  public static void main(String[] args) throws Exception {
    var diagram = Diagrams.diagram("Order statuses")
        .node("new", "New")
        .node("paid", "Paid")
        .node("shipped", "Shipped")
        .edge("new", "paid", "Payment received")
        .edge("paid", "shipped", "Dispatch")
        .build();

    String xml = DrawioExporter.builder().autoSize().build().toXml(diagram);
    Files.writeString(Path.of("order.drawio"), xml, StandardCharsets.UTF_8);
  }
}
```

Open `order.drawio` in draw.io. For selective sizing and manual overrides, see the
[sizing guide](docs/USER-GUIDE.md#automatic-sizing-120) and
[runnable example](examples/AutoSizeDiagram.java).

## Examples and documentation

- [Order statuses](examples/OrderStatusDiagram.java): a flat diagram.
- [Nested crafting process](examples/NestedCraftingDiagram.java): groups and cross-group connections.
- [Thirty-node diagram](examples/ThirtyNodeDiagram.java): a larger example.
- [Visual styles](examples/VisualStylesDiagram.java): shapes, arrows and line crossings.
- [XML and URL export](examples/DrawioFragmentExample.java): both output formats.
- [Mixed node sizes](examples/MixedSizeDiagram.java): explicit sizes, nested groups and paired export.
- [Multi-page documents](examples/MultiPageDiagram.java): ordered editable tabs.
- [Themes](examples/ThemeDiagram.java): presets and per-property overrides.
- [Automatic sizing](examples/AutoSizeDiagram.java): text-aware sizing and wrapping.
- [Custom layout](examples/CustomLayoutDiagram.java): fixed geometry, a group and a cross-group connection.
- [Edge labels](examples/EdgeLabelDiagram.java): opt-in reserved sizes and editable placement (1.2.0).
- [Interactive diagram](examples/InteractiveDiagram.java): a service overview with icons, tooltips,
  external links and tab navigation (1.2.0).
- [Named ports on a nested gateway](examples/PortDiagram.java) with shared ports and inline anchors
  (1.2.0).
- [User guide](docs/USER-GUIDE.md): API details, custom layouts and validation rules.
- [Validation report](docs/VALIDATION.md): checks and browser previews.

Labels are plain text. Layout can still leave overlaps.

## Development

Run `./mvnw.cmd clean verify` on Windows or `bash ./mvnw clean verify` on Linux/macOS.
The build checks tests, an isolated Maven consumer, strict Javadoc and formatting.
Format Java with the `formatter:format` goal. See [code style](docs/CODE-STYLE.md) and
[release instructions](docs/PUBLISHING.md).

Public API packages start with `io.github.saqqqner.diagramkiln`; `internal` is not an application API.
Generated API documentation is available at `target/reports/apidocs/index.html` after a build.

## License

[MIT](LICENSE) for DiagramKiln's own code. Runtime dependencies retain their own
licenses; see [third-party components and build-tool notices](THIRD-PARTY.md).

DiagramKiln is independent and is not affiliated with or endorsed by draw.io,
diagrams.net, or JGraph. Those names describe the intended export interoperability.
