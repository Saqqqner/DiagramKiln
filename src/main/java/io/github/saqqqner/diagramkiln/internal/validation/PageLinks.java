package io.github.saqqqner.diagramkiln.internal.validation;

import io.github.saqqqner.diagramkiln.NodeWithPresentation;
import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import java.util.Set;

/**
 * Validates native page navigation against a complete document's page IDs.
 */
public final class PageLinks {
  private PageLinks() {
  }

  /**
   * Checks the destination of every page link in the captured tree.
   *
   * @param data
   *          immutable diagram snapshot
   * @param pageId
   *          ID of the source page, or null for a standalone diagram
   * @param ids
   *          exact document page IDs, or an empty set for a standalone diagram
   * @throws IllegalArgumentException
   *           if a link requires a document, its page is absent or draw.io strips part of its ID
   */
  public static void validate(DefaultDiagram data, String pageId, Set<String> ids) {
    for (var node : new DiagramIndex(data).nodes()) {
      if (node instanceof NodeWithPresentation decorated) {
        String target = decorated.presentation().pageId().orElse(null);
        if (target != null) {
          validateTarget(node.id(), pageId, target, ids);
        }
      }
    }
  }

  private static void validateTarget(String nodeId, String pageId, String target, Set<String> ids) {
    String link = "Node '" + nodeId + "' links to page '" + target + "'";
    if (pageId == null) {
      throw new IllegalArgumentException(link + " and requires a draw.io document");
    }
    String source = "Page '" + pageId + "': ";
    if (!ids.contains(target)) {
      throw new IllegalArgumentException(source + link + ", which does not exist in the document");
    }
    // The draw.io cell link reader removes these characters before resolving the ID.
    if (target.indexOf('\t') >= 0 || target.indexOf('\r') >= 0 || target.indexOf('\n') >= 0) {
      throw new IllegalArgumentException(
          source + link + ", but draw.io strips tabs and line breaks from page links");
    }
  }
}
