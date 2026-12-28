package io.github.saqqqner.diagramkiln.config;

import java.util.Objects;

/** Immutable automatic sizing policy for a single target, with dimensions in pixels. */
public final class TargetSizeOptions {

  private final SizeMode mode;
  private final TextWrapMode wrapMode;
  private final double minWidth;
  private final double minHeight;
  private final double maxWidth;
  private final double padding;

  private TargetSizeOptions(Builder builder) {
    mode = builder.mode;
    wrapMode = builder.wrapMode;
    double defaultMinWidth = mode == SizeMode.WRAP ? builder.defaultMinWidth : 1;
    double defaultMinHeight = mode == SizeMode.WRAP ? builder.defaultMinHeight : 1;
    minWidth = builder.minWidth != null ? builder.minWidth : defaultMinWidth;
    minHeight = builder.minHeight != null ? builder.minHeight : defaultMinHeight;
    maxWidth = builder.maxWidth;
    padding = builder.padding;
    if (mode == SizeMode.WRAP && (maxWidth < minWidth || maxWidth <= 2 * padding)) {
      throw new IllegalArgumentException(
          "maxWidth must be at least minWidth and greater than twice padding in WRAP mode");
    }
  }

  /** {@return the sizing mode} */
  public SizeMode mode() {
    return mode;
  }

  /** {@return how additional line breaks are represented when wrapping} */
  public TextWrapMode wrapMode() {
    return wrapMode;
  }

  /** {@return the configured minimum width in pixels} */
  public double minWidth() {
    return minWidth;
  }

  /** {@return the configured minimum height in pixels} */
  public double minHeight() {
    return minHeight;
  }

  /** {@return the width cap in pixels, applied only in WRAP mode} */
  public double maxWidth() {
    return maxWidth;
  }

  /** {@return the padding on each side in pixels} */
  public double padding() {
    return padding;
  }

  /** Configures a sizing target in an {@link AutoSizeOptions.Builder} callback. */
  public static final class Builder {

    private final double defaultMinWidth;
    private final double defaultMinHeight;
    private SizeMode mode = SizeMode.WRAP;
    private TextWrapMode wrapMode = TextWrapMode.EXPLICIT;
    private Double minWidth;
    private Double minHeight;
    private double maxWidth;
    private double padding;

    Builder(double defaultMinWidth, double defaultMinHeight, double maxWidth, double padding) {
      this.defaultMinWidth = defaultMinWidth;
      this.defaultMinHeight = defaultMinHeight;
      this.maxWidth = maxWidth;
      this.padding = padding;
    }

    /**
     * Sets the sizing mode.
     *
     * @param mode
     *          non-null mode
     * @return this builder
     */
    public Builder mode(SizeMode mode) {
      this.mode = Objects.requireNonNull(mode, "mode");
      return this;
    }

    /**
     * Sets how additional line breaks are represented when wrapping.
     *
     * @param wrapMode
     *          non-null wrap mode
     * @return this builder
     */
    public Builder wrapMode(TextWrapMode wrapMode) {
      this.wrapMode = Objects.requireNonNull(wrapMode, "wrapMode");
      return this;
    }

    /**
     * Sets the minimum width.
     *
     * @param minWidth
     *          finite positive width in pixels
     * @return this builder
     */
    public Builder minWidth(double minWidth) {
      this.minWidth = positiveDimension(minWidth, "minWidth");
      return this;
    }

    /**
     * Sets the minimum height.
     *
     * @param minHeight
     *          finite positive height in pixels
     * @return this builder
     */
    public Builder minHeight(double minHeight) {
      this.minHeight = positiveDimension(minHeight, "minHeight");
      return this;
    }

    /**
     * Sets the width cap used in WRAP mode.
     *
     * @param maxWidth
     *          finite positive width in pixels
     * @return this builder
     */
    public Builder maxWidth(double maxWidth) {
      this.maxWidth = positiveDimension(maxWidth, "maxWidth");
      return this;
    }

    /**
     * Sets the padding on each side.
     *
     * @param padding
     *          finite nonnegative padding in pixels
     * @return this builder
     */
    public Builder padding(double padding) {
      if (!Double.isFinite(padding) || padding < 0) {
        throw new IllegalArgumentException("padding must be finite and nonnegative");
      }
      this.padding = padding;
      return this;
    }

    TargetSizeOptions freeze() {
      return new TargetSizeOptions(this);
    }

    private double positiveDimension(double value, String name) {
      if (!Double.isFinite(value) || value <= 0) {
        throw new IllegalArgumentException(name + " must be finite and positive");
      }
      return value;
    }
  }
}
