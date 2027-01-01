# Changelog

Version headings describe the corresponding source versions. Check Git tags and Maven Central
for release availability. The date of a prepared release is confirmed before tagging.

## 1.2.0 — 2027-01-02

### Added

- Use `Diagrams.document()` to assemble diagrams into one editable draw.io file with ordered
  tabs and stable page IDs. Export XML, a URL fragment for all pages, or both together. See the
  [multi-page guide](docs/USER-GUIDE.md#multi-page-documents-120).
- Choose one of six preset themes or build a custom theme for nodes, groups and connections.
  Per-property overrides work with the DSL and application DTOs on every tab. See the
  [theme guide](docs/USER-GUIDE.md#themes-and-property-overrides-120) and
  [runnable example](examples/ThemeDiagram.java).
- Use `Diagrams.fluent(...)` for callback configuration of nodes, edges and nested groups.
  Leaf nodes can include a web or page link, a plain-text tooltip and an embedded icon. Application
  DTOs can supply the same presentation through `NodeWithPresentation`. See the
  [fluent guide](docs/USER-GUIDE.md#fluent-diagrams-and-interactive-nodes-120) and
  [runnable example](examples/InteractiveDiagram.java).
- Route leaf connections through reusable named ports, physical sides or inline points using
  fluent callbacks or application DTOs. Omit a selection for automatic placement at that end.
  Custom layout engines can resolve explicit selections with `PortResolver`. See the
  [port guide](docs/USER-GUIDE.md#named-ports-and-explicit-connection-points-120) and
  [runnable example](examples/PortDiagram.java).
- Enable `DrawioExporter.builder().autoSize()` to size nodes, edge labels and group headers
  from their text. Existing exports keep their previous behavior. Explicit sizes take priority.
- Configure each target separately with `FIT_CONTENT`, `GROW_ONLY` or `WRAP`. Choose explicit
  line breaks or preserve the original text for draw.io to wrap. The sizing algorithm accounts
  for rounded corners, ellipses and diamonds.
- Use the default font-independent estimates, optional AWT measurement or a custom
  `TextMeasurer`. See the [sizing guide](docs/USER-GUIDE.md#automatic-sizing-120) and
  [runnable example](examples/AutoSizeDiagram.java).
- Reserve space for editable edge labels using a fallback size or individual dimensions.
  Custom layout engines can implement `layoutWithEdgeLabels` to return label bounds.
- Added [custom layout](examples/CustomLayoutDiagram.java) and
  [edge label](examples/EdgeLabelDiagram.java) examples. The guide explains when inputs
  are captured, which coordinates to return and how font sizes are interpreted.

### Fixed

- Preserve fractional label positions using native absolute draw.io offsets.
- Pass the pinned Guava runtime version to consumers of the packaged library.

### Compatibility

- Java 17+, the Maven coordinates (apart from the version), Java packages and the automatic
  module name remain unchanged from 1.1.0. The original DSL and exporter methods remain available.
- Explicit ports apply to leaf nodes. Unspecified endpoints retain automatic placement. Page-link
  targets cannot contain tabs or line breaks; ordinary page IDs retain their existing rules.
- Existing compiled layout engines and lambdas continue to work with label placement disabled.
  Enabling it requires an engine that supports label placement. The exporter validates label
  geometry and reports unsupported engines explicitly.

## 1.1.0 — 2026-10-20

- Maven coordinates are `io.github.saqqqner:diagram-kiln:1.1.0`. Java packages and the automatic
  module name remain `io.github.saqqqner.diagramkiln`.
- Opt-in Central Portal publishing profile with signing and local-only bundle generation by default.
- Internal implementation organized into XML, validation and geometry packages.
- Optional feedback-edge routing in the layout DSL for backward transitions.
- Optional preservation of declared node order within layers, including nested groups.
- Explicit per-node dimensions in the DSL and application DTOs, with global layout fallback.
- Eager paired XML and URL-fragment export from one layout execution.
- Typed Layered strategies, alignment and search effort, with edge and port spacing settings.
- Per-leaf FIRST/LAST layer constraints in the DSL and optional application DTO interface.
- Complete method Javadoc descriptions for clean builds with strict JDK 21 checks.
- Reject null geometry lists and elements with descriptive IllegalArgumentException messages.
- Delegate exporter configuration to the layout settings builder without changing public API.
- Clarify stable/development installation and validation error handling in the quick start.

## 1.0.1 — 2026-10-19

- Document compact record constructor parameters so strict Javadoc succeeds on Java 17.

## 1.0.0 — 2026-10-19

- draw.io-compatible compressed #R URL fragment output alongside plain XML export.
- Java DSL and interfaces for arbitrary application DTOs.
- Nested groups with globally scoped ids and cross-hierarchy connections.
- ELK Layered placement, container sizing and orthogonal routes.
- Typed reusable node, group and edge styles, including ellipse/diamond attachment.
- Configurable node/edge arc sizes, rounded edge bends, crossing jumps and target arrow size.
- Immutable layout options DSL for direction, leaf size, layer/node spacing and group padding.
- Editable, uncompressed draw.io XML preserving group ownership and local routes.
- Java 17 baseline; source/Javadoc artifacts, Maven Wrapper and packaged-consumer checks.
