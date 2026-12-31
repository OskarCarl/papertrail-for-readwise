# Local license notices

AboutLibraries reads optional additions and overrides from `libraries/` and `licenses/` in this directory. Use these files for distributed assets that Gradle cannot discover and for missing or incorrect dependency metadata.

The ADR-0042 fonts each have a manual library entry with their pinned version, copyright holder, source URL, and license reference. Their complete license texts and binary copyright notices are under `licenses/`. After changing font binaries or pinned sources, regenerate these entries with `python3 scripts/fonts/generate_notices.py <pinned-font-source-directory>` (a development-only fontTools utility), review the diff, and inspect the generated notices for every release.

Regenerate and inspect the variant notices with `./gradlew :app:prepareLibraryDefinitionsDebug :app:prepareLibraryDefinitionsRelease`. Platform/BOM entries are excluded because they are not distributed libraries. Automation can still include compile-only dependencies or miss native assets and incorrect POM metadata, so review the generated JSON for every release.

See the [AboutLibraries 14.1.0 configuration documentation](https://github.com/mikepenz/AboutLibraries/tree/14.1.0#modify-libraries--licenses) and ADR-0042/ADR-0043.
