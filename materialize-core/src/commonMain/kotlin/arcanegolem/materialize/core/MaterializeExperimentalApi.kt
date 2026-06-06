package arcanegolem.materialize.core

/**
 * Marks Materialize APIs that are useful for early adopters but may still change before the split
 * KMP artifacts reach a stable release.
 *
 * These APIs are source-compatible enough to publish for experimentation, but consumers should wrap
 * usage in their own integration layer instead of spreading them through app code.
 */
@RequiresOptIn(
  message = "This Materialize API is experimental and may change before the stable KMP release.",
  level = RequiresOptIn.Level.WARNING,
)
annotation class MaterializeExperimentalApi
