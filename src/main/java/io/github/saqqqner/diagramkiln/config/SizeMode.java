package io.github.saqqqner.diagramkiln.config;

/** Controls how automatically measured text determines its element's size. */
public enum SizeMode {
  /** Fit the text using its existing line breaks. */
  FIT_CONTENT,
  /** Fit the text using its existing line breaks and retain the target's baseline size. */
  GROW_ONLY,
  /** Fit the text with additional wrapping at the configured width. */
  WRAP
}
