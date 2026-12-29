package io.github.saqqqner.diagramkiln;

import io.github.saqqqner.diagramkiln.internal.validation.DiagramValidator;
import io.github.saqqqner.diagramkiln.style.Icons;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Optional;

/**
 * Immutable leaf-node presentation with an optional navigation destination, plain-text tooltip and
 * built-in icon. A navigation destination is either a web link or a document page ID.
 */
public final class NodePresentation {
  private final String link;
  private final String pageId;
  private final String tooltip;
  private final Icons icon;

  private NodePresentation(Builder builder) {
    link = builder.link;
    pageId = builder.pageId;
    tooltip = builder.tooltip;
    icon = builder.icon;
  }

  /** {@return a builder with no presentation properties selected} */
  public static Builder builder() {
    return new Builder();
  }

  /** {@return the external URI in its original spelling, if selected} */
  public Optional<String> link() {
    return Optional.ofNullable(link);
  }

  /** {@return the exact destination page ID, if selected} */
  public Optional<String> pageId() {
    return Optional.ofNullable(pageId);
  }

  /** {@return the plain-text tooltip, if selected} */
  public Optional<String> tooltip() {
    return Optional.ofNullable(tooltip);
  }

  /** {@return the built-in icon, if selected} */
  public Optional<Icons> icon() {
    return Optional.ofNullable(icon);
  }

  /**
   * Mutable builder for leaf-node presentation. Each valid assignment replaces a prior value of the
   * same kind. A rejected assignment keeps the builder's existing values.
   */
  public static final class Builder {
    private String link;
    private String pageId;
    private String tooltip;
    private Icons icon;

    private Builder() {
    }

    /**
     * Sets an external navigation destination. The URI is checked locally and preserved verbatim.
     *
     * @param uri
     *          absolute HTTP or HTTPS URI with a host, free of credentials, raw whitespace, control
     *          characters and backslashes
     * @return this builder
     * @throws IllegalArgumentException
     *           if the URI is invalid or a page destination has already been selected
     */
    public Builder link(String uri) {
      if (pageId != null) {
        throw new IllegalArgumentException("A page destination is already selected");
      }
      validateLink(uri);
      link = uri;
      return this;
    }

    /**
     * Sets a document page destination. The ID is preserved verbatim and resolved when the document
     * is built.
     *
     * @param id
     *          exact page ID consisting of nonblank XML 1.0 text
     * @return this builder
     * @throws IllegalArgumentException
     *           if the ID is invalid or an external destination has already been selected
     */
    public Builder linkToPage(String id) {
      if (link != null) {
        throw new IllegalArgumentException("An external destination is already selected");
      }
      pageId = DiagramValidator.id(id, "page ID");
      return this;
    }

    /**
     * Sets a plain-text tooltip, preserving line breaks and literal markup characters.
     *
     * @param text
     *          nonblank XML 1.0 text
     * @return this builder
     * @throws IllegalArgumentException
     *           if the text is null, blank or contains a character forbidden in XML 1.0
     */
    public Builder tooltip(String text) {
      tooltip = DiagramValidator.id(text, "tooltip");
      return this;
    }

    /**
     * Sets the built-in icon for the leaf.
     *
     * @param value
     *          icon to display
     * @return this builder
     * @throws IllegalArgumentException
     *           if the icon is null
     */
    public Builder icon(Icons value) {
      if (value == null) {
        throw new IllegalArgumentException("icon must not be null");
      }
      icon = value;
      return this;
    }

    /** {@return an immutable snapshot independent of later builder changes} */
    public NodePresentation build() {
      return new NodePresentation(this);
    }

    private void validateLink(String value) {
      DiagramValidator.id(value, "link");
      if (value.codePoints().anyMatch(c -> c == '\\' || Character.isWhitespace(c)
          || Character.isSpaceChar(c) || Character.isISOControl(c))) {
        throw new IllegalArgumentException(
            "link must be free of raw whitespace, control characters and backslashes");
      }
      try {
        URI uri = new URI(value);
        String scheme = uri.getScheme();
        if ((!"http".equalsIgnoreCase(scheme) && !"https".equalsIgnoreCase(scheme))
            || uri.getHost() == null || uri.getRawUserInfo() != null) {
          throw new IllegalArgumentException(
              "link must be an absolute HTTP or HTTPS URI with a host and no credentials");
        }
      }
      catch (URISyntaxException error) {
        throw new IllegalArgumentException("link must be a valid URI", error);
      }
    }
  }
}
