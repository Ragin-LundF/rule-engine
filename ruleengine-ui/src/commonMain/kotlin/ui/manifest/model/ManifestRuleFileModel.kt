package ui.manifest.model

import ui.workbench.model.catalog.CatalogRule

/** One rule file of the active entry as the manifest lists it; [rules] is null when the file does not parse. */
data class ManifestRuleFileModel(val relativePath: String, val rules: List<CatalogRule>?)
