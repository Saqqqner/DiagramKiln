package io.github.saqqqner.diagramkiln.internal.style;

import io.github.saqqqner.diagramkiln.DiagramNode;
import io.github.saqqqner.diagramkiln.LayoutDiagramNode;
import io.github.saqqqner.diagramkiln.NodePresentation;
import io.github.saqqqner.diagramkiln.NodeWithOverrides;
import io.github.saqqqner.diagramkiln.NodeWithPorts;
import io.github.saqqqner.diagramkiln.NodeWithPresentation;
import io.github.saqqqner.diagramkiln.SizedDiagramNode;
import io.github.saqqqner.diagramkiln.config.NodeLayout;
import io.github.saqqqner.diagramkiln.config.Port;
import io.github.saqqqner.diagramkiln.dto.NodeSize;
import io.github.saqqqner.diagramkiln.style.NodeStyle;
import io.github.saqqqner.diagramkiln.style.NodeStyleOverrides;

import java.util.List;

/** Carries immutable presentation and port declarations across replacements of leaf snapshots. */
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
    return base instanceof NodeWithPorts ported
        ? presentedWithPorts(base, value, ported.ports())
        : presented(base, value);
  }

  /**
   * Attaches ordered port declarations to an immutable leaf while preserving its capabilities.
   *
   * @param base
   *          immutable leaf supplying appearance, label and geometry options
   * @param ports
   *          validated, non-null declarations in declaration order
   * @return the leaf with an immutable list of the supplied declarations
   */
  public static DiagramNode withPorts(DiagramNode base, List<Port> ports) {
    var declarations = List.copyOf(ports);
    return base instanceof NodeWithPresentation presented
        ? presentedWithPorts(base, presented.presentation(), declarations)
        : ported(base, declarations);
  }

  /**
   * Transfers presentation and declarations using the replacement's other capabilities.
   *
   * @param source
   *          captured leaf supplying its presentation and ports when present
   * @param replacement
   *          immutable leaf supplying all other properties
   * @return the replacement with the supplied features, or the replacement itself if absent
   */
  public static DiagramNode copy(DiagramNode source, DiagramNode replacement) {
    if (source instanceof NodeWithPorts ported) {
      var ports = ported.ports();
      return source instanceof NodeWithPresentation presented
          ? presentedWithPorts(replacement, presented.presentation(), ports)
          : ported(replacement, ports);
    }
    return source instanceof NodeWithPresentation presented
        ? attach(replacement, presented.presentation())
        : replacement;
  }

  private static DiagramNode presented(DiagramNode base, NodePresentation value) {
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

  private static DiagramNode ported(DiagramNode base, List<Port> ports) {
    boolean sized = base instanceof SizedDiagramNode;
    boolean layout = base instanceof LayoutDiagramNode;
    if (base instanceof NodeWithOverrides) {
      if (sized)
        return layout
            ? new PortSelectedSizedLayout(base, ports)
            : new PortSelectedSized(base, ports);
      return layout ? new PortSelectedLayout(base, ports) : new PortSelected(base, ports);
    }
    if (sized)
      return layout ? new PortSizedLayout(base, ports) : new PortSized(base, ports);
    return layout ? new PortLayout(base, ports) : new PortPlain(base, ports);
  }

  private static DiagramNode presentedWithPorts(DiagramNode base, NodePresentation value,
      List<Port> ports) {
    if (base instanceof Leaf attached)
      base = attached.base();
    boolean sized = base instanceof SizedDiagramNode;
    boolean layout = base instanceof LayoutDiagramNode;
    if (base instanceof NodeWithOverrides) {
      if (sized)
        return layout
            ? new PresentedPortSelectedSizedLayout(base, value, ports)
            : new PresentedPortSelectedSized(base, value, ports);
      return layout
          ? new PresentedPortSelectedLayout(base, value, ports)
          : new PresentedPortSelected(base, value, ports);
    }
    if (sized)
      return layout
          ? new PresentedPortSizedLayout(base, value, ports)
          : new PresentedPortSized(base, value, ports);
    return layout
        ? new PresentedPortLayout(base, value, ports)
        : new PresentedPortPlain(base, value, ports);
  }

  private interface Leaf extends DiagramNode {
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

  private interface PresentedLeaf extends Leaf, NodeWithPresentation {
  }

  private interface PortedLeaf extends Leaf, NodeWithPorts {
  }

  // The factory chooses each adapter only when the base implements the delegated capability.
  private interface WithSize extends Leaf, SizedDiagramNode {
    @Override
    default NodeSize size() {
      return ((SizedDiagramNode) base()).size();
    }
  }

  private interface WithLayout extends Leaf, LayoutDiagramNode {
    @Override
    default NodeLayout layout() {
      return ((LayoutDiagramNode) base()).layout();
    }
  }

  private interface WithSelection extends Leaf, NodeWithOverrides {
    @Override
    default NodeStyleOverrides nodeOverrides() {
      return ((NodeWithOverrides) base()).nodeOverrides();
    }

    @Override
    default NodeStyle style() {
      return Leaf.super.style();
    }
  }

  private record Plain(DiagramNode base, NodePresentation presentation) implements PresentedLeaf {
  }

  private record Sized(DiagramNode base,
      NodePresentation presentation) implements PresentedLeaf, WithSize {
  }

  private record Layout(DiagramNode base,
      NodePresentation presentation) implements PresentedLeaf, WithLayout {
  }

  private record SizedLayout(DiagramNode base,
      NodePresentation presentation) implements PresentedLeaf, WithSize, WithLayout {
  }

  private record Selected(DiagramNode base,
      NodePresentation presentation) implements PresentedLeaf, WithSelection {
  }

  private record SelectedSized(DiagramNode base,
      NodePresentation presentation) implements PresentedLeaf, WithSelection, WithSize {
  }

  private record SelectedLayout(DiagramNode base,
      NodePresentation presentation) implements PresentedLeaf, WithSelection, WithLayout {
  }

  private record SelectedSizedLayout(DiagramNode base,
      NodePresentation presentation) implements PresentedLeaf, WithSelection, WithSize, WithLayout {
  }

  private record PortPlain(DiagramNode base, List<Port> ports) implements PortedLeaf {
  }

  private record PortSized(DiagramNode base, List<Port> ports) implements PortedLeaf, WithSize {
  }

  private record PortLayout(DiagramNode base, List<Port> ports) implements PortedLeaf, WithLayout {
  }

  private record PortSizedLayout(DiagramNode base,
      List<Port> ports) implements PortedLeaf, WithSize, WithLayout {
  }

  private record PortSelected(DiagramNode base,
      List<Port> ports) implements PortedLeaf, WithSelection {
  }

  private record PortSelectedSized(DiagramNode base,
      List<Port> ports) implements PortedLeaf, WithSelection, WithSize {
  }

  private record PortSelectedLayout(DiagramNode base,
      List<Port> ports) implements PortedLeaf, WithSelection, WithLayout {
  }

  private record PortSelectedSizedLayout(DiagramNode base,
      List<Port> ports) implements PortedLeaf, WithSelection, WithSize, WithLayout {
  }

  private interface PresentedPortedLeaf extends PresentedLeaf, PortedLeaf {
  }

  private record PresentedPortPlain(DiagramNode base, NodePresentation presentation,
      List<Port> ports) implements PresentedPortedLeaf {
  }

  private record PresentedPortSized(DiagramNode base, NodePresentation presentation,
      List<Port> ports) implements PresentedPortedLeaf, WithSize {
  }

  private record PresentedPortLayout(DiagramNode base, NodePresentation presentation,
      List<Port> ports) implements PresentedPortedLeaf, WithLayout {
  }

  private record PresentedPortSizedLayout(DiagramNode base, NodePresentation presentation,
      List<Port> ports) implements PresentedPortedLeaf, WithSize, WithLayout {
  }

  private record PresentedPortSelected(DiagramNode base, NodePresentation presentation,
      List<Port> ports) implements PresentedPortedLeaf, WithSelection {
  }

  private record PresentedPortSelectedSized(DiagramNode base, NodePresentation presentation,
      List<Port> ports) implements PresentedPortedLeaf, WithSelection, WithSize {
  }

  private record PresentedPortSelectedLayout(DiagramNode base, NodePresentation presentation,
      List<Port> ports) implements PresentedPortedLeaf, WithSelection, WithLayout {
  }

  private record PresentedPortSelectedSizedLayout(DiagramNode base, NodePresentation presentation,
      List<Port> ports) implements PresentedPortedLeaf, WithSelection, WithSize, WithLayout {
  }
}
