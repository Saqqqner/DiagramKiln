package io.github.saqqqner.diagramkiln.config;

import io.github.saqqqner.diagramkiln.TextMeasurer;
import io.github.saqqqner.diagramkiln.TextMeasurers;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/** Immutable configuration for independently enabled automatic sizing targets. */
public final class AutoSizeOptions {

  private final TargetSizeOptions nodes;
  private final TargetSizeOptions edgeLabels;
  private final TargetSizeOptions groupHeaders;
  private final TextMeasurer measurer;

  private AutoSizeOptions(Builder builder) {
    nodes = builder.nodes;
    edgeLabels = builder.edgeLabels;
    groupHeaders = builder.groupHeaders;
    measurer = builder.measurer;
  }

  /** {@return a builder with no sizing targets enabled and approximate text measurement} */
  public static Builder builder() {
    return new Builder();
  }

  /** {@return the sizing policy for nodes, if enabled} */
  public Optional<TargetSizeOptions> nodes() {
    return Optional.ofNullable(nodes);
  }

  /** {@return the sizing policy for edge labels, if enabled} */
  public Optional<TargetSizeOptions> edgeLabels() {
    return Optional.ofNullable(edgeLabels);
  }

  /** {@return the sizing policy for group headers, if enabled} */
  public Optional<TargetSizeOptions> groupHeaders() {
    return Optional.ofNullable(groupHeaders);
  }

  /** {@return the text measurer shared by the enabled sizing targets} */
  public TextMeasurer measurer() {
    return measurer;
  }

  /** Builds independent sizing policies, each captured when its configuration callback returns. */
  public static final class Builder {

    private TargetSizeOptions nodes;
    private TargetSizeOptions edgeLabels;
    private TargetSizeOptions groupHeaders;
    private TextMeasurer measurer = TextMeasurers.approximate();

    private Builder() {
    }

    /**
     * Replaces the node sizing policy with fresh defaults and the supplied changes.
     *
     * @param configure
     *          callback configuring the policy
     * @return this builder
     * @throws NullPointerException
     *           if the callback is null or sets a null mode
     * @throws IllegalArgumentException
     *           if a dimension or padding is invalid or the WRAP limits are inconsistent when the
     *           callback returns
     */
    public Builder nodes(Consumer<TargetSizeOptions.Builder> configure) {
      nodes = configureTarget(configure, new TargetSizeOptions.Builder(80, 40, 320, 12));
      return this;
    }

    /**
     * Replaces the edge label sizing policy with fresh defaults and the supplied changes.
     *
     * @param configure
     *          callback configuring the policy
     * @return this builder
     * @throws NullPointerException
     *           if the callback is null or sets a null mode
     * @throws IllegalArgumentException
     *           if a dimension or padding is invalid or the WRAP limits are inconsistent when the
     *           callback returns
     */
    public Builder edgeLabels(Consumer<TargetSizeOptions.Builder> configure) {
      edgeLabels = configureTarget(configure, new TargetSizeOptions.Builder(1, 1, 200, 4));
      return this;
    }

    /**
     * Replaces the group header sizing policy with fresh defaults and the supplied changes.
     *
     * @param configure
     *          callback configuring the policy
     * @return this builder
     * @throws NullPointerException
     *           if the callback is null or sets a null mode
     * @throws IllegalArgumentException
     *           if a dimension or padding is invalid or the WRAP limits are inconsistent when the
     *           callback returns
     */
    public Builder groupHeaders(Consumer<TargetSizeOptions.Builder> configure) {
      groupHeaders = configureTarget(configure, new TargetSizeOptions.Builder(1, 1, 360, 8));
      return this;
    }

    private TargetSizeOptions configureTarget(Consumer<TargetSizeOptions.Builder> configure,
        TargetSizeOptions.Builder target) {
      Objects.requireNonNull(configure, "configure").accept(target);
      return target.freeze();
    }

    /**
     * Sets the measurer for all enabled targets.
     *
     * @param measurer
     *          non-null text measurer
     * @return this builder
     */
    public Builder measurer(TextMeasurer measurer) {
      this.measurer = Objects.requireNonNull(measurer, "measurer");
      return this;
    }

    /**
     * Captures the configured sizing options.
     *
     * @return immutable sizing options
     * @throws IllegalArgumentException
     *           if no sizing target is enabled
     */
    public AutoSizeOptions build() {
      if (nodes == null && edgeLabels == null && groupHeaders == null) {
        throw new IllegalArgumentException("Enable at least one automatic sizing target");
      }
      return new AutoSizeOptions(this);
    }
  }
}
