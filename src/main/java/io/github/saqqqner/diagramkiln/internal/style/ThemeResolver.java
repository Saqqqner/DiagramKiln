package io.github.saqqqner.diagramkiln.internal.style;

import io.github.saqqqner.diagramkiln.DiagramData;
import io.github.saqqqner.diagramkiln.DiagramEdge;
import io.github.saqqqner.diagramkiln.DiagramGroup;
import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.EdgeWithOverrides;
import io.github.saqqqner.diagramkiln.GroupWithOverrides;
import io.github.saqqqner.diagramkiln.LayoutDiagramNode;
import io.github.saqqqner.diagramkiln.NodeWithOverrides;
import io.github.saqqqner.diagramkiln.SizedDiagramEdge;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.dto.DefaultEdge;
import io.github.saqqqner.diagramkiln.dto.DefaultGroup;
import io.github.saqqqner.diagramkiln.dto.DefaultNode;
import io.github.saqqqner.diagramkiln.dto.LayoutNode;
import io.github.saqqqner.diagramkiln.dto.SizedEdge;
import io.github.saqqqner.diagramkiln.dto.SizedLayoutNode;
import io.github.saqqqner.diagramkiln.dto.SizedNode;
import io.github.saqqqner.diagramkiln.style.DiagramTheme;
import io.github.saqqqner.diagramkiln.style.Themes;

/** Resolves styles in a validated, theme-neutral page snapshot. */
public final class ThemeResolver {
  private ThemeResolver() {
  }

  /**
   * Builds a page tree with complete styles for measurement, layout and serialization.
   *
   * @param snapshot
   *          validated, immutable page input before automatic sizing
   * @param theme
   *          base appearance for every element in the page
   * @return the page with styles resolved in their original containers
   * @throws IllegalArgumentException
   *           if the theme is null
   */
  public static DefaultDiagram resolve(DefaultDiagram snapshot, DiagramTheme theme) {
    if (theme == null)
      throw new IllegalArgumentException("theme must not be null");
    return resolveDiagram(snapshot, theme);
  }

  private static DefaultDiagram resolveDiagram(DiagramData diagram, DiagramTheme theme) {
    var nodes = diagram.nodes().stream().map(node -> resolveNode(node, theme)).toList();
    var edges = diagram.edges().stream().map(edge -> resolveEdge(edge, theme)).toList();
    return new DefaultDiagram(diagram.sectionName(), nodes, edges);
  }

  private static DiagramNode resolveNode(DiagramNode node, DiagramTheme theme) {
    if (node instanceof DiagramGroup group)
      return resolveGroup(group, theme);

    var style = node instanceof NodeWithOverrides selected
        ? selected.nodeOverrides().applyTo(theme.node())
        : inheritDefault(node.style(), Themes.DEFAULT.node(), theme.node());
    var size = node instanceof SizedDiagramNode sized ? sized.size() : null;
    var layout = node instanceof LayoutDiagramNode configured ? configured.layout() : null;
    DiagramNode replacement;
    if (size == null) {
      replacement = layout == null
          ? new DefaultNode(node.id(), node.label(), style)
          : new LayoutNode(node.id(), node.label(), style, layout);
    }
    else {
      replacement = layout == null
          ? new SizedNode(node.id(), node.label(), style, size)
          : new SizedLayoutNode(node.id(), node.label(), style, size, layout);
    }
    return LeafFeatures.copy(node, replacement);
  }

  private static DefaultGroup resolveGroup(DiagramGroup group, DiagramTheme theme) {
    var style = group instanceof GroupWithOverrides selected
        ? selected.groupOverrides().applyTo(theme.group())
        : inheritDefault(group.groupStyle(), Themes.DEFAULT.group(), theme.group());
    var children = resolveDiagram(group.diagram(), theme);
    return new DefaultGroup(group.id(), group.label(), children, style);
  }

  private static DiagramEdge resolveEdge(DiagramEdge edge, DiagramTheme theme) {
    var style = edge instanceof EdgeWithOverrides selected
        ? selected.edgeOverrides().applyTo(theme.edge())
        : inheritDefault(edge.style(), Themes.DEFAULT.edge(), theme.edge());
    DiagramEdge replacement = edge instanceof SizedDiagramEdge sized
        ? new SizedEdge(edge.sourceId(), edge.targetId(), edge.label(), style, sized.labelSize())
        : new DefaultEdge(edge.sourceId(), edge.targetId(), edge.label(), style);
    return EdgeFeatures.copy(edge, replacement);
  }

  private static <S> S inheritDefault(S style, S defaultStyle, S themeStyle) {
    return style.equals(defaultStyle) ? themeStyle : style;
  }
}
