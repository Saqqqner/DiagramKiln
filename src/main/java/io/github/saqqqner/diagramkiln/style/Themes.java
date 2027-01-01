package io.github.saqqqner.diagramkiln.style;

/**
 * Reusable appearance presets for diagrams.
 */
public final class Themes {
  /** The library's default node, group and edge styles. */
  public static final DiagramTheme DEFAULT = DiagramTheme.builder().build();

  /** White nodes with slate outlines and light group headers. */
  public static final DiagramTheme MINIMAL = DiagramTheme.builder()
      .node(NodeStyle.builder().strokeColor("#94A3B8").fontColor("#334155").build())
      .group(GroupStyle.builder().fillColor("#F8FAFC").strokeColor("#CBD5E1").fontColor("#334155")
          .build())
      .edge(EdgeStyle.builder().strokeColor("#64748B").fontColor("#334155").build()).build();

  /** Blue accents with rounded nodes and edges and bold group titles. */
  public static final DiagramTheme MODERN = DiagramTheme.builder()
      .node(NodeStyle.builder().fillColor("#EFF6FF").strokeColor("#2563EB").fontColor("#172554")
          .rounded(true).build())
      .group(GroupStyle.builder().fillColor("#DBEAFE").strokeColor("#1D4ED8").fontColor("#172554")
          .bold(true).build())
      .edge(EdgeStyle.builder().strokeColor("#2563EB").fontColor("#1E3A8A").rounded(true).build())
      .build();

  /** Pink and lavender accents with rounded nodes and edges. */
  public static final DiagramTheme PASTEL = DiagramTheme.builder()
      .node(NodeStyle.builder().fillColor("#FCE7F3").strokeColor("#BE5988").fontColor("#44264D")
          .rounded(true).build())
      .group(GroupStyle.builder().fillColor("#EDE9FE").strokeColor("#8B75C0").fontColor("#44264D")
          .build())
      .edge(EdgeStyle.builder().strokeColor("#80639D").fontColor("#56366E").rounded(true).build())
      .build();

  /** Dark slate shapes with light text and dark edge labels for a light page background. */
  public static final DiagramTheme DARK = DiagramTheme.builder()
      .node(NodeStyle.builder().fillColor("#1E293B").strokeColor("#64748B").fontColor("#F8FAFC")
          .build())
      .group(GroupStyle.builder().fillColor("#0F172A").strokeColor("#475569").fontColor("#F8FAFC")
          .bold(true).build())
      .edge(EdgeStyle.builder().strokeColor("#475569").fontColor("#334155").build()).build();

  /** Grayscale fills and outlines with bold group titles. */
  public static final DiagramTheme MONOCHROME = DiagramTheme.builder()
      .node(NodeStyle.builder().fillColor("#F5F5F5").strokeColor("#262626").fontColor("#171717")
          .build())
      .group(GroupStyle.builder().fillColor("#E5E5E5").strokeColor("#404040").fontColor("#171717")
          .bold(true).build())
      .edge(EdgeStyle.builder().strokeColor("#404040").fontColor("#262626").build()).build();

  private Themes() {
  }
}
