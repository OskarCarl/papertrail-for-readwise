# Local license notices

AboutLibraries reads optional additions and overrides from `libraries/` and `licenses/` in this directory. Use these files for distributed assets that Gradle cannot discover and for missing or incorrect dependency metadata.

No custom fonts are currently bundled. When the ADR-0042 fonts are added, add a library entry for each distributed font with its pinned version, copyright holder, source URL, and license reference, plus the complete license text under `licenses/`. Keep these entries in sync with the font binaries and review generated notices for every release.

Regenerate and inspect the variant notices with `./gradlew :app:prepareLibraryDefinitionsDebug :app:prepareLibraryDefinitionsRelease`. Platform/BOM entries are excluded because they are not distributed libraries. Automation can still include compile-only dependencies or miss native assets and incorrect POM metadata, so review the generated JSON for every release.

See the [AboutLibraries 14.1.0 configuration documentation](https://github.com/mikepenz/AboutLibraries/tree/14.1.0#modify-libraries--licenses) and ADR-0042/ADR-0043.
