# DiagramKiln user guide

Start with the [README](../README.md) for installation and a runnable first diagram.
This guide covers advanced options and the export contracts.

## XML or compressed URL fragment

```java
var exporter = DrawioExporter.create();

String xml = exporter.toXml(diagram);
String fragment = exporter.toDrawioFragment(diagram); // #R...
String url = "https://app.diagrams.net/?splash=0" + fragment;
```

Both methods use the same settings and perform one layout per invocation. `toXml` returns a plain,
editable `.drawio` document. `toDrawioFragment` returns a URI-safe `#R...` fragment containing the
complete `mxfile` document. Do not apply another URLEncoder pass to the returned fragment.

For both outputs from the exact same captured input and layout, use:

```java
var result = exporter.export(diagram);
String xml = result.xml();
String fragment = result.drawioFragment();
```

`DrawioExport` stores two eagerly computed strings. One `export` invokes the configured
engine once, serializes XML once, and compresses that XML once. Reading either accessor,
even concurrently, performs no additional work. The result retains no DTO, layout engine,
DOM or native compressor. Each new export is independent; there is no diagram cache.
Existing `toXml` does not compress, and calling the two old methods separately still runs
layout twice. Custom engines retain their existing thread-safety responsibility.

`DrawioExporter.export` and `DrawioExporter.exportDocument` each return a matching pair.
The public record constructor rejects null components and accepts arbitrary non-null
strings without parsing them.

Encoding is compatible with the draw.io decoder: UTF-8 XML → URI encoding → raw DEFLATE without
a zlib header → Base64 → URI encoding of Base64. The implementation uses JDK `URLEncoder` and
writes spaces in XML as `%20`. Additional punctuation escapes are valid for draw.io's decoder.
Inner URI encoding preserves literal percent signs, plus signs, Cyrillic text and emoji.
The result is a URL fragment, not an XML file with compressed `<diagram>` contents.
URL length limits depend on the browser and application; use XML files for large diagrams.
Generating a fragment makes no network requests.

The internal `DrawioXmlWriter` provides `write(...)` and `writeFragment(...)`; application code
should use `DrawioExporter`. See `examples/DrawioFragmentExample.java` for both outputs.
Encoding was checked against the [draw.io format documentation](https://github.com/jgraph/drawio/wiki/File-Format#compression).

## Multi-page documents (1.2.0)

```java
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

var overview = Diagrams.diagram("Internal overview")
    .node("api", "API").node("db", "Storage").edge("api", "db", "Reads").build();
var payments = Diagrams.diagram("Internal payment workflow")
    .node("api", "Payment API").node("bank", "Bank").edge("api", "bank", "Pays").build();
var document = Diagrams.document()
    .page("overview", "Overview", overview)
    .page("payments", "Payments", payments)
    .build();

var exporter = DrawioExporter.builder().autoSize().build();
var result = exporter.exportDocument(document);
Files.writeString(Path.of("system.drawio"), result.xml(), StandardCharsets.UTF_8);
String url = "https://app.diagrams.net/?splash=0" + result.drawioFragment();
```

Tabs follow registration order. Keep a page's ID when you rename or reorder its tab. Page IDs
are unique and case-sensitive, titles may repeat, and both must be nonblank XML 1.0 text. The
three arguments to `page(id, title, diagram)` supply the ID, visible title and graph independently.
Each page owns its diagram tree, including nested groups. Node and group IDs must be unique
within that tree, so both pages can use `api`. Connections resolve within their own page.

`page(...)` validates metadata and retains the reference to a non-null `DiagramData`. Use a
built DSL diagram or an application DTO. `build()` requires at least one registration, then
validates and snapshots each graph into an immutable document. Each build sees the current DTO
data. Changes to DTOs or the builder after a build have no effect on that document. A page may
contain an empty graph. Sizing and layout run during export, using the same settings on each page.

| `DrawioExporter` method | Result |
| --- | --- |
| `documentToXml(document)` | One editable XML document, without compression. Save it as UTF-8. |
| `documentToDrawioFragment(document)` | One URI-safe `#R` fragment containing the complete document. |
| `exportDocument(document)` | Matching XML and fragment from one layout per page and one XML serialization. |

Append the fragment to the editor URL as returned. Browser and application URL length limits
apply to the full document. Use the `.drawio` file when a URL is too long.

Invalid metadata, diagram data and returned geometry raise `IllegalArgumentException`. Page
graph validation and geometry validation include the page ID and preserve the original cause.
Export processes pages in order and stops at the first failure without returning a partial
result. Exceptions thrown by a custom layout engine propagate to the caller.

The runnable [MultiPageDiagram](../examples/MultiPageDiagram.java) adds nested groups and a
cross-group connection. Follow the [repository example commands](#run-the-repository-examples)
with the snapshot JAR and `MultiPageDiagram` as the class name. It writes
`target/multi-page.drawio` and `target/multi-page.drawio.url` by default. Pass a file path as the
first argument to write the XML there and the URL alongside it with an added `.url` suffix.

## Fluent diagrams and interactive nodes (1.2.0)

`Diagrams.fluent(name)` provides callbacks for node, edge and group options. Groups use the
same fluent methods for their contents as the root diagram. Each callback runs once per
registration, and the builder captures its settings when it returns. A built diagram is an
immutable snapshot. You can reuse the resulting `DiagramData` across exports with different
themes.

```java
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.style.Icons;
import io.github.saqqqner.diagramkiln.style.Themes;

var overview = Diagrams.fluent("Overview")
    .node("api", "API Gateway", n -> n.rounded(true).fillColor("#DBEAFE")
        .icon(Icons.SERVER).link("https://example.com/api?view=public#methods")
        .tooltip("<b>API</b> & \"quotes\"\n支払い"))
    .group("core", "Processing", g -> g.bold(true), contents -> contents
        .node("pay", "Payment", n -> n.icon(Icons.CREDIT_CARD).linkToPage("payments")))
    .edge("api", "pay", e -> e.label("Submit").dashed(true))
    .build();
var detail = Diagrams.fluent("Payments")
    .node("db", "Ledger", n -> n.icon(Icons.DATABASE))
    .build();
var document = Diagrams.document().page("overview", "Overview", overview)
    .page("payments", "Payment details", detail).build();
var result = DrawioExporter.builder().theme(Themes.MODERN).autoSize().build()
    .exportDocument(document);
```

### Migrate a diagram to callbacks

Existing `Diagrams.diagram(...)` calls still work. To migrate a builder, start with
`Diagrams.fluent(...)` and move edge labels into `e -> e.label("Submit")`. Omit the edge
callback for an empty label. Apply node or group styling through their options. For example,
`n -> n.rounded(false).size(240, 90)` explicitly sets square corners and fixed dimensions.
Only explicitly selected style properties override the theme, including values such as `false`
and `0`. Set each property you need to preserve when migrating from a complete style. When
using this DSL alongside application DTOs on other tabs, implement `NodeWithPresentation` on
leaves that need presentation and return a `NodePresentation` built with the same setters.

### Links and tooltips in draw.io

- Use `link(uri)` for an absolute HTTP or HTTPS address with a host. The address must be free
  of credentials, raw whitespace, control characters and backslashes. Query strings and
  fragments are preserved. Validation runs locally.
- Use `linkToPage(id)` for an exact, case-sensitive page ID. All targets must exist when the
  document is built, so links can point forward or back, including to the current page. Tab
  titles may repeat. Links continue to use IDs when tabs are renamed or reordered. Linked IDs
  may contain commas, percent signs, number signs, surrounding spaces and Unicode. draw.io
  strips tabs, carriage returns and line feeds during navigation, so document build rejects
  link targets containing those characters. Such IDs are still valid for unlinked pages.
  Export a node with a page link as part of a document, since standalone export cannot
  resolve it.
- Set at most one destination on a leaf. `tooltip(text)` works with or without a destination
  and preserves line breaks and literal markup characters as plain text. Presentation options
  apply to leaf nodes only. Group callbacks configure appearance and contents.
- Select a linked node in the editor and use its link control to follow the destination.
  Hover over a node to read its tooltip. You can move the node and edit its label in draw.io.
  An embedded icon moves with its node.

### Icon sizing

Choose `Icons.SERVER`, `Icons.DATABASE` or `Icons.CREDIT_CARD`. The embedded monochrome glyph
uses the resolved node text color and needs no external image, font or network connection.
An icon is 20 × 20 pixels. It sits to the left of a nonempty label with a 6-pixel gap.
When the label is empty, the icon is centered on its own. The node retains its selected shape.

Automatic node sizing treats the icon as content and reserves 26 pixels before wrapping a
nonempty label. An icon-only node reserves a centered 20 × 20 box without a gap or text
measurement. An empty leaf without an icon keeps the global size. Padding, minima, shape fit
and the selected sizing policy apply to measured nodes. With `EXPLICIT` wrapping the export
includes measured line breaks. With `DRAWIO` wrapping the editor reflows the input text in
the reserved label region.

An explicit size, or disabling automatic node sizing, skips text measurement. The exporter
uses the centered 20-pixel-high strip of the final shape to fit the icon and determine the
available label width. Text can overflow vertically. The bundled layout engine preserves
explicit sizes. A custom engine can resize an unmeasured node. If the final shape cannot fit
the icon or leaves no room beside it for a nonempty label, export reports the affected node
and page.

Compile and run [InteractiveDiagram](../examples/InteractiveDiagram.java) with the snapshot JAR
using the [repository example commands](#run-the-repository-examples). Pass a destination such
as `target/interactive.drawio` as the first argument. The example writes editable XML to that
path and the matching URL to the same path with `.url` appended. Its linked tabs have distinct
markers you can use to identify their contents in draw.io.

## Named ports and explicit connection points (1.2.0)

Declare named ports on a leaf, then select a name on an incident edge with `fromPort(name)`
or `toPort(name)`. To place a single endpoint inline, use `from(side)` or `to(side)` for
the midpoint of a physical side, or `from(x, y)` or `to(x, y)` for a normalized box point.
Each end defaults to automatic placement. Groups use automatic placement, including when a
leaf at the other end has an explicit selection. Nested leaves can connect across groups.

```java
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.config.Side;

var network = Diagrams.fluent("Services")
    .node("gateway", "API Gateway", n -> n.port("requests", Side.RIGHT)
        .port("health", Side.RIGHT))
    .node("orders", "Orders", n -> n.port("input", Side.LEFT))
    .node("inventory", "Inventory", n -> n.port("input", Side.LEFT))
    .node("client", "Client")
    .edge("gateway", "orders", e -> e.fromPort("requests").toPort("input"))
    .edge("gateway", "inventory", e -> e.fromPort("requests").toPort("input"))
    .edge("client", "gateway", e -> e.to(0, 0.75))
    .build();
var result = DrawioExporter.create().export(network);
```

Port names match exactly, including case, and must be unique on their leaf. Other leaves and
pages can reuse a name. Several edges may select the same port and share part of their routes.
For `k` side-only declarations on one side, their fractions are `i / (k + 1)` with `i` starting
at 1. Slots follow declaration order from top to bottom on the left and right sides and left to
right on the top and bottom sides. Unused side-only declarations count toward the slots.
Exact coordinates, such as `port("metrics", 0.5, 1)`, leave the slots unchanged.

Sides are physical page directions regardless of layout direction. Coordinates are fractions
of the final bounding box after styling and sizing. The top-left corner is `(0, 0)`. Both
coordinates must be finite in `[0, 1]`, with at least one exactly `0` or `1`. At corners, `x`
selects the left or right side. The built-in layout routes from the specified box positions.
The exporter projects each explicit box point inward along its side's normal to the visible
outline. For example, the right side at the top-right box corner projects horizontally to the
top tip of an ellipse. The draw.io file stores the resulting attachment on the editable node.
Names are used during diagram construction and export. If you manually reconnect an edge in
draw.io, there is no guarantee it will keep the original named attachment.

Application nodes can implement `NodeWithPorts` and return an ordered `List<Port>` built with
`Port.on(name, side)` or `Port.at(name, x, y)`. Application edges can implement `EdgeWithPorts`
and return `Anchor.auto()`, `Anchor.on(side)`, `Anchor.at(x, y)` or `Anchor.named(name)` for
each end. A custom `LayoutEngine` can read those interfaces from the captured diagram. For
an explicit selection, call `PortResolver.resolve(bounds, node, anchor)` from `layout` or
`layoutWithEdgeLabels`. Pass the final `PositionedNode` bounds and the corresponding prepared
leaf from the layout input. The resolver returns the visible attachment in absolute page
pixels. Return it at the matching end of the route. The exporter checks that the endpoint
lies on the shape boundary and matches the expected point within 0.00001 pixels on each axis.
The custom engine chooses the bends and approach direction and handles automatic ends itself.

Compile and run [PortDiagram](../examples/PortDiagram.java) with the snapshot JAR using the
[repository example commands](#run-the-repository-examples). Pass `target/ports.drawio` as the
first argument to write the editable document and `target/ports.drawio.url`. The network tab
has a nested gateway with a shared port, a `SERVER` icon, a tooltip and a link to diagnostics.
The diagnostics tab reuses the gateway's local ID with a different size and port position.

## Nested groups and styles

```java
import io.github.saqqqner.diagramkiln.style.Arrow;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;

var operation = NodeStyle.builder()
    .fillColor("#E3F2FD").strokeColor("#1565C0").rounded(true).build();
var material = NodeStyle.builder()
    .shape(NodeShape.ELLIPSE).fillColor("#FFF3E0").build();
var section = GroupStyle.builder()
    .fillColor("#E8F5E9").headerHeight(36).bold(true).build();
var transfer = EdgeStyle.builder()
    .strokeColor("#EF6C00").dashed(true).endArrow(Arrow.OPEN).build();

DiagramData diagram = Diagrams.diagram("Iron pickaxe crafting")
    .group("mining", "Ore mining", section, g -> g
        .node("drill", "Drilling", operation)
        .node("ore", "Iron ore", material)
        .edge("drill", "ore", "Mine"))
    .group("smelting", "Smelting", section, g -> g
        .node("furnace", "Furnace", operation)
        .group("output", "Output", h -> h
            .node("ingot", "Iron ingot", material))
        .edge("furnace", "ingot", "Smelt"))
    .edge("ore", "furnace", "Transfer ore", transfer)
    .edge("mining", "smelting", "Next stage")
    .build();
```

Groups can nest recursively. Embed completed data with `group("id", nestedDiagram)` or
`group("id", nestedDiagram, groupStyle)`. The root `sectionName` is the page name. Add one
outer group to draw a frame around the complete process, as in `examples/NestedCraftingDiagram.java`.

All ids, including group ids, must be globally unique within the complete tree. Edge endpoints
may reference leaves or groups at any depth. Connection cycles, self-loops, parallel edges,
ancestor-descendant connections and empty groups are supported. Ownership cycles are rejected.

Group callbacks run immediately and their contents are captured when the callback returns.
References are resolved at the outer build(), allowing references to sibling groups declared later.
Calling a nested builder's own build() validates that independent diagram in its own context.

Styles are immutable and reusable:

| Style | Properties |
| --- | --- |
| `NodeStyle` | `shape`, `rounded`, `arcSize`, `fillColor`, `strokeColor`, `strokeWidth`, `dashed`, `fontColor`, `fontSize`, `bold` |
| `GroupStyle` | Header fill, outline and text appearance; additionally `headerHeight` |
| `EdgeStyle` | Line color/width/dashes, label color/size/bold, `startArrow`, `endArrow`, `endSize`, `rounded`, `arcSize`, `jumpStyle`, `jumpSize` |

Configure node and connection rounding separately:

```java
import io.github.saqqqner.diagramkiln.style.JumpStyle;

var status = NodeStyle.builder()
    .rounded(true).arcSize(12)
    .fillColor("#DEEBFF").strokeColor("#0052CC")
    .strokeWidth(2).fontSize(14).bold(true).build();
var transition = EdgeStyle.builder()
    .strokeColor("#34495E").strokeWidth(2)
    .endArrow(Arrow.CLASSIC).endSize(2)
    .rounded(true).arcSize(20)
    .jumpStyle(JumpStyle.GAP).jumpSize(6).build();
```

`NodeStyle.arcSize` is rectangle rounding in percent (0–100, default 15). The effective radius
is capped at half the smaller dimension; attachment anchors use that radius.
`EdgeStyle.arcSize` controls bend rounding in pixels (default 20). Both require `rounded(true)`;
node rounding does not apply to ellipses or diamonds. `endSize` controls the target arrowhead
(default 6) and is ignored for `Arrow.NONE`.

`JumpStyle` supports `NONE`, `ARC`, `GAP` and `SHARP`. draw.io renders jumps at crossings in
connection drawing order; jumps do not change ELK routing. `jumpSize` defaults to 6 and is
interpreted in whole pixels by draw.io. Arrowhead, jump and edge arc sizes must be finite
and nonnegative.

Shapes: `RECTANGLE`, `ELLIPSE`, `DIAMOND`. Arrowheads: `NONE`, `CLASSIC`, `BLOCK`, `OPEN`, `DIAMOND`.
Colors use `#RRGGBB`; fill and stroke also accept `none`. Dimensions are in pixels and font sizes
are in pixels. Stroke widths and font sizes must be finite and positive; `headerHeight=0` is valid.

## Themes and property overrides (1.2.0)

Set a theme on the exporter to reuse the same diagram with different appearances. This order
workflow keeps its bold diamond and dashed retry connection across themes.

```java
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.style.DiagramTheme;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.NodeShape;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.Themes;

var decision = NodeStyle.builder().shape(NodeShape.DIAMOND).bold(true).buildOverrides();
var retry = EdgeStyle.builder().dashed(true).buildOverrides();
var flow = Diagrams.diagram("Order")
    .node("start", "New")
    .nodeWithOverrides("check", "Paid?", decision)
    .edge("start", "check", "Check payment")
    .edgeWithOverrides("check", "start", "Retry", retry)
    .build();

var exporter = DrawioExporter.builder().theme(Themes.MODERN).autoSize().build();
String xml = exporter.toXml(flow);
```

`Themes` provides `DEFAULT`, `MINIMAL`, `MODERN`, `PASTEL`, `DARK` and `MONOCHROME`.
`DEFAULT` is used when you omit `theme(...)`. Use it to reset the appearance on a builder.
Themes cover node styles, group titles and borders, and edge and edge-label styles. Every
element uses its own theme category, including children of groups. A document uses the same
theme on every tab. The theme leaves the draw.io canvas under the editor's control. `DARK`
uses dark shapes with light text, and its edge-label text assumes a light canvas.

### Style precedence

| Input | Effective style |
| --- | --- |
| DSL call with omitted style | Inherit the whole theme category. |
| DSL call with a complete style | Use the supplied complete style, including an explicit `defaults()`. |
| DSL or DTO with property overrides | Apply only the specified properties over the theme category. |
| Legacy DTO whose complete style equals the library default | Inherit the whole theme category. |
| Legacy DTO with any other complete style | Use the supplied complete style. |

For example, `new DefaultNode("api", "API")` and
`new DefaultNode("api", "API", NodeStyle.defaults())` store identical values. To pin every
library default in an application DTO, implement `NodeWithOverrides` and return
`NodeStyleOverrides.all(NodeStyle.defaults())` from `nodeOverrides()`. The equivalent
capabilities for groups and connections are `GroupWithOverrides` and `EdgeWithOverrides`.

### Switch a complete style to property overrides

Use `build()` with `node(...)` to supply all node properties. To set only rounding, switch
to `buildOverrides()` and `nodeWithOverrides(...)`. An explicit `false` still counts as a
selection, so the node keeps its square corners under `MODERN` and `PASTEL`.

```java
var complete = Diagrams.diagram("Complete style")
    .node("api", "API", NodeStyle.builder().rounded(false).build())
    .build();
var selective = Diagrams.diagram("Selected properties")
    .nodeWithOverrides("api", "API", NodeStyle.builder().rounded(false).buildOverrides())
    .build();
```

The corresponding DSL methods are `groupWithOverrides(...)` and `edgeWithOverrides(...)`.
Keep any explicit node dimensions, leaf constraints, or edge-label dimensions when you change
the call. The exporter resolves theme styles before measuring text during automatic sizing.

### Build a custom theme

`DiagramTheme.builder()` starts from the library defaults. The `node`, `group` and `edge`
setters each replace one whole category. Use `applyTo` to change selected properties of an
existing style before supplying it to the builder.

```java
var custom = DiagramTheme.builder()
    .node(NodeStyle.builder().fontSize(16).buildOverrides().applyTo(Themes.MODERN.node()))
    .group(Themes.MODERN.group())
    .edge(Themes.MODERN.edge())
    .build();
var document = Diagrams.document()
    .page("overview", "Overview", selective)
    .page("orders", "Orders", flow)
    .build();
var result = DrawioExporter.builder().autoSize().theme(custom).build().exportDocument(document);
```

Follow the [repository example commands](#run-the-repository-examples) with the snapshot JAR
and [ThemeDiagram.java](../examples/ThemeDiagram.java). Run `ThemeDiagram` with a directory
as its first argument. It writes one editable two-tab `.drawio` file for each preset, using
the preset names as filenames. The default destination is `target/themes`.

## Layout DSL

```java
import io.github.saqqqner.diagramkiln.config.Direction;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;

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

Settings apply at every nesting level. `nodeSpacing` is the minimum gap between nodes in one
layer; `layerSpacing` is the minimum gap between successive layers along the flow direction.
ELK may enlarge gaps to accommodate routes. `groupPadding` is the inner padding of nonempty
groups; top padding is added below the header. Empty groups retain leaf dimensions plus header height.
Spacing and padding are finite nonnegative pixels; leaf dimensions are strictly positive.
Defaults: RIGHT, 160 by 60, spacing 40/80 and padding 20. Built settings are immutable.

`feedbackEdges` defaults to `false`. Set it to `true` to enable ELK Layered's
`org.eclipse.elk.layered.feedbackEdges` option at every nesting level. ELK assigns ordinary
input/output sides before cycle breaking, so backward transitions route around nodes.
For RIGHT flow, ordinary transitions enter from the left and leave from the right; the
sides rotate with the chosen direction. This does not force a single center attachment,
control self-loop ports or impose explicit constraints on group boundary ports. Custom
layout engines receive the flag and decide how to interpret it. Both the three-argument
and six-argument constructors remain available and disable feedback routing.

`preserveNodeOrder(true)` preserves declaration order of real nodes within a layer of each
connected component, including nested groups. For RIGHT flow this is top to bottom; for
DOWN flow, left to right. Layer assignment still follows the topology. This is not a global
node sequence, an edge/port ordering constraint or a disconnected-component packing rule.
The default is `false`. In the bundled ELK adapter it enables `NODES_AND_EDGES` model-order
preprocessing and forces node order during crossing minimization, potentially adding crossings.
Custom engines decide how to interpret the flag. Legacy constructors disable node-order
preservation.

The direction(), nodeSize() methods and the three-argument LayoutOptions constructor remain
available. The last exporter-builder setting wins: layoutOptions() replaces all fields, while a
subsequent direction() or nodeSize() call overrides only the respective fields.

Style semantics were checked against [draw.io](https://www.drawio.com/docs/manual/styles/connector-styles/)
and [mxGraph](https://jgraph.github.io/mxgraph/docs/js-api/files/util/mxConstants-js.html).

## Advanced Layered settings and leaf constraints

```java
import io.github.saqqqner.diagramkiln.config.Alignment;
import io.github.saqqqner.diagramkiln.config.CycleBreaking;
import io.github.saqqqner.diagramkiln.config.LayerConstraint;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.config.NodePlacement;

var layout = LayoutOptions.builder().direction(Direction.RIGHT).nodeSize(180, 60)
    .nodeSpacing(80).layerSpacing(75)
    .edgeNodeSpacing(80).edgeSpacing(80).edgeSpacingBetweenLayers(80).portSpacing(20)
    .feedbackEdges(true).preserveNodeOrder(true)
    .layered(l -> l.cycleBreaking(CycleBreaking.DFS_NODE_ORDER)
        .nodePlacement(NodePlacement.NETWORK_SIMPLEX)
        .alignment(Alignment.CENTER).thoroughness(50))
    .build();

var first = NodeLayout.builder().layerConstraint(LayerConstraint.FIRST).build();
var diagram = Diagrams.diagram("Statuses")
    .node("created", "Created", NodeStyle.defaults(), first)
    .node("draft", "Draft")
    .edge("created", "draft", "")
    .build();
String xml = DrawioExporter.builder().layoutOptions(layout).build().toXml(diagram);
```

The four new distances are finite nonnegative pixels and default to 10, matching ELK 0.11.0.
`edgeNodeSpacing` and `edgeSpacing` set within-layer edge clearances;
`edgeSpacingBetweenLayers` sets edge-to-edge clearance between layers. These are separate
ELK settings, not universal minimum distances for every route segment. `portSpacing` affects
port distribution; a fixed node size can limit the feasible spacing.

Layered defaults remain `GREEDY`, `BRANDES_KOEPF`, `AUTOMATIC` and thoroughness `7`.
All nine ELK 0.11.0 cycle breakers, five node placement strategies and six alignments are
available as library enums. The `INTERACTIVE` strategies depend on existing coordinates;
this DSL does not supply initial coordinates and therefore does not offer interactive
layout preservation. Alignment follows ELK's alignment option and is not a port anchor.
Higher thoroughness increases search effort and may increase execution time.

The `layered(...)` callback receives a fresh builder and is captured immediately.
Each call replaces the previous Layered settings; `layeredOptions(...)` accepts an already
built immutable value. Custom layout engines receive all settings and decide how to use them.

`NodeLayout` supports `NONE` (default), `FIRST` and `LAST`, relative to the leaf's
containing graph and flow direction. ELK's internal separate-layer variants are not exposed.
Use constraints with model-order cycle breakers, such as `DFS_NODE_ORDER`; incompatible
constraints/topology can fail during layout. A source constrained to FIRST is not automatically
detected: application code selects the initial statuses. When classifying sources, ignore
self-loops and require at least one outgoing non-self transition to avoid marking isolated
statuses as initial.

For application DTOs, implement `LayoutDiagramNode` and return non-null immutable
`NodeLayout` from `layout()`. It can be combined with `SizedDiagramNode`; capture reads
each property once and preserves both size and layout metadata. Leaf settings on
`DiagramGroup` implementations are rejected. Existing `DiagramNode` implementations and
node overloads remain unchanged. Explicitly sized DSL leaves accept settings as the last
argument: `node(id, label, style, width, height, nodeLayout)`.

## Individual node sizes

Use `.node(id, label, width, height)` or `.node(id, label, style, width, height)` to set
an explicit size for one leaf. Both dimensions are finite positive pixels. The full pair
replaces the global size from `LayoutOptions`. Ordinary leaves use the global fallback by default.

Application DTOs can opt in without changing existing interfaces or record constructors:

```java
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.dto.NodeSize;

record Service(String id, String label, NodeSize size) implements SizedDiagramNode {}
```

For example, `new Service("api", "API", new NodeSize(240, 90))` describes a sized leaf.
`SizedNode` is the supplied DTO, with constructors accepting ID, label, size and optionally
style. Snapshots preserve the immutable size, including nested and repeated capture.
A null size from a custom DTO is rejected before layout with its node ID in the error.

Groups grow around their contents; a group implementing `SizedDiagramNode` is rejected.
Empty groups start at the global size and can grow to fit a measured title. ELK preserves
explicit leaf dimensions for every shape and direction. A custom `LayoutEngine` can inspect
the capability and choose its own valid final bounds: exported geometry remains authoritative.
No post-layout resizing is performed, so routed connections retain their attachment points.

## Application DTOs

```java
public record StatusNodeDto(String id, String label) implements DiagramNode {}

public record StatusTransitionDto(String sourceId, String targetId, String label)
    implements DiagramEdge {}

public record StatusDiagramData(
    String sectionName,
    List<StatusNodeDto> nodes,
    List<StatusTransitionDto> edges
) implements DiagramData {
  public StatusDiagramData {
    nodes = nodes == null ? List.of() : List.copyOf(nodes);
    edges = edges == null ? List.of() : List.copyOf(edges);
  }
}
```

Place each public record in its own file. Import interfaces from `io.github.saqqqner.diagramkiln` and
List from java.util. DiagramData returns wildcard lists, so concrete application list types fit.
Pass completed data directly to toXml(data) or toDrawioFragment(data); the DSL is optional.
DiagramNode.style() and DiagramEdge.style() have default implementations. Override them or add
a style record component to supply custom appearance. Groups implement DiagramGroup with id(),
diagram() and optionally groupStyle(); the default label comes from the nested sectionName().

Build and export capture deep immutable snapshots. Do not mutate DTOs during capture. Later changes
to source DTOs or builders do not affect completed results. Directly constructing `DefaultDiagram`
copies its lists; arbitrary objects in those lists are captured later by build or export.

Capture preserves the public input properties, including `SizedDiagramNode.size()` and
`LayoutDiagramNode.layout()`. It does not retain application DTO classes or arbitrary additional
properties. Custom engines should use the supported input contracts; keep any external
configuration they need immutable and resolve it by input ID.

Input IDs identify nodes and groups within the diagram. Exported XML uses generated cell IDs
based on traversal order, so those IDs can change when elements are inserted or reordered.
The exporter does not merge previous XML or preserve manual edits from an earlier export.
Connection routes are matched by traversal index, not by label or by a persistent edge ID.

## Custom layout

The default engine is ELK Layered with RIGHT direction and 160 by 60 leaves. DOWN, LEFT and UP
are also available. Containers grow to fit children, padding and headers.

A custom layout.LayoutEngine receives DiagramData and config.LayoutOptions. It returns a
LayoutResult with one PositionedNode per leaf **and group**, and one RoutedEdge per connection.
Rectangles and Points use absolute page coordinates in pixels. First/last route points must lie
on the visible endpoint boundaries; intermediate points are bends. Edge indices follow root edges()
first, then nested edges recursively in group order. The exporter validates geometry and converts
it into parent-relative draw.io coordinates. Internal edges belong to their common container and
move with it. A custom engine controls the final bounds and interprets the options itself;
it must return every node, group and route exactly once, even if it ignores a layout preference.

[CustomLayoutDiagram.java](../examples/CustomLayoutDiagram.java) is a complete runnable example.
Its engine deliberately supplies fixed geometry for the included workflow only; it is not a
general-purpose layout algorithm. All positions are absolute: the group starts at `(100, 100)`,
its first leaf at `(140, 160)`, and the exported leaf geometry is therefore `(40, 60)`.
The root connection has route index `0`, although the group is declared first. The connection
declared inside that group has index `1`. Both routes include their boundary endpoints.

After building the development JAR and copying runtime dependencies as described below, run
from the repository root on Windows:

```powershell
javac --release 17 -encoding UTF-8 -cp "target/diagram-kiln-1.2.0-SNAPSHOT.jar;target/dependency/*" -d target/examples examples/CustomLayoutDiagram.java
java -cp "target/examples;target/diagram-kiln-1.2.0-SNAPSHOT.jar;target/dependency/*" CustomLayoutDiagram target/custom-layout.drawio
```

On Linux/macOS, replace the classpath separator `;` with `:`. For a different built version,
replace the JAR filename. The example writes UTF-8 XML and a matching `.url` file and creates
the output directory if needed. Open the `.drawio` file in draw.io. The nested connection
belongs to the group; the connection to the outside node belongs to the root layer.

Invalid custom geometry fails before XML is returned. For example, omitting the outside node
from the example result causes `IllegalArgumentException: Layout node count does not match
diagram`. Custom-engine exceptions are otherwise propagated. Engine implementations own
their mutable state and thread-safety policy; exporter reuse does not make a custom engine
thread-safe.

## Edge-label-aware layout (1.2.0)

Edge-label placement is disabled by default. Enable it with a fallback reserved size, and
optionally give individual edges their own sizes:

```java
var diagram = Diagrams.diagram("Release")
    .node("draft", "Draft").node("approved", "Approved")
    .edge("draft", "approved", "Review requirements\nApprove release", EdgeStyle.defaults(),
        new EdgeLabelSize(240, 50))
    .build();
var exporter = DrawioExporter.builder().edgeLabels(new EdgeLabelSize(160, 30)).build();
var result = exporter.export(diagram);
```

Import `EdgeLabelSize` from `io.github.saqqqner.diagramkiln.dto`. Both dimensions must be finite,
positive pixels. The bundled ELK engine reserves this space during layout and returns label
bounds; enabled layout may change node positions, group bounds and routes. The XML keeps labels
editable on their original edges. Existing calls retain their previous behavior and geometry.
Label boxes use draw.io's absolute edge geometry, with an editable offset from the endpoint
midpoint. This avoids rounding of fractional route distances in relative edge-label geometry.
After manual rerouting, the offset follows that midpoint; rerun layout to compute new placement.

Sizes are caller estimates, not font measurements. Use enough space for the actual text and
font; explicit newlines are supported, but width does not guarantee automatic word wrapping.
Underestimated boxes can overflow, and layout does not guarantee elimination of every overlap.
An empty string creates no label box. Whitespace-only labels remain labels.

`SizedDiagramEdge.labelSize()` supplies per-edge metadata for application DTOs; `SizedEdge` is
the ready-made immutable implementation. Capture reads this capability once and preserves it.
A missing size is invalid even when placement is disabled or the label is empty. Unsized edges
use the required exporter fallback. The five-argument DSL overload avoids ambiguity with the
existing four-argument style overload.

For manual placement, the last `edgeLabels(size)` or `withoutEdgeLabels()` call wins.
Setting the engine, direction, node size or layout options does not reset this choice.
Already-built exporters retain their settings independently of subsequent builder changes.

Custom engines can override `LayoutEngine.layoutWithEdgeLabels(diagram, options, fallbackSize)`.
The result is `LabeledLayoutResult`, containing the existing `LayoutResult` and one
`PositionedEdgeLabel` for each nonempty label. Bounds are absolute page coordinates; indices
follow the existing root-first edge traversal. Returned dimensions are authoritative. Labels
owned by a group must fit its content area below the header, including when an edge connects
a group to a descendant. Invalid coverage, bounds or overflowing derived offsets fail before
XML is returned. Root-owned labels have no artificial page bounds.

Existing custom engines and lambdas still work with placement disabled. Enabling it on an
engine that does not override the new operation throws `UnsupportedOperationException` instead
of silently ignoring the request.

[EdgeLabelDiagram.java](../examples/EdgeLabelDiagram.java) is a complete synthetic example with
nested, self-loop and parallel connections. After building the development JAR and copying
runtime dependencies, run on Windows:

```powershell
javac --release 17 -encoding UTF-8 -cp "target/diagram-kiln-1.2.0-SNAPSHOT.jar;target/dependency/*" -d target/examples examples/EdgeLabelDiagram.java
java -cp "target/examples;target/diagram-kiln-1.2.0-SNAPSHOT.jar;target/dependency/*" EdgeLabelDiagram target/edge-labels.drawio
```

Use `:` instead of `;` on Linux/macOS. The example writes matching UTF-8 XML and a `.url` file.

## Automatic sizing (1.2.0)

In a checkout that includes the sizing API, enable measurement before layout with
`DrawioExporter.builder().autoSize().build()`. This fits leaf nodes, nonempty edge labels and
group titles while keeping text editable on the original cells. Existing exports skip measurement.
The [README quick start](../README.md#automatic-sizing-development-120) shows how to install the
snapshot and export a complete diagram.

### Select targets

Use the following options to size leaf nodes and group headers. Omit `edgeLabels(...)`
to keep edge labels under the manual placement settings.

```java
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;

var sizing = AutoSizeOptions.builder()
    .nodes(n -> n.mode(SizeMode.WRAP).minWidth(120).maxWidth(320).padding(12))
    .groupHeaders(g -> g.maxWidth(240))
    .build();
var custom = DrawioExporter.builder().autoSize(sizing).build();
```

### Mix automatic and manual dimensions

Use `GROW_ONLY` to keep the global node size as a floor. A node with explicit dimensions
keeps that size and bypasses wrapping. Explicit edge-label dimensions likewise take
precedence when automatic edge-label sizing is enabled.

```java
import io.github.saqqqner.diagramkiln.Diagrams;
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.SizeMode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;

var diagram = Diagrams.diagram("Order review")
    .node("review", "Review payment and shipping details")
    .node("done", "Done", 90, 40)
    .edge("review", "done", "Approved", EdgeStyle.defaults(), new EdgeLabelSize(100, 24))
    .build();
var sizing = AutoSizeOptions.builder()
    .nodes(n -> n.mode(SizeMode.GROW_ONLY))
    .edgeLabels(e -> e.mode(SizeMode.GROW_ONLY))
    .build();
var xml = DrawioExporter.builder()
    .nodeSize(120, 48)
    .autoSize(sizing)
    .build()
    .toXml(diagram);
```

### Choose where text wraps

Use `EXPLICIT` to store the computed line breaks in the exported text, or `DRAWIO` to
preserve the input text and let the editor flow it into the estimated space. You can set the
wrap mode separately for each target. Select AWT measurement with `TextMeasurers.awt()` when
`java.desktop` is available. The default approximation works without it.

```java
import io.github.saqqqner.diagramkiln.DrawioExporter;
import io.github.saqqqner.diagramkiln.TextMeasurers;
import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.TextWrapMode;

var sizing = AutoSizeOptions.builder()
    .nodes(n -> n.wrapMode(TextWrapMode.EXPLICIT))
    .edgeLabels(e -> e.wrapMode(TextWrapMode.DRAWIO))
    .measurer(TextMeasurers.awt())
    .build();
var exporter = DrawioExporter.builder().autoSize(sizing).build();
```

### Defaults and fitting limits

The options builder starts empty. Enable at least one target. Each callback starts from fresh
defaults and replaces the previous settings for that target. The defaults use `WRAP` with
`EXPLICIT` line breaks and these values in pixels.

| Target | Minimum width × height | Maximum width | Padding per side |
| --- | --- | --- | --- |
| Leaf | 80 × 40 | 320 | 12 |
| Edge label | 1 × 1 | 200 | 4 |
| Group header | 1 × configured header height (at least 1) | 360 | 8 |

- `WRAP` uses an outer width cap that allows for padding and the shape outline.
  `maxWidth` must be at least `minWidth` and greater than twice the padding. Long tokens can
  break between grapheme clusters. The result can exceed the cap if the widest indivisible
  cluster, padding and shape clearance require it. Dimensions use whole pixels. A rounded-up
  minimum width can also exceed a fractional cap.
- `FIT_CONTENT` keeps only input line breaks and fits the padded text. Minimum dimensions
  default to one pixel unless you set `minWidth` or `minHeight`.
- `GROW_ONLY` adds the global leaf size and edge-label fallback as lower bounds to
  `FIT_CONTENT`. Both modes ignore `maxWidth`.

For leaves without an icon, rounded rectangles, diamonds and ellipses fit the padded bounds
of each measured line inside the modeled outline. Fitting samples candidate widths and line
arrangements, so the result can trade width for height without guaranteeing the smallest
possible area. A narrow cap can produce tall shapes, particularly diamonds and ellipses.

Every mode respects the group's configured header height. The measured title sets a minimum
group width. Children can widen the group without rewrapping the title. Empty titles keep
the configured height, empty leaves without icons keep their global size and empty edges get
no label box. Whitespace counts as text. Explicit leaf and edge dimensions bypass measurement
and wrapping.

Both wrap modes preserve existing breaks and blank lines. Added explicit breaks become
LF characters in the exported text.

### Builder order and custom engines

`autoSize(options)` replaces all automatic targets. Omitting edge labels restores the manual
placement setting. `withoutAutoSize()` restores manual behavior for all targets.
`edgeLabels(size)` and `withoutEdgeLabels()` override automatic edge sizing only. A later
automatic edge target enables placement again with the active manual fallback or 120 × 24.

Custom engines receive an immutable prepared diagram. Preserve measured dimensions from
`SizedDiagramNode.size()` and `SizedDiagramEdge.labelSize()`, respect
`GroupHeaderLayout.minimumWidth()` and allow for the effective `groupStyle().headerHeight()`.
The exporter checks geometry before writing XML. Explicitly sized elements retain the
custom engine's usual freedom to resize. Automatic edge labels require
`layoutWithEdgeLabels`. For a layout lambda, enable only nodes or headers and keep edge
placement disabled.

### Measurement and example

`TextMeasurers.approximate()` works without installed fonts or `java.desktop`. It estimates
space at 0.33 em, narrow characters at 0.30 em, ordinary characters at 0.60 em, wide characters
at 0.90 em and CJK or emoji at 1 em. Bold scales width by 1.08. Line height is 1.25 em.
`TextMeasurers.awt()` requires a working `java.desktop` module, supports headless use and
depends on the platform's logical SansSerif font. A custom `TextMeasurer` receives a single
line including spaces and a style with pixel font size and bold flag. Return `TextMetrics`
with finite nonnegative width and finite positive line height, even for empty lines.
Use a thread-safe measurer when sharing the exporter across threads.

Run [AutoSizeDiagram.java](../examples/AutoSizeDiagram.java) from the root of a checkout that
contains the sizing API. The example writes UTF-8 XML and a sibling `.drawio.url`
containing the matching editor URL. The last command produces a second pair for comparison.

```powershell
./mvnw.cmd package
./mvnw.cmd dependency:copy-dependencies "-DincludeScope=runtime"
$cp = "target/diagram-kiln-1.2.0-SNAPSHOT.jar;target/dependency/*"
javac --release 17 -encoding UTF-8 -cp $cp -d target/examples examples/AutoSizeDiagram.java
java -cp "target/examples;$cp" AutoSizeDiagram target/auto-size.drawio
java -cp "target/examples;$cp" AutoSizeDiagram target/reflow.drawio DRAWIO
```

On Linux/macOS:

```sh
bash ./mvnw package
bash ./mvnw dependency:copy-dependencies -DincludeScope=runtime
cp_path="target/diagram-kiln-1.2.0-SNAPSHOT.jar:target/dependency/*"
javac --release 17 -encoding UTF-8 -cp "$cp_path" -d target/examples examples/AutoSizeDiagram.java
java -cp "target/examples:$cp_path" AutoSizeDiagram target/auto-size.drawio
java -cp "target/examples:$cp_path" AutoSizeDiagram target/reflow.drawio DRAWIO
```

### Troubleshoot sizing

- **A node or edge label keeps its old size.** Check for an explicit size and make sure
  the target is enabled. A later builder call can replace or disable automatic sizing.
- **A rounded node, diamond or ellipse is very tall.** Raise the width cap to give
  each line more room, or choose `FIT_CONTENT` if you want to keep only the input breaks.
- **Text overflows in the editor.** The browser's font metrics and wrapping can differ
  from the estimate, especially on edges. Check the result in draw.io, try `EXPLICIT` for
  consistent line breaks, or reserve more space with padding or minimum dimensions.
- **AWT measurement is unavailable.** Use the default `TextMeasurers.approximate()` on
  a Java runtime without `java.desktop`.

## Errors and limitations

IllegalArgumentException covers null required values, blank/duplicate ids, unknown endpoints,
invalid XML 1.0 characters, invalid styles/dimensions and invalid custom layout geometry. Empty
labels are allowed. `LayoutResult` and `RoutedEdge` reject null lists and null list elements
immediately with `IllegalArgumentException` identifying the field (and route index for points).
Custom layout engines may propagate their own exceptions; the exporter does not translate
arbitrary engine failures. XML infrastructure failures are wrapped in IllegalStateException.

Labels are escaped plain text, without HTML interpretation.
By default, increase individual sizes or the global node size for longer text or larger fonts.
Even with automatic sizing, layout cannot guarantee that all overlaps are eliminated. Practical
nesting depth is limited by JVM resources. The default exporter is reusable; custom layout
engines own their thread-safety contract.


## Run the repository examples

Run these commands from the 1.1.0 release checkout (Windows); on dev, use the
matching snapshot JAR filename:

```powershell
./mvnw.cmd package dependency:copy-dependencies "-DincludeScope=runtime"
javac --release 17 -encoding UTF-8 -cp "target/diagram-kiln-1.1.0.jar;target/dependency/*" -d target/examples examples/NestedCraftingDiagram.java
java -cp "target/examples;target/diagram-kiln-1.1.0.jar;target/dependency/*" NestedCraftingDiagram
```

On Linux/macOS, use `bash ./mvnw` and replace the classpath separator `;` with `:`.
The example writes `examples/nested-crafting.drawio`; pass an output path as its first
argument to select another destination. Other examples are listed in the [README](../README.md#examples-and-documentation).
