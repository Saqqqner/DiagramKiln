package io.github.saqqqner.diagramkiln.style;

/**
 * Immutable collection of complete styles for a diagram.
 *
 * @param node
 *          non-null node style
 * @param group
 *          non-null group style
 * @param edge
 *          non-null edge style
 */
public record DiagramTheme(NodeStyle node, GroupStyle group, EdgeStyle edge) {
  /**
   * Creates a theme from three complete styles.
   *
   * @param node
   *          node style
   * @param group
   *          group style
   * @param edge
   *          edge style
   * @throws IllegalArgumentException
   *           if any style is null
   */
  public DiagramTheme {
    if (node == null)
      throw new IllegalArgumentException("node style must not be null");
    if (group == null)
      throw new IllegalArgumentException("group style must not be null");
    if (edge == null)
      throw new IllegalArgumentException("edge style must not be null");
  }

  /**
   * {@return a mutable builder initialized with the library's default styles}
   */
  public static Builder builder() {
    return new Builder();
  }

  /**
   * Mutable theme builder. Each setter replaces a complete style. Completed themes are independent
   * of later changes.
   */
  public static final class Builder {
    private NodeStyle node = NodeStyle.defaults();
    private GroupStyle group = GroupStyle.defaults();
    private EdgeStyle edge = EdgeStyle.defaults();

    private Builder() {
    }

    /**
     * Replaces the complete node style.
     *
     * @param value
     *          non-null node style
     * @return this builder
     */
    public Builder node(NodeStyle value) {
      node = value;
      return this;
    }

    /**
     * Replaces the complete group style.
     *
     * @param value
     *          non-null group style
     * @return this builder
     */
    public Builder group(GroupStyle value) {
      group = value;
      return this;
    }

    /**
     * Replaces the complete edge style.
     *
     * @param value
     *          non-null edge style
     * @return this builder
     */
    public Builder edge(EdgeStyle value) {
      edge = value;
      return this;
    }

    /**
     * Creates an immutable theme from the current styles.
     *
     * @return the theme
     * @throws IllegalArgumentException
     *           if any style is null
     */
    public DiagramTheme build() {
      return new DiagramTheme(node, group, edge);
    }
  }
}
