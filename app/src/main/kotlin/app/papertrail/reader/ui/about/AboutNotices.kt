package app.papertrail.reader.ui.about

import com.mikepenz.aboutlibraries.Libs

internal data class AboutLicenseNotice(val name: String, val url: String?, val text: String?)

internal data class AboutNotice(
  val id: String,
  val name: String,
  val version: String?,
  val authors: String?,
  val sourceUrl: String?,
  val licenses: List<AboutLicenseNotice>,
)

internal fun Libs.toAboutNotices(): List<AboutNotice> = libraries.map { library ->
  val authors = buildList {
    library.developers.mapNotNullTo(this) { it.name }
    library.organization?.name?.let(::add)
  }.distinct().joinToString(", ").ifBlank { null }

  AboutNotice(
    id = library.uniqueId,
    name = library.name,
    version = library.artifactVersion,
    authors = authors,
    sourceUrl = library.scm?.url ?: library.website,
    licenses = library.licenses.map { license ->
      AboutLicenseNotice(
        name = license.name,
        url = license.url,
        text = license.licenseContent,
      )
    }.sortedBy { it.name },
  )
}
