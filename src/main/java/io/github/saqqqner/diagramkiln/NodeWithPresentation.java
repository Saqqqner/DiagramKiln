package io.github.saqqqner.diagramkiln;

/**
 * A leaf node with optional navigation, a tooltip or an icon. Diagram capture reads the
 * presentation once per occurrence.
 */
public interface NodeWithPresentation extends DiagramNode {
  /** {@return the immutable presentation for this leaf, never null} */
  NodePresentation presentation();
}
