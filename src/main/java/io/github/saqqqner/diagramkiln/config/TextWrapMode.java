package io.github.saqqqner.diagramkiln.config;

/** Controls how automatic line breaks are represented in draw.io. */
public enum TextWrapMode {
  /** Insert line breaks into the exported label. */
  EXPLICIT,
  /** Preserve label text and let draw.io reflow it on a best-effort basis. */
  DRAWIO
}
