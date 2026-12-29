package io.github.saqqqner.diagramkiln.internal.style;

import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.LayoutDiagramNode;
import io.github.saqqqner.diagramkiln.NodePresentation;
import io.github.saqqqner.diagramkiln.NodeWithOverrides;
import io.github.saqqqner.diagramkiln.NodeWithPresentation;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;

/** Carries immutable presentation across replacements of leaf snapshots. */
public final class LeafFeatures {
  private LeafFeatures() {
  }

  /**
   * Attaches presentation to an immutable leaf while preserving its style and optional interfaces.
   *
   * @param base
   *          immutable leaf supplying appearance, label and geometry options
   * @param value
   *          validated, non-null presentation to attach
   * @return the leaf with the supplied presentation
   */
  public static DiagramNode attach(DiagramNode base, NodePresentation value) {
    boolean sized = base instanceof SizedDiagramNode;
    boolean layout = base instanceof LayoutDiagramNode;
    if (base instanceof NodeWithOverrides) {
      if (sized)
        return layout ? new SelectedSizedLayout(base, value) : new SelectedSized(base, value);
      return layout ? new SelectedLayout(base, value) : new Selected(base, value);
    }
    if (sized)
      return layout ? new SizedLayout(base, value) : new Sized(base, value);
    return layout ? new Layout(base, value) : new Plain(base, value);
  }

  /**
   * Transfers presentation to an immutable replacement using the replacement's capabilities.
   *
   * @param source
   *          captured leaf supplying its presentation, if any
   * @param replacement
   *          immutable leaf supplying all other properties
   * @return the replacement with the source presentation, or the replacement itself if absent
   */
  public static DiagramNode copy(DiagramNode source, DiagramNode replacement) {
    return source instanceof NodeWithPresentation presented
        ? attach(replacement, presented.presentation())
        : replacement;
  }

  private interface PresentedLeaf extends NodeWithPresentation {
    DiagramNode base();

    @Override
    default String id() {
      return base().id();
    }

    @Override
    default String label() {
      return base().label();
    }

    @Override
    default NodeStyle style() {
      return base().style();
    }
  }

  // The factory chooses each adapter only when the base implements the delegated capability.
  private interface WithSize extends PresentedLeaf, SizedDiagramNode {
    @Override
    default NodeSize size() {
      return ((SizedDiagramNode) base()).size();
    }
  }

  private interface WithLayout extends PresentedLeaf, LayoutDiagramNode {
    @Override
    default NodeLayout layout() {
      return ((LayoutDiagramNode) base()).layout();
    }
  }

  private interface WithSelection extends PresentedLeaf, NodeWithOverrides {
    @Override
    default NodeStyleOverrides nodeOverrides() {
      return ((NodeWithOverrides) base()).nodeOverrides();
    }

    @Override
    default NodeStyle style() {
      return PresentedLeaf.super.style();
    }
  }

  private record Plain(DiagramNode base, NodePresentation presentation) implements PresentedLeaf {
  }

  private record Sized(DiagramNode base, NodePresentation presentation) implements WithSize {
  }

  private record Layout(DiagramNode base, NodePresentation presentation) implements WithLayout {
  }

  private record SizedLayout(DiagramNode base,
      NodePresentation presentation) implements WithSize, WithLayout {
  }

  private record Selected(DiagramNode base,
      NodePresentation presentation) implements WithSelection {
  }

  private record SelectedSized(DiagramNode base,
      NodePresentation presentation) implements WithSelection, WithSize {
  }

  private record SelectedLayout(DiagramNode base,
      NodePresentation presentation) implements WithSelection, WithLayout {
  }

  private record SelectedSizedLayout(DiagramNode base,
      NodePresentation presentation) implements WithSelection, WithSize, WithLayout {
  }
}
