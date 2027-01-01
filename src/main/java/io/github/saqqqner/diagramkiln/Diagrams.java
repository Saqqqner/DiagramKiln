package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultEdge;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.dto.LayoutNode;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.dto.SizedEdge;
import io.github.saqqqner.diagramkiln.dto.SizedLayoutNode;
import io.github.saqqqner.diagramkiln.dto.SizedNode;
import io.github.saqqqner.diagramkiln.internal.style.OverrideSnapshots;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.EdgeStyleOverrides;
import io.github.saqqqner.diagramkiln.style.GroupStyle;
import io.github.saqqqner.diagramkiln.style.GroupStyleOverrides;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

/**
 * Entry point for the Java DSL. Builders are mutable and intended for use by one thread.
 */
public final class Diagrams {
  private Diagrams() {
  }

  /**
   * Starts an ordered diagram description. The complete graph is validated at build().
   *
   * @param sectionName
   *          page or container title; empty is allowed
   * @return a new single-threaded builder
   */
  public static Builder diagram(String sectionName) {
    return new Builder(sectionName);
  }

  /**
   * Starts an ordered diagram description with callbacks for configuring elements.
   *
   * @param sectionName
   *          page or container title, which may be empty
   * @return a new single-threaded fluent builder
   */
  public static FluentDiagramBuilder fluent(String sectionName) {
    return new FluentDiagramBuilder(sectionName);
  }

  /**
   * Starts an ordered draw.io document. Page graphs are captured when the document is built.
   *
   * @return a new single-threaded document builder
   */
  public static DrawioDocument.Builder document() {
    return new DrawioDocument.Builder();
  }

  /**
   * Mutable DSL builder. Completed diagrams are independent immutable snapshots. Elements with
   * omitted style inherit the exporter theme. Supplying a complete style fixes every property.
   * Supplying overrides fixes only the selected properties.
   */
  public static final class Builder {
    private final String sectionName;
    private final List<DiagramNode> nodes = new ArrayList<>();
    private final List<DiagramEdge> edges = new ArrayList<>();

    private Builder(String sectionName) {
      this.sectionName = sectionName;
    }

    /**
     * Adds a node that inherits the theme's node style.
     *
     * @param id
     *          globally unique node id
     * @param label
     *          plain text label
     * @return this builder
     */
    public Builder node(String id, String label) {
      nodes.add(new DefaultNode(id, label));
      return this;
    }

    /**
     * Adds a node with reusable immutable appearance.
     *
     * @param id
     *          globally unique node id
     * @param label
     *          plain text label
     * @param style
     *          non-null node appearance
     * @return this builder
     */
    public Builder node(String id, String label, NodeStyle style) {
      return addStyledNode(new DefaultNode(id, label, style));
    }

    /**
     * Adds a node that inherits the theme's node style, with dimensions validated immediately.
     *
     * @param id
     *          globally unique node id
     * @param label
     *          plain text label
     * @param width
     *          finite positive width in pixels
     * @param height
     *          finite positive height in pixels
     * @return this builder
     * @throws IllegalArgumentException
     *           if either dimension is not finite and positive
     */
    public Builder node(String id, String label, double width, double height) {
      nodes.add(new SizedNode(id, label, new NodeSize(width, height)));
      return this;
    }

    /**
     * Adds a styled leaf with explicit dimensions, validated immediately. The bundled ELK adapter
     * preserves this size; custom layout engines control their returned bounds.
     *
     * @param id
     *          globally unique node id
     * @param label
     *          plain text label
     * @param style
     *          non-null node appearance
     * @param width
     *          finite positive width in pixels
     * @param height
     *          finite positive height in pixels
     * @return this builder
     * @throws IllegalArgumentException
     *           if either dimension is not finite and positive
     */
    public Builder node(String id, String label, NodeStyle style, double width, double height) {
      return addStyledNode(new SizedNode(id, label, style, new NodeSize(width, height)));
    }

    /**
     * Adds a styled leaf with immutable per-node layout metadata.
     *
     * @param id
     *          globally unique identifier
     * @param label
     *          plain text label
     * @param style
     *          non-null appearance
     * @param layout
     *          non-null immutable layout metadata
     * @return this builder
     */
    public Builder node(String id, String label, NodeStyle style, NodeLayout layout) {
      return addStyledNode(new LayoutNode(id, label, style, layout));
    }

    /**
     * Combines explicit leaf dimensions with immutable layout metadata.
     *
     * @param id
     *          globally unique identifier
     * @param label
     *          plain text label
     * @param style
     *          non-null appearance
     * @param width
     *          finite positive pixel width
     * @param height
     *          finite positive pixel height
     * @param layout
     *          non-null immutable layout metadata
     * @return this builder
     */
    public Builder node(String id, String label, NodeStyle style, double width, double height,
        NodeLayout layout) {
      return addStyledNode(
          new SizedLayoutNode(id, label, style, new NodeSize(width, height), layout));
    }

    /**
     * Adds a node with selected style properties. Other properties inherit the theme's node style.
     *
     * @param id
     *          globally unique node id
     * @param label
     *          non-null plain text label
     * @param overrides
     *          non-null immutable node style selection
     * @return this builder
     * @throws IllegalArgumentException
     *           if any argument is null
     */
    public Builder nodeWithOverrides(String id, String label, NodeStyleOverrides overrides) {
      nodes.add(OverrideSnapshots.node(id, label, overrides, null, null));
      return this;
    }

    /**
     * Adds a node with selected style properties and explicit dimensions. The bundled ELK adapter
     * preserves this size. Custom layout engines control their returned bounds.
     *
     * @param id
     *          globally unique node id
     * @param label
     *          non-null plain text label
     * @param overrides
     *          non-null immutable node style selection
     * @param width
     *          finite positive width in pixels
     * @param height
     *          finite positive height in pixels
     * @return this builder
     * @throws IllegalArgumentException
     *           if an argument is null or a dimension is not finite and positive
     */
    public Builder nodeWithOverrides(String id, String label, NodeStyleOverrides overrides,
        double width, double height) {
      nodes.add(OverrideSnapshots.node(id, label, overrides, new NodeSize(width, height), null));
      return this;
    }

    /**
     * Adds a node with selected style properties and per-node layout metadata.
     *
     * @param id
     *          globally unique node id
     * @param label
     *          non-null plain text label
     * @param overrides
     *          non-null immutable node style selection
     * @param layout
     *          non-null immutable layout metadata
     * @return this builder
     * @throws IllegalArgumentException
     *           if any argument is null
     */
    public Builder nodeWithOverrides(String id, String label, NodeStyleOverrides overrides,
        NodeLayout layout) {
      nodes.add(OverrideSnapshots.node(id, label, overrides, null, requireLayout(id, layout)));
      return this;
    }

    /**
     * Adds a node with selected style properties, explicit dimensions and layout metadata.
     *
     * @param id
     *          globally unique node id
     * @param label
     *          non-null plain text label
     * @param overrides
     *          non-null immutable node style selection
     * @param width
     *          finite positive width in pixels
     * @param height
     *          finite positive height in pixels
     * @param layout
     *          non-null immutable layout metadata
     * @return this builder
     * @throws IllegalArgumentException
     *           if an argument is null or a dimension is not finite and positive
     */
    public Builder nodeWithOverrides(String id, String label, NodeStyleOverrides overrides,
        double width, double height, NodeLayout layout) {
      nodes.add(OverrideSnapshots.node(id, label, overrides, new NodeSize(width, height),
          requireLayout(id, layout)));
      return this;
    }

    private NodeLayout requireLayout(String id, NodeLayout layout) {
      if (layout == null)
        throw new IllegalArgumentException("node " + id + " layout must not be null");
      return layout;
    }

    private Builder addStyledNode(DiagramNode node) {
      // The legacy overloads defer null IDs and labels to graph validation.
      var style = node.style();
      if (NodeStyle.defaults().equals(style) && node.id() != null && node.label() != null) {
        var size = node instanceof SizedDiagramNode sized ? sized.size() : null;
        var layout = node instanceof LayoutDiagramNode constrained ? constrained.layout() : null;
        nodes.add(OverrideSnapshots.node(node.id(), node.label(), NodeStyleOverrides.all(style),
            size, layout));
      }
      else {
        nodes.add(node);
      }
      return this;
    }

    /**
     * Adds a connection that inherits the theme's edge style.
     *
     * @param sourceId
     *          global source id
     * @param targetId
     *          global target id
     * @param label
     *          plain text connection label
     * @return this builder
     */
    public Builder edge(String sourceId, String targetId, String label) {
      edges.add(new DefaultEdge(sourceId, targetId, label));
      return this;
    }

    /**
     * Adds a styled connection; forward and cross-group references are allowed.
     *
     * @param sourceId
     *          global source id
     * @param targetId
     *          global target id
     * @param label
     *          plain text connection label
     * @param style
     *          non-null connection appearance
     * @return this builder
     */
    public Builder edge(String sourceId, String targetId, String label, EdgeStyle style) {
      return addStyledEdge(new DefaultEdge(sourceId, targetId, label, style));
    }

    /**
     * Adds a styled connection with explicit reserved label dimensions. Placement requires enabling
     * edge labels on the exporter; dimensions do not enable automatic text measurement.
     *
     * @param sourceId
     *          global source id
     * @param targetId
     *          global target id
     * @param label
     *          plain text connection label
     * @param style
     *          non-null connection appearance
     * @param labelSize
     *          non-null reserved label dimensions
     * @return this builder
     * @throws IllegalArgumentException
     *           if labelSize is null
     */
    public Builder edge(String sourceId, String targetId, String label, EdgeStyle style,
        EdgeLabelSize labelSize) {
      return addStyledEdge(new SizedEdge(sourceId, targetId, label, style, labelSize));
    }

    /**
     * Adds a connection with selected style properties. Other properties inherit the theme's edge
     * style. Forward and cross-group references are allowed.
     *
     * @param sourceId
     *          global source id
     * @param targetId
     *          global target id
     * @param label
     *          non-null plain text connection label
     * @param overrides
     *          non-null immutable edge style selection
     * @return this builder
     * @throws IllegalArgumentException
     *           if any argument is null
     */
    public Builder edgeWithOverrides(String sourceId, String targetId, String label,
        EdgeStyleOverrides overrides) {
      edges.add(OverrideSnapshots.edge(sourceId, targetId, label, overrides, null));
      return this;
    }

    /**
     * Adds a connection with selected style properties and explicit reserved label dimensions.
     * Placement requires enabling edge labels on the exporter.
     *
     * @param sourceId
     *          global source id
     * @param targetId
     *          global target id
     * @param label
     *          non-null plain text connection label
     * @param overrides
     *          non-null immutable edge style selection
     * @param labelSize
     *          non-null reserved label dimensions
     * @return this builder
     * @throws IllegalArgumentException
     *           if any argument is null
     */
    public Builder edgeWithOverrides(String sourceId, String targetId, String label,
        EdgeStyleOverrides overrides, EdgeLabelSize labelSize) {
      if (labelSize == null)
        throw new IllegalArgumentException(
            "edge " + sourceId + " -> " + targetId + " label size must not be null");
      edges.add(OverrideSnapshots.edge(sourceId, targetId, label, overrides, labelSize));
      return this;
    }

    private Builder addStyledEdge(DiagramEdge edge) {
      var style = edge.style();
      if (EdgeStyle.defaults().equals(style) && edge.sourceId() != null && edge.targetId() != null
          && edge.label() != null) {
        var size = edge instanceof SizedDiagramEdge sized ? sized.labelSize() : null;
        edges.add(OverrideSnapshots.edge(edge.sourceId(), edge.targetId(), edge.label(),
            EdgeStyleOverrides.all(style), size));
      }
      else {
        edges.add(edge);
      }
      return this;
    }

    /**
     * Adds a container using the nested title and inheriting the theme's group style.
     *
     * @param id
     *          globally unique group id
     * @param diagram
     *          non-null nested contents
     * @return this builder
     */
    public Builder group(String id, DiagramData diagram) {
      nodes.add(new DefaultGroup(id, DiagramValidator.capture(diagram)));
      return this;
    }

    /**
     * Captures nested contents immediately; resolves references at outer build().
     *
     * @param id
     *          globally unique group id
     * @param diagram
     *          non-null nested contents
     * @param style
     *          non-null container appearance
     * @return this builder
     */
    public Builder group(String id, DiagramData diagram, GroupStyle style) {
      var contents = DiagramValidator.capture(diagram);
      if (GroupStyle.defaults().equals(style) && id != null) {
        nodes.add(OverrideSnapshots.group(id, contents.sectionName(), contents,
            GroupStyleOverrides.all(style)));
      }
      else {
        nodes.add(new DefaultGroup(id, contents.sectionName(), contents, style));
      }
      return this;
    }

    /**
     * Describes a nested container that inherits the theme's group style.
     *
     * @param id
     *          globally unique group id
     * @param title
     *          container title
     * @param contents
     *          callback executed immediately; references resolve at outer build()
     * @return this builder
     */
    public Builder group(String id, String title, Consumer<Builder> contents) {
      return group(id, describeGroup(title, contents));
    }

    /**
     * Describes a styled nested container and freezes its callback contents.
     *
     * @param id
     *          globally unique group id
     * @param title
     *          container title
     * @param style
     *          non-null container appearance
     * @param contents
     *          callback executed immediately; references resolve at outer build()
     * @return this builder
     */
    public Builder group(String id, String title, GroupStyle style, Consumer<Builder> contents) {
      return group(id, describeGroup(title, contents), style);
    }

    /**
     * Captures a container immediately using the nested title and selected style properties. Other
     * properties inherit the theme's group style. Endpoints resolve at outer build().
     *
     * @param id
     *          globally unique group id
     * @param diagram
     *          non-null nested contents
     * @param overrides
     *          non-null immutable group style selection
     * @return this builder
     * @throws IllegalArgumentException
     *           if an argument is null or nested data is invalid
     */
    public Builder groupWithOverrides(String id, DiagramData diagram,
        GroupStyleOverrides overrides) {
      var contents = DiagramValidator.capture(diagram);
      nodes.add(OverrideSnapshots.group(id, contents.sectionName(), contents, overrides));
      return this;
    }

    /**
     * Describes a container with selected style properties and freezes its callback contents.
     * Endpoints resolve at outer build().
     *
     * @param id
     *          globally unique group id
     * @param title
     *          non-null container title
     * @param overrides
     *          non-null immutable group style selection
     * @param contents
     *          non-null callback executed immediately
     * @return this builder
     * @throws IllegalArgumentException
     *           if an argument is null or nested data is invalid
     */
    public Builder groupWithOverrides(String id, String title, GroupStyleOverrides overrides,
        Consumer<Builder> contents) {
      if (overrides == null)
        throw new IllegalArgumentException("group " + id + " overrides must not be null");
      return groupWithOverrides(id, describeGroup(title, contents), overrides);
    }

    private DefaultDiagram describeGroup(String title, Consumer<Builder> contents) {
      if (contents == null)
        throw new IllegalArgumentException("group contents must not be null");
      var nested = new Builder(title);
      contents.accept(nested);
      return nested.raw();
    }

    /**
     * Adds direct children in iteration order. Values are captured by build().
     *
     * @param nodes
     *          non-null collection of nodes or groups
     * @return this builder
     */
    public Builder nodes(Collection<? extends DiagramNode> nodes) {
      if (nodes == null)
        throw new IllegalArgumentException("nodes must not be null");
      this.nodes.addAll(nodes);
      return this;
    }

    /**
     * Adds connections in iteration order. Values are captured by build().
     *
     * @param edges
     *          non-null collection of connections
     * @return this builder
     */
    public Builder edges(Collection<? extends DiagramEdge> edges) {
      if (edges == null)
        throw new IllegalArgumentException("edges must not be null");
      this.edges.addAll(edges);
      return this;
    }

    /**
     * Captures the entire tree and validates global IDs and all connection endpoints.
     *
     * @return an immutable snapshot, independent of later builder or DTO changes
     * @throws IllegalArgumentException
     *           for invalid data, styles, duplicate ids or ownership cycles
     */
    public DiagramData build() {
      return DiagramValidator.snapshot(raw());
    }

    private DefaultDiagram raw() {
      return new DefaultDiagram(sectionName, nodes, edges);
    }
  }
}
