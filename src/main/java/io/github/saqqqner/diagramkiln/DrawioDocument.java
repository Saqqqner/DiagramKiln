package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.dto.DefaultDiagram;
import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.internal.validation.PageLinks;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * Immutable snapshot of an ordered set of draw.io pages. Each page owns a separate diagram tree.
 */
public final class DrawioDocument {
  private final List<Page> pages;

  private DrawioDocument(List<Page> pages) {
    this.pages = List.copyOf(pages);
  }

  List<Page> pages() {
    return pages;
  }

  record Page(String id, String name, DefaultDiagram data) {
  }

  /**
   * Mutable, single-threaded builder created by {@link Diagrams#document()}. Each build captures
   * the current diagram data independently of earlier builds.
   */
  public static final class Builder {
    private final LinkedHashMap<String, PendingPage> pages = new LinkedHashMap<>();

    Builder() {
    }

    /**
     * Appends a page and retains the diagram reference until {@link #build()}. IDs are compared
     * exactly and titles may repeat. Both values are preserved verbatim.
     *
     * @param id
     *          unique page ID consisting of nonblank XML 1.0 text
     * @param name
     *          tab title consisting of nonblank XML 1.0 text
     * @param diagram
     *          non-null diagram input, which may contain an empty graph
     * @return this builder
     * @throws IllegalArgumentException
     *           for an invalid ID or title, duplicate ID or null diagram
     */
    public Builder page(String id, String name, DiagramData diagram) {
      DiagramValidator.id(id, "page ID");
      String context = "Page '" + id + "'";
      DiagramValidator.id(name, context + " title");
      if (diagram == null) {
        throw new IllegalArgumentException(context + " diagram must not be null");
      }
      if (pages.putIfAbsent(id, new PendingPage(name, diagram)) != null) {
        throw new IllegalArgumentException("Duplicate page ID: " + id);
      }
      return this;
    }

    /**
     * Captures and validates each page in registration order. Graph identifiers and connection
     * endpoints are scoped to their page, including its nested groups. Navigation links resolve by
     * exact ID after all pages are captured. Linked page IDs must be free of tabs and line breaks
     * because draw.io strips those characters when following links. Measurement and layout are
     * deferred to export.
     *
     * @return an immutable document, independent of later builder or input changes
     * @throws IllegalArgumentException
     *           if no pages are registered, a page contains invalid diagram data or a page link has
     *           a missing or unsupported destination ID
     */
    public DrawioDocument build() {
      if (pages.isEmpty()) {
        throw new IllegalArgumentException("A document must contain at least one page");
      }
      var snapshots = new ArrayList<Page>(pages.size());
      for (var entry : pages.entrySet()) {
        String id = entry.getKey();
        PendingPage page = entry.getValue();
        try {
          snapshots.add(new Page(id, page.name(), DiagramValidator.snapshot(page.data())));
        }
        catch (IllegalArgumentException error) {
          throw new IllegalArgumentException("Page '" + id + "': " + error.getMessage(), error);
        }
      }
      var pageIds = pages.keySet();
      for (var page : snapshots) {
        PageLinks.validate(page.data(), page.id(), pageIds);
      }
      return new DrawioDocument(snapshots);
    }

    private record PendingPage(String name, DiagramData data) {
    }
  }
}
