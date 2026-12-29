package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultEdge;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.internal.style.OverrideSnapshots;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Single-threaded diagram builder with synchronous callbacks. Each callback's configuration is
 * captured on return. A callback that throws prevents registration of its element and the exception
 * propagates to the caller. Style properties omitted by a callback inherit the exporter theme.
 */
public final class FluentDiagramBuilder {
  private final String sectionName;
  private final List<DiagramNode> nodes = new ArrayList<>();
  private final List<DiagramEdge> edges = new ArrayList<>();

  FluentDiagramBuilder(String sectionName) {
    this.sectionName = sectionName;
  }

  /**
   * Adds a leaf that inherits the theme's node style.
   *
   * @param id
   *          globally unique node ID
   * @param label
   *          plain-text node label
   * @return this builder
   */
  public FluentDiagramBuilder node(String id, String label) {
    nodes.add(new DefaultNode(id, label));
    return this;
  }

  /**
   * Adds a leaf using options captured immediately after configuration.
   *
   * @param id
   *          globally unique node ID
   * @param label
   *          plain-text node label
   * @param configure
   *          non-null callback for setting appearance, size, layout or presentation
   * @return this builder
   * @throws IllegalArgumentException
   *           if the callback is null or the options are invalid
   */
  public FluentDiagramBuilder node(String id, String label, Consumer<NodeOptions> configure) {
    if (configure == null)
      throw new IllegalArgumentException("node configuration must not be null");
    var options = new NodeOptions();
    configure.accept(options);
    nodes.add(options.freeze(id, label));
    return this;
  }

  /**
   * Adds an unlabeled connection that inherits the theme's edge style.
   *
   * @param source
   *          global source ID
   * @param target
   *          global target ID
   * @return this builder
   */
  public FluentDiagramBuilder edge(String source, String target) {
    edges.add(new DefaultEdge(source, target, ""));
    return this;
  }

  /**
   * Adds a connection using options captured immediately after configuration. The label defaults to
   * empty, and endpoints resolve at build time.
   *
   * @param source
   *          global source ID
   * @param target
   *          global target ID
   * @param configure
   *          non-null callback for setting appearance or label properties
   * @return this builder
   * @throws IllegalArgumentException
   *           if the callback is null or the options are invalid
   */
  public FluentDiagramBuilder edge(String source, String target, Consumer<EdgeOptions> configure) {
    if (configure == null)
      throw new IllegalArgumentException("edge configuration must not be null");
    var options = new EdgeOptions();
    configure.accept(options);
    edges.add(options.freeze(source, target));
    return this;
  }

  /**
   * Adds a nested container that inherits the theme's group style.
   *
   * @param id
   *          globally unique group ID
   * @param title
   *          plain-text container title
   * @param contents
   *          non-null callback for describing children and their connections
   * @return this builder
   * @throws IllegalArgumentException
   *           if the callback is null
   */
  public FluentDiagramBuilder group(String id, String title,
      Consumer<FluentDiagramBuilder> contents) {
    if (contents == null)
      throw new IllegalArgumentException("group contents must not be null");
    nodes.add(new DefaultGroup(id, freezeContents(title, contents)));
    return this;
  }

  /**
   * Adds a nested container with selected style properties. The container's options are captured
   * before the contents callback runs. Connections inside the container may reference any node or
   * group in the completed diagram.
   *
   * @param id
   *          globally unique group ID
   * @param title
   *          plain-text container title
   * @param configure
   *          non-null callback for setting container appearance
   * @param contents
   *          non-null callback for describing children and their connections
   * @return this builder
   * @throws IllegalArgumentException
   *           if either callback is null or the options are invalid
   */
  public FluentDiagramBuilder group(String id, String title, Consumer<GroupOptions> configure,
      Consumer<FluentDiagramBuilder> contents) {
    if (configure == null || contents == null)
      throw new IllegalArgumentException("group configuration and contents must not be null");
    var options = new GroupOptions();
    configure.accept(options);
    var overrides = options.freeze();
    nodes.add(OverrideSnapshots.group(id, title, freezeContents(title, contents), overrides));
    return this;
  }

  /**
   * Validates the complete diagram tree, including global IDs and connection endpoints. Forward and
   * cross-group endpoints are allowed.
   *
   * @return an immutable diagram independent of later builder changes
   * @throws IllegalArgumentException
   *           if graph data is invalid, an ID is duplicated or an endpoint is missing
   */
  public DiagramData build() {
    return DiagramValidator.snapshot(raw());
  }

  private DefaultDiagram freezeContents(String title, Consumer<FluentDiagramBuilder> contents) {
    var child = new FluentDiagramBuilder(title);
    contents.accept(child);
    return child.raw();
  }

  private DefaultDiagram raw() {
    return new DefaultDiagram(sectionName, nodes, edges);
  }
}
