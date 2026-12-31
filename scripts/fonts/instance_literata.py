#!/usr/bin/env python3
"""Create the checked-in static Literata fonts from the ADR-0042 pinned variables.

Development-only utility; fontTools is not an app dependency. The generated binaries are
committed so Android/F-Droid builds do not need fontTools or network access.
"""

import argparse
from pathlib import Path

from fontTools.ttLib import TTFont
from fontTools.varLib.instancer import instantiateVariableFont


def set_name(font: TTFont, name_id: int, value: str) -> None:
  records = [record for record in font["name"].names if record.nameID == name_id]
  for record in records:
    font["name"].setName(
      value,
      name_id,
      record.platformID,
      record.platEncID,
      record.langID,
    )


def instance(source: Path, destination: Path, weight: int, italic: bool) -> None:
  font = TTFont(source)
  instantiateVariableFont(font, {"opsz": 20, "wght": weight}, inplace=True)

  style = ("Bold " if weight == 700 else "") + ("Italic" if italic else "Regular")
  style = style.replace("Bold Regular", "Bold")
  full_name = f"Literata {style}"
  postscript_name = full_name.replace(" ", "-")
  for name_id, value in (
    (1, "Literata"),
    (2, style),
    (3, f"{full_name}; Papertrail static instance opsz=20 wght={weight}"),
    (4, full_name),
    (6, postscript_name),
    (16, "Literata"),
    (17, style),
  ):
    set_name(font, name_id, value)

  bold = weight == 700
  regular = not bold and not italic
  font["OS/2"].usWeightClass = weight
  new_bits = (1 if italic else 0) | (32 if bold else 0) | (64 if regular else 0)
  font["OS/2"].fsSelection = (font["OS/2"].fsSelection & ~(1 | 32 | 64)) | new_bits
  font["head"].macStyle = (1 if bold else 0) | (2 if italic else 0)
  font.save(destination)
  font.close()


def main() -> None:
  parser = argparse.ArgumentParser()
  parser.add_argument("regular_variable", type=Path)
  parser.add_argument("italic_variable", type=Path)
  parser.add_argument("output_directory", type=Path)
  args = parser.parse_args()
  args.output_directory.mkdir(parents=True, exist_ok=True)
  for weight, suffix in ((400, "Regular"), (700, "Bold")):
    instance(
      args.regular_variable,
      args.output_directory / f"literata_{suffix.lower()}.ttf",
      weight,
      italic=False,
    )
    resource_suffix = "italic" if weight == 400 else "bold_italic"
    instance(
      args.italic_variable,
      args.output_directory / f"literata_{resource_suffix}.ttf",
      weight,
      italic=True,
    )


if __name__ == "__main__":
  main()
