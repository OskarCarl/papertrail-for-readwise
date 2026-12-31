#!/usr/bin/env python3
"""Turn real article HTML into test fixtures.

Tags, attributes (except the ones below), and whitespace are kept byte-for-byte.
Text nodes, `alt` values, and URL paths are replaced with same-length gibberish;
all `href`/`src`/`srcset` URLs point to `https://example.invalid`. Repeated words map to the same gibberish within one run (mapping is random and discarded).
Srcset descriptors (`100w`, `2x`) and image file extensions are kept.

Usage:
    python3 scripts/anonymize_html_fixture.py                 # article1-3.html -> app/src/testFixtures/resources/articles/
    python3 scripts/anonymize_html_fixture.py IN.html OUT.html
"""

import pathlib
import random
import re
import string
import sys

TAG_RE = re.compile(r"<!--.*?-->|<[^>]*>", re.S)
ATTR_RE = re.compile(r"""(\s[^\s=/>]+)(\s*=\s*)(?:"([^"]*)"|'([^']*)')""")
ENTITY_RE = re.compile(r"(&#?\w+;)")
WORD_RE = re.compile(r"[^\W\d_]+")
URL_ATTRS = {"href", "src"}
TEXT_ATTRS = {"alt"}
KEEP_TOKENS = {"https", "http", "jpg", "jpeg", "png", "webp", "gif", "svg"}


class Scrambler:
    def __init__(self):
        # OS entropy, never persisted: the mapping cannot be reproduced from the repo.
        self.rng = random.SystemRandom()
        self.cache = {}

    def word(self, w):
        key = w.lower()
        if key not in self.cache:
            self.cache[key] = "".join(
                self.rng.choice(string.ascii_lowercase) for _ in key
            )
        g = self.cache[key]
        if len(w) > 1 and w.isupper():
            return g.upper()
        if w[0].isupper():
            return g[0].upper() + g[1:]
        return g

    def text(self, s):
        parts = ENTITY_RE.split(s)
        return "".join(
            p if i % 2 else WORD_RE.sub(lambda m: self.word(m.group()), p)
            for i, p in enumerate(parts)
        )

    def url(self, u):
        # Host is replaced so the parser never fetches a real resource.
        path = re.match(r"(?:https?://)?[^/]*(.*)", u, re.S).group(1)
        scrambled = WORD_RE.sub(
            lambda m: (
                m.group() if m.group().lower() in KEEP_TOKENS else self.word(m.group())
            ),
            path,
        )
        return "https://example.invalid" + scrambled

    def srcset(self, v):
        out = []
        for part in v.split(","):
            m = re.match(r"(\s*)(\S+)(.*)", part, re.S)
            out.append(m.group(1) + self.url(m.group(2)) + m.group(3) if m else part)
        return ",".join(out)

    def tag(self, t):
        if t.startswith("<!"):
            return t

        def attr(m):
            name = m.group(1).strip().lower()
            dq, sq = m.group(3), m.group(4)
            val = dq if dq is not None else sq
            if name in TEXT_ATTRS:
                new = self.text(val)
            elif name in URL_ATTRS:
                new = self.url(val)
            elif name == "srcset":
                new = self.srcset(val)
            else:
                return m.group(0)
            q = '"' if dq is not None else "'"
            return f"{m.group(1)}{m.group(2)}{q}{new}{q}"

        return ATTR_RE.sub(attr, t)

    def convert(self, html):
        out, pos = [], 0
        for m in TAG_RE.finditer(html):
            out.append(self.text(html[pos : m.start()]))
            out.append(self.tag(m.group()))
            pos = m.end()
        out.append(self.text(html[pos:]))
        return "".join(out)


def anonymize(src: pathlib.Path, dst: pathlib.Path) -> None:
    html = src.read_text(encoding="utf-8")
    dst.parent.mkdir(parents=True, exist_ok=True)
    dst.write_text(Scrambler().convert(html), encoding="utf-8", newline="")
    print(f"{src} -> {dst}")


OUTPUTS = {
    "article1.html": "interview-bold-speakers.html",
    "article2.html": "longform-figures-lists.html",
    "article3.html": "essay-blockquotes-captions.html",
}


def main(argv):
    root = pathlib.Path(__file__).resolve().parent.parent
    if len(argv) == 3:
        anonymize(pathlib.Path(argv[1]), pathlib.Path(argv[2]))
        return
    out = root / "app/src/testFixtures/resources/articles"
    for src, dst in OUTPUTS.items():
        anonymize(root / src, out / dst)


if __name__ == "__main__":
    main(sys.argv)
