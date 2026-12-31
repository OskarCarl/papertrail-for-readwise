#!/usr/bin/env python3
"""Generate AboutLibraries entries for the checked-in offline reader fonts.

Development utility only; Android builds use the generated JSON and need neither
fontTools nor network access. Pass the directory containing the pinned font
source downloads as SOURCE_ROOT.
"""

import argparse
import json
from pathlib import Path

from fontTools.ttLib import TTFont


FONTS = [
    {
        "id": "literata",
        "name": "Literata",
        "version": "Google Fonts commit 4e5f06d",
        "source": "https://github.com/google/fonts/tree/4e5f06dbb274a27ebe71ed54ea706b3ee40eabd9/ofl/literata",
        "directory": "literata",
        "license": "OFL.txt",
        "binaries": ["literata_regular.ttf", "literata_bold.ttf", "literata_italic.ttf", "literata_bold_italic.ttf"],
        "note": "Static opsz=20, wght=400/700 instances generated from the pinned variable fonts; see scripts/fonts/instance_literata.py.",
    },
    {
        "id": "piazzolla",
        "name": "Piazzolla",
        "version": "2.005 (fbd775f)",
        "source": "https://github.com/huertatipografica/piazzolla/tree/fbd775f98a0a27570de0eaf20206860021c68b6b",
        "directory": "piazzolla",
        "license": "OFL.txt",
        "binaries": ["piazzolla_regular.ttf", "piazzolla_bold.ttf", "piazzolla_italic.ttf", "piazzolla_bold_italic.ttf"],
        "note": "Unmodified static Regular, Bold, Italic, and Bold Italic fonts.",
    },
    {
        "id": "source-serif-4",
        "name": "Source Serif 4",
        "version": "4.005 (2823e99)",
        "source": "https://github.com/adobe-fonts/source-serif/tree/2823e993c53fca27c5c8749f529b56a5a7c77b6b",
        "directory": "source-serif",
        "license": "LICENSE.md",
        "binaries": ["source_serif_4_regular.ttf", "source_serif_4_bold.ttf", "source_serif_4_italic.ttf", "source_serif_4_bold_italic.ttf"],
        "note": "Unmodified static Regular, Bold, Italic, and Bold Italic fonts.",
    },
    {
        "id": "inter",
        "name": "Inter",
        "version": "4.1 (e3a3d4c)",
        "source": "https://github.com/rsms/inter/tree/e3a3d4c57d5ecc01453a575621882a384c1995a3",
        "directory": "inter",
        "license": "LICENSE.txt",
        "binaries": ["inter_regular.ttf", "inter_bold.ttf", "inter_italic.ttf", "inter_bold_italic.ttf"],
        "note": "Unmodified static Regular, Bold, Italic, and Bold Italic fonts from Inter-4.1.zip.",
    },
    {
        "id": "source-sans-3",
        "name": "Source Sans 3",
        "version": "3.052 (ed18089)",
        "source": "https://github.com/adobe-fonts/source-sans/tree/ed1808970eb3c7301c9a523bee26473ba0bb62fa",
        "directory": "source-sans",
        "license": "LICENSE.md",
        "binaries": ["source_sans_3_regular.ttf", "source_sans_3_bold.ttf", "source_sans_3_italic.ttf", "source_sans_3_bold_italic.ttf"],
        "note": "Unmodified static Regular, Bold, Italic, and Bold Italic fonts.",
    },
    {
        "id": "atkinson-hyperlegible",
        "name": "Atkinson Hyperlegible",
        "version": "Google Fonts commit 5e5a3e0; upstream 1cb3116",
        "source": "https://github.com/google/fonts/tree/5e5a3e04a1af8effa6e5708e4e963a49faff93ab/ofl/atkinsonhyperlegible",
        "directory": "atkinson",
        "license": "OFL.txt",
        "binaries": ["atkinson_hyperlegible_regular.ttf", "atkinson_hyperlegible_bold.ttf", "atkinson_hyperlegible_italic.ttf", "atkinson_hyperlegible_bold_italic.ttf"],
        "note": "Unmodified static Regular, Bold, Italic, and Bold Italic fonts.",
    },
    {
        "id": "opendyslexic",
        "name": "OpenDyslexic",
        "version": "0.910.12-rc2 (449a41b)",
        "source": "https://github.com/antijingoist/opendyslexic/tree/449a41bbc25f7363c540ad112dfcef2f7b340c0a",
        "directory": "opendyslexic",
        "license": "OFL.txt",
        "binaries": ["open_dyslexic_regular.otf", "open_dyslexic_bold.otf", "open_dyslexic_italic.otf", "open_dyslexic_bold_italic.otf"],
        "note": "OFL OTFs from opendyslexic-0.910.12-rc2-2019.10.17.zip; Reserved Font Name OpenDyslexic.",
    },
]


def write_json(path: Path, value: dict) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("source_root", type=Path)
    parser.add_argument("--project-root", type=Path, default=Path(__file__).resolve().parents[2])
    args = parser.parse_args()

    resource_dir = args.project_root / "app/src/main/res/font"
    config_dir = args.project_root / "app/aboutlibraries"
    for font in FONTS:
        copyrights = []
        for binary in font["binaries"]:
            name_table = TTFont(resource_dir / binary)["name"]
            copyright_notice = name_table.getDebugName(0)
            if copyright_notice and copyright_notice not in copyrights:
                copyrights.append(copyright_notice)

        font_id = font["id"]
        license_id = f"OFL-1.1-{font_id}"
        source_dir = args.source_root / font["directory"]
        license_text = (source_dir / font["license"]).read_text(encoding="utf-8")
        # Preserve differing binary/license notices, but do not repeat an exact copyright
        # statement that is already present in the upstream license file.
        additional_copyrights = [item for item in copyrights if item not in license_text]
        notices = "\n\n".join(additional_copyrights + [license_text])
        write_json(
            config_dir / "licenses" / f"{license_id}.json",
            {
                "content": notices,
                "hash": license_id,
                "name": f"SIL Open Font License 1.1 — {font['name']}",
                "spdxId": "OFL-1.1",
                "url": "https://openfontlicense.org/",
            },
        )
        write_json(
            config_dir / "libraries" / f"font-{font_id}.json",
            {
                "uniqueId": f"app.papertrail.fonts:{font_id}",
                "artifactVersion": font["version"],
                "name": font["name"],
                "description": f"Bundled offline reader font. {font['note']} Pinned source: {font['source']}",
                "website": font["source"],
                "developers": [{"name": copyright_notice} for copyright_notice in copyrights],
                "licenses": [license_id],
                "tag": "font",
            },
        )


if __name__ == "__main__":
    main()
