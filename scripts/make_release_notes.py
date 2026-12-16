"""Build bilingual GitHub release notes from the two changelog files.

Usage: python3 scripts/make_release_notes.py v1.0.0 release-notes.md
"""

import sys
from pathlib import Path


def extract_block(path: Path, version: str) -> tuple[str, str]:
    lines = path.read_text(encoding="utf-8").splitlines()
    start = None
    for index, line in enumerate(lines):
        if line.strip() == f"## {version}":
            start = index
            break
    if start is None:
        raise SystemExit(f"Version {version} not found in {path}")
    end = len(lines)
    for index in range(start + 1, len(lines)):
        if lines[index].startswith("## v"):
            end = index
            break
    block = lines[start + 1 : end]
    while block and not block[0].strip():
        block.pop(0)
    while block and not block[-1].strip():
        block.pop()
    summary = block[0].strip()
    # Changelog sections are h3 under the version heading. Release notes keep
    # the summary as the only h1, so sections are promoted to h2.
    rest_lines = [
        ("## " + line[4:]) if line.startswith("### ") else line
        for line in block[1:]
    ]
    rest = "\n".join(rest_lines).strip("\n")
    return summary, rest


def main() -> None:
    if len(sys.argv) != 3:
        raise SystemExit("Usage: make_release_notes.py <tag> <output>")
    tag = sys.argv[1]
    version = tag[1:] if tag.startswith("v") else tag
    root = Path(__file__).resolve().parent.parent
    en_summary, en_rest = extract_block(root / "CHANGELOG.md", tag)
    id_summary, id_rest = extract_block(root / "CHANGELOG.id.md", tag)

    en_install = (
        "## Install / Update\n\n"
        "Download `tolist-" + tag + ".apk` from Assets below, open it, and allow "
        "installs from unknown sources if asked. Requires Android 8.0 (API 26)."
    )
    id_install = (
        "## Instalasi / Update\n\n"
        "Download `tolist-" + tag + ".apk` dari Assets di bawah, buka, lalu izinkan "
        "instalasi dari sumber tidak dikenal jika diminta. Membutuhkan Android 8.0 (API 26)."
    )

    parts = [
        "# English",
        "",
        en_summary,
        "",
        en_rest,
        "",
        en_install,
        "",
        "<br>",
        "",
        "---",
        "",
        "<br>",
        "",
        "# Bahasa Indonesia",
        "",
        id_summary,
        "",
        id_rest,
        "",
        id_install,
        "",
    ]
    Path(sys.argv[2]).write_text("\n".join(parts), encoding="utf-8")


if __name__ == "__main__":
    main()
