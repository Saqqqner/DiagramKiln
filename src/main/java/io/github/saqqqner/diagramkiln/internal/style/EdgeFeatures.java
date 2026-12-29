package io.github.saqqqner.diagramkiln.internal.style;

import io.github.saqqqner.diagramkiln.DiagramEdge;
import io.github.saqqqner.diagramkiln.EdgeWithOverrides;
import io.github.saqqqner.diagramkiln.EdgeWithPorts;
import io.github.saqqqner.diagramkiln.SizedDiagramEdge;
import io.github.saqqqner.diagramkiln.config.Anchor;
import io.github.saqqqner.diagramkiln.dto.EdgeLabelSize;
import io.github.saqqqner.diagramkiln.style.EdgeStyle;
import io.github.saqqqner.diagramkiln.style.EdgeStyleOverrides;

/** Carries immutable endpoint selections across replacements of edge snapshots. */
public final class EdgeFeatures {
  private EdgeFeatures() {
  }

  /**
   * Attaches selections while preserving the edge's identity, style and optional label size.
   *
   * @param base
   *          immutable edge supplying all other properties
   * @param source
   *          validated, non-null selection for the source endpoint
   * @param target
   *          validated, non-null selection for the target endpoint
   * @return the edge with the supplied endpoint selections
   */
  public static DiagramEdge attach(DiagramEdge base, Anchor source, Anchor target) {
    boolean sized = base instanceof SizedDiagramEdge;
    if (base instanceof EdgeWithOverrides)
      return sized ? new SelectedSized(base, source, target) : new Selected(base, source, target);
    return sized ? new Sized(base, source, target) : new Plain(base, source, target);
  }

  /**
   * Transfers endpoint selections using the replacement's other properties.
   *
   * @param source
   *          captured edge supplying its selections when present
   * @param replacement
   *          immutable edge supplying all other properties
   * @return the replacement with the supplied selections, or the replacement itself if absent
   */
  public static DiagramEdge copy(DiagramEdge source, DiagramEdge replacement) {
    return source instanceof EdgeWithPorts anchored
        ? attach(replacement, anchored.sourceAnchor(), anchored.targetAnchor())
        : replacement;
  }

  private interface AnchoredEdge extends EdgeWithPorts {
    DiagramEdge base();

    @Override
    default String sourceId() {
      return base().sourceId();
    }

    @Override
    default String targetId() {
      return base().targetId();
    }

    @Override
    default String label() {
      return base().label();
    }

    @Override
    default EdgeStyle style() {
      return base().style();
    }
  }

  private interface WithSize extends AnchoredEdge, SizedDiagramEdge {
    @Override
    default EdgeLabelSize labelSize() {
      return ((SizedDiagramEdge) base()).labelSize();
    }
  }

  private interface WithSelection extends AnchoredEdge, EdgeWithOverrides {
    @Override
    default EdgeStyleOverrides edgeOverrides() {
      return ((EdgeWithOverrides) base()).edgeOverrides();
    }

    @Override
    default EdgeStyle style() {
      return AnchoredEdge.super.style();
    }
  }

  private record Plain(DiagramEdge base, Anchor sourceAnchor,
      Anchor targetAnchor) implements AnchoredEdge {
  }

  private record Sized(DiagramEdge base, Anchor sourceAnchor,
      Anchor targetAnchor) implements WithSize {
  }

  private record Selected(DiagramEdge base, Anchor sourceAnchor,
      Anchor targetAnchor) implements WithSelection {
  }

  private record SelectedSized(DiagramEdge base, Anchor sourceAnchor,
      Anchor targetAnchor) implements WithSelection, WithSize {
  }
}
