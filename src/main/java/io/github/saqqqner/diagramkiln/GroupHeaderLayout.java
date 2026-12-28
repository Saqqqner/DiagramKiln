package io.github.saqqqner.diagramkiln;

/**
 * A group with an automatically measured header. Layout engines must reserve at least
 * {@link #minimumWidth()} for the group and use the effective height in {@link #groupStyle()}.
 * Children may require a wider group.
 */
public sealed interface GroupHeaderLayout extends DiagramGroup permits PreparedGroup {
  /** {@return the minimum outer group width in pixels, including header padding} */
  double minimumWidth();
}
