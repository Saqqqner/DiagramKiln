package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.config.AutoSizeOptions;
import io.github.saqqqner.diagramkiln.config.Direction;
import io.github.saqqqner.diagramkiln.config.LayoutOptions;
import io.github.saqqqner.diagramkiln.config.TargetSizeOptions;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.internal.sizing.DiagramSizer;
import io.github.saqqqner.diagramkiln.internal.sizing.IconContent;
import io.github.saqqqner.diagramkiln.internal.sizing.PreparedDiagram;
import io.github.saqqqner.diagramkiln.internal.sizing.PreparedGeometryValidator;
import io.github.saqqqner.diagramkiln.internal.style.ThemeResolver;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.internal.validation.PageLinks;
import io.github.saqqqner.diagramkiln.internal.xml.DrawioXmlWriter;
import io.github.saqqqner.diagramkiln.layout.ElkLayout;
import io.github.saqqqner.diagramkiln.layout.LayoutEngine;
import io.github.saqqqner.diagramkiln.style.DiagramTheme;
import io.github.saqqqner.diagramkiln.style.Themes;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Converts Java diagram data to editable draw.io XML or a compressed #R URL fragment. Single
 * diagrams are snapshotted at export, and documents are snapshotted at build. Callers must not
 * mutate DTOs during capture. Reusable with the default ELK adapter. Custom layout engines and text
 * measurers must support concurrent use if the exporter is shared across threads. Automatic sizing
 * is disabled by default.
 */
public final class DrawioExporter {
  private final LayoutEngine layout;
  private final LayoutOptions options;
  private final EdgeLabelSize edgeLabelSize;
  private final AutoSizeOptions sizing;
  private final DiagramTheme theme;

  private DrawioExporter(LayoutEngine layout, LayoutOptions options, EdgeLabelSize edgeLabelSize,
      AutoSizeOptions sizing, DiagramTheme theme) {
    this.layout = layout;
    this.options = options;
    this.edgeLabelSize = edgeLabelSize;
    this.sizing = sizing;
    this.theme = theme;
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
   *           if the input graph or returned layout geometry is invalid, or the diagram contains a
   *           page link
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public String toXml(DiagramData diagram) {
    var snapshot = DiagramValidator.snapshot(diagram);
    PageLinks.validate(snapshot, null, Set.of());
    var out = DrawioXmlWriter.newDocument();
    appendPage(out, "page-1", snapshot.sectionName(), snapshot, false);
    return out.finish();
  }

  /**
   * Lays out the captured pages independently in document order with this exporter's settings.
   * Returns XML with a UTF-8 declaration. Save it using UTF-8.
   *
   * @param document
   *          non-null document containing captured diagram pages
   * @return one uncompressed, editable draw.io document
   * @throws IllegalArgumentException
   *           if the document is null, page preparation fails validation or the engine returns
   *           invalid geometry
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public String documentToXml(DrawioDocument document) {
    if (document == null) {
      throw new IllegalArgumentException("Document must not be null");
    }
    var out = DrawioXmlWriter.newDocument();
    for (var page : document.pages()) {
      appendPage(out, page.id(), page.name(), page.data(), true);
    }
    return out.finish();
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
   *           if the input graph or returned layout geometry is invalid, or the diagram contains a
   *           page link
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public String toDrawioFragment(DiagramData diagram) {
    return new DrawioXmlWriter().writeFragment(toXml(diagram));
  }

  /**
   * Lays out each captured page once and compresses the complete document into one URI-safe #R
   * fragment. Append the fragment to the editor URL to open all pages. Use {@link #documentToXml}
   * for file export when the fragment exceeds browser or application URL limits.
   *
   * @param document
   *          non-null document containing captured diagram pages
   * @return #R followed by URI-escaped Base64 of raw-DEFLATE-compressed URI-encoded XML
   * @throws IllegalArgumentException
   *           if the document is null, page preparation fails validation or the engine returns
   *           invalid geometry
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public String documentToDrawioFragment(DrawioDocument document) {
    return new DrawioXmlWriter().writeFragment(documentToXml(document));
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
   *           if input or layout geometry is invalid, or the diagram contains a page link
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public DrawioExport export(DiagramData diagram) {
    String xml = toXml(diagram);
    return new DrawioExport(xml, new DrawioXmlWriter().writeFragment(xml));
  }

  /**
   * Eagerly creates editable XML and a URI-safe draw.io fragment for all pages. Each page is laid
   * out once, and the fragment decodes to the exact XML string returned by the pair. Accessors
   * return the generated strings directly. Use {@link #documentToXml} for XML-only export.
   *
   * @param document
   *          non-null document containing captured diagram pages
   * @return two immutable strings describing the same document and page geometry
   * @throws IllegalArgumentException
   *           if the document is null, page preparation fails validation or the engine returns
   *           invalid geometry
   * @throws UnsupportedOperationException
   *           if label placement is enabled but the engine does not support it
   */
  public DrawioExport exportDocument(DrawioDocument document) {
    String xml = documentToXml(document);
    return new DrawioExport(xml, new DrawioXmlWriter().writeFragment(xml));
  }

  private void appendPage(DrawioXmlWriter.DocumentWriter out, String id, String name,
      DefaultDiagram snapshot, boolean documentPage) {
    DefaultDiagram input;
    PreparedDiagram prepared;
    try {
      input = ThemeResolver.resolve(snapshot, theme);
      prepared = sizing == null
          ? null
          : DiagramSizer.prepare(input, options, sizing, edgeLabelSize, PreparedGroup::new);
    }
    catch (IllegalArgumentException error) {
      throw pageError(id, documentPage, error);
    }
    var data = prepared == null ? input : prepared.data();
    Map<String, IconContent> iconContents = prepared == null ? Map.of() : prepared.iconContents();
    if (edgeLabelSize != null) {
      var result = layout.layoutWithEdgeLabels(data, options, edgeLabelSize);
      try {
        if (prepared != null && result != null) {
          PreparedGeometryValidator.validate(prepared, result.geometry(), result.labels());
        }
        out.appendPage(id, name, data, result, iconContents);
      }
      catch (IllegalArgumentException error) {
        throw pageError(id, documentPage, error);
      }
      return;
    }
    var result = layout.layout(data, options);
    try {
      if (prepared != null && result != null) {
        PreparedGeometryValidator.validate(prepared, result, List.of());
      }
      out.appendPage(id, name, data, result, iconContents);
    }
    catch (IllegalArgumentException error) {
      throw pageError(id, documentPage, error);
    }
  }

  private IllegalArgumentException pageError(String id, boolean documentPage,
      IllegalArgumentException error) {
    return documentPage
        ? new IllegalArgumentException("Page '" + id + "': " + error.getMessage(), error)
        : error;
  }

  /**
   * Mutable exporter configuration. Completed exporters retain their settings.
   */
  public static final class Builder {
    private LayoutEngine layout = new ElkLayout();
    private LayoutOptions.Builder options = LayoutOptions.builder();
    private EdgeLabelSize edgeLabelSize;
    private AutoSizeOptions sizing;
    private DiagramTheme theme = Themes.DEFAULT;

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
     * Sets the base appearance for every page before automatic sizing and layout. Omitted styles
     * inherit the theme and explicit property selections are applied on top. Pass
     * {@link Themes#DEFAULT} to restore the default appearance.
     *
     * @param theme
     *          non-null immutable theme
     * @return this builder
     * @throws IllegalArgumentException
     *           if the theme is null
     */
    public Builder theme(DiagramTheme theme) {
      if (theme == null)
        throw new IllegalArgumentException("theme must not be null");
      this.theme = theme;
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
      return new DrawioExporter(layout, options.build(), fallback, sizing, theme);
    }
  }
}
