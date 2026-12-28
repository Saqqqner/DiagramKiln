package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.Direction;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.internal.sizing.DiagramSizer;
import io.github.saqqqner.diagramkiln.internal.sizing.PreparedGeometryValidator;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.internal.xml.DrawioXmlWriter;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.layout.LayoutEngine;
import java.util.List;

/**
 * Converts Java diagram data to editable draw.io XML or a compressed #R URL fragment. Inputs are
 * validated and snapshotted for each export; callers must not mutate DTOs during capture. Reusable
 * with the default ELK adapter. Custom layout engines and text measurers must support concurrent
 * use if the exporter is shared across threads. Automatic sizing is disabled by default.
 */
public final class DrawioExporter {
  private final LayoutEngine layout;
  private final LayoutOptions options;
  private final EdgeLabelSize edgeLabelSize;
  private final AutoSizeOptions sizing;

  private DrawioExporter(LayoutEngine layout, LayoutOptions options, EdgeLabelSize edgeLabelSize,
      AutoSizeOptions sizing) {
    this.layout = layout;
    this.options = options;
    this.edgeLabelSize = edgeLabelSize;
    this.sizing = sizing;
  }

  /**
   * {@return a reusable exporter using ELK, RIGHT direction and 160 by 60 pixel nodes}
   */
  public static DrawioExporter create() {
    return builder().build();
  }

  /**
   * {@return a mutable configuration builder with the default export settings}
   */
  public static Builder builder() {
    return new Builder();
  }

  /**
   * Returns XML with a UTF-8 declaration. Save it using UTF-8.
   *
   * @param diagram
   *          non-null tree with globally unique ids
   * @return an uncompressed, editable single-page draw.io document
   * @throws IllegalArgumentException
   *           if the input graph or returned layout geometry is invalid
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public String toXml(DiagramData diagram) {
    var snapshot = DiagramValidator.snapshot(diagram);
    var prepared = sizing == null
        ? null
        : DiagramSizer.prepare(snapshot, options, sizing, edgeLabelSize, PreparedGroup::new);
    var data = prepared == null ? snapshot : prepared.data();
    if (edgeLabelSize != null) {
      var result = layout.layoutWithEdgeLabels(data, options, edgeLabelSize);
      if (prepared != null && result != null) {
        PreparedGeometryValidator.validate(prepared, result.geometry(), result.labels());
      }
      return new DrawioXmlWriter().write(data, result);
    }
    var result = layout.layout(data, options);
    if (prepared != null && result != null) {
      PreparedGeometryValidator.validate(prepared, result, List.of());
    }
    return new DrawioXmlWriter().write(data, result);
  }

  /**
   * Returns a URI-safe #R fragment containing the complete draw.io document, using the same layout
   * settings as toXml. Performs one fresh layout per invocation. Append the result to the editor
   * URL; no network request or file upload is performed by this method. The fragment contains the
   * diagram data and is not encrypted. Large diagrams may exceed browser or application URL limits;
   * use toXml for file export in that case.
   *
   * @param diagram
   *          non-null tree with globally unique ids
   * @return #R followed by URI-escaped Base64 of raw-DEFLATE-compressed URI-encoded XML
   * @throws IllegalArgumentException
   *           if the input graph or returned layout geometry is invalid
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public String toDrawioFragment(DiagramData diagram) {
    return new DrawioXmlWriter().writeFragment(toXml(diagram));
  }

  /**
   * Eagerly creates matching XML and a URI-safe draw.io fragment from one layout invocation and one
   * XML serialization. No file or network I/O is performed. Each call is independent; reading the
   * result performs no further layout or compression. Custom engines retain their existing
   * thread-safety responsibility. Call {@link #toXml} when only XML is needed, to avoid
   * compression.
   *
   * @param diagram
   *          non-null tree with globally unique ids; do not mutate during capture
   * @return two immutable strings describing the same captured input and geometry
   * @throws IllegalArgumentException
   *           if input or layout geometry is invalid
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public DrawioExport export(DiagramData diagram) {
    String xml = toXml(diagram);
    return new DrawioExport(xml, new DrawioXmlWriter().writeFragment(xml));
  }

  /**
   * Mutable exporter configuration. Completed exporters retain their settings.
   */
  public static final class Builder {
    private LayoutEngine layout = new ElkLayout();
    private LayoutOptions.Builder options = LayoutOptions.builder();
    private EdgeLabelSize edgeLabelSize;
    private AutoSizeOptions sizing;

    private Builder() {
    }

    /**
     * Selects the layout implementation.
     *
     * @param layout
     *          non-null engine; custom implementations own thread safety
     * @return this builder
     */
    public Builder layout(LayoutEngine layout) {
      this.layout = layout;
      return this;
    }

    /**
     * Enables automatic sizing of leaf nodes, edge labels and group headers using approximate
     * measurement and explicit line breaks. See {@link #autoSize(AutoSizeOptions)} for precedence.
     *
     * @return this builder
     */
    public Builder autoSize() {
      return autoSize(AutoSizeOptions.builder().nodes(n -> {
      }).edgeLabels(e -> {
      }).groupHeaders(g -> {
      }).build());
    }

    /**
     * Replaces all automatic sizing targets. Explicitly sized leaves and edges retain their text
     * and dimensions. Automatic edge sizing enables label placement with the active manual fallback
     * or 120 by 24 pixels. Omitting that target restores the manual placement setting. Custom
     * engines must preserve measured leaf and label sizes and honor group header minimums.
     *
     * @param sizing
     *          immutable target settings and text measurer
     * @return this builder
     * @throws IllegalArgumentException
     *           if sizing is null
     */
    public Builder autoSize(AutoSizeOptions sizing) {
      if (sizing == null)
        throw new IllegalArgumentException("automatic sizing options must not be null");
      this.sizing = sizing;
      return this;
    }

    /**
     * Clears all automatic sizing targets, retaining the manual edge-label placement setting.
     *
     * @return this builder
     */
    public Builder withoutAutoSize() {
      sizing = null;
      return this;
    }

    /**
     * Enables explicit-size edge-label placement and disables automatic edge sizing only. Per-edge
     * dimensions override this fallback. Existing custom engines must implement the labeled
     * operation. Sizes reserve space; they do not measure text or guarantee automatic word
     * wrapping.
     *
     * @param fallbackSize
     *          non-null reserved dimensions for labels without an explicit size
     * @return this builder
     * @throws IllegalArgumentException
     *           if fallbackSize is null
     */
    public Builder edgeLabels(EdgeLabelSize fallbackSize) {
      if (fallbackSize == null)
        throw new IllegalArgumentException("edge label fallback size must not be null");
      edgeLabelSize = fallbackSize;
      disableAutomaticEdges();
      return this;
    }

    /**
     * Clears manual and automatic edge-label placement, retaining leaf and header sizing. A later
     * automatic edge target enables placement again.
     *
     * @return this builder
     */
    public Builder withoutEdgeLabels() {
      edgeLabelSize = null;
      disableAutomaticEdges();
      return this;
    }

    private void disableAutomaticEdges() {
      if (sizing == null || sizing.edgeLabels().isEmpty())
        return;
      if (sizing.nodes().isEmpty() && sizing.groupHeaders().isEmpty()) {
        sizing = null;
        return;
      }
      var remaining = AutoSizeOptions.builder().measurer(sizing.measurer());
      sizing.nodes().ifPresent(n -> remaining.nodes(target -> copy(n, target)));
      sizing.groupHeaders().ifPresent(g -> remaining.groupHeaders(target -> copy(g, target)));
      sizing = remaining.build();
    }

    private void copy(TargetSizeOptions source, TargetSizeOptions.Builder target) {
      target.mode(source.mode()).wrapMode(source.wrapMode()).minWidth(source.minWidth())
          .minHeight(source.minHeight()).maxWidth(source.maxWidth()).padding(source.padding());
    }

    /**
     * Sets the main layout direction.
     *
     * @param direction
     *          non-null direction
     * @return this builder
     */
    public Builder direction(Direction direction) {
      options.direction(direction);
      return this;
    }

    /**
     * Sets leaf bounds; containers grow to fit contents and headers.
     *
     * @param width
     *          finite positive width in pixels
     * @param height
     *          finite positive height in pixels
     * @return this builder
     */
    public Builder nodeSize(double width, double height) {
      options.nodeSize(width, height);
      return this;
    }

    /**
     * Replaces all layout settings. Subsequent direction/nodeSize calls override those fields; a
     * subsequent layoutOptions call replaces all fields again.
     *
     * @param options
     *          non-null immutable layout settings
     * @return this builder
     * @throws IllegalArgumentException
     *           if options is null
     */
    public Builder layoutOptions(LayoutOptions options) {
      if (options == null)
        throw new IllegalArgumentException("layout options must not be null");
      this.options = LayoutOptions.builder().direction(options.direction())
          .nodeSize(options.nodeWidth(), options.nodeHeight()).nodeSpacing(options.nodeSpacing())
          .layerSpacing(options.layerSpacing()).groupPadding(options.groupPadding())
          .feedbackEdges(options.feedbackEdges()).preserveNodeOrder(options.preserveNodeOrder())
          .edgeNodeSpacing(options.edgeNodeSpacing()).edgeSpacing(options.edgeSpacing())
          .edgeSpacingBetweenLayers(options.edgeSpacingBetweenLayers())
          .portSpacing(options.portSpacing()).layeredOptions(options.layered());
      return this;
    }

    /**
     * Validates configuration and creates a reusable exporter.
     *
     * @return the configured exporter
     * @throws IllegalArgumentException
     *           for null configuration or invalid dimensions
     */
    public DrawioExporter build() {
      if (layout == null)
        throw new IllegalArgumentException("layout engine must not be null");
      var fallback = edgeLabelSize;
      if (fallback == null && sizing != null && sizing.edgeLabels().isPresent()) {
        fallback = new EdgeLabelSize(120, 24);
      }
      return new DrawioExporter(layout, options.build(), fallback, sizing);
    }
  }
}
