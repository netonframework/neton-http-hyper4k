pluginManagement { repositories { gradlePluginPortal(); mavenCentral() } }
rootProject.name = "neton-http-hyper4k"
if (providers.gradleProperty("adapter.bench").orNull == "true") include("examples:bench")
// Never silently consume sibling checkouts. CI uses published artifacts.
if (providers.gradleProperty("neton.local").orNull == "true") {
    require(!providers.gradleProperty("neton.repository").isPresent)
    includeBuild("../neton")
}
