#!/usr/bin/env python3
"""Turn docs/wiki into the pages of the public repository's GitHub wiki.

    python3 tools/github_wiki.py FOLDER   # write the pages; in a clone of the wiki, replaces what is there

docs/wiki is written to be read in the repository. A GitHub wiki is a repository of its own with other rules: its first
page is Home.md, a link to Page.md opens the bare text, and a relative picture is looked up from the page's address. So
README.md becomes Home.md, links and pictures get their full addresses, and _Sidebar.md and _Footer.md are added.
.github/workflows/publish-github-wiki.yml runs this in the public repository. Standard library only."""
import re
import shutil
import sys
import urllib.parse
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
WIKI = ROOT/"docs/wiki"
REPOSITORY = "h3rzkrn4nk/MCAgartha"
PAGES = f"https://github.com/{REPOSITORY}/wiki"
FILES = f"https://github.com/{REPOSITORY}/blob/main"
PICTURES = f"https://raw.githubusercontent.com/wiki/{REPOSITORY}"
LINK = re.compile(r'(\]\(|(?:src|href)=")([^)"\s]+)')


def address(link, page):
    """The full address of a link in docs/wiki."""
    if re.match(r"[a-z]+:", link):
        return link
    target, hash_, anchor = link.partition("#")
    path = (WIKI/urllib.parse.unquote(target)).resolve() if target else WIKI/page
    if not path.exists():
        sys.exit(f"github_wiki.py: {page}: dead link {link}")
    if path.parent == WIKI and path.suffix == ".md":
        return PAGES + ("" if path.name == "README.md" else f"/{path.stem}") + hash_ + anchor
    if path.is_relative_to(WIKI):
        return f"{PICTURES}/{path.relative_to(WIKI).as_posix()}"
    return f"{FILES}/{urllib.parse.quote(path.relative_to(ROOT).as_posix())}{hash_}{anchor}"


def convert(text, page):
    text = re.sub(r"<!-- /?generated.*?-->\n*", "", text)
    title, _, body = text.partition("\n")
    if title == "# " + page.removesuffix(".md").replace("-", " "):
        text = body.lstrip("\n")  # GitHub already prints the page's name above it.
    return LINK.sub(lambda m: m[1] + address(m[2], page), text)


def sidebar():
    """The list of pages on the front page, one under the other."""
    index = re.search(r"<!-- generated:index -->\n(.*?)<!-- /generated -->", (WIKI/"README.md").read_text(encoding="utf-8"), re.S)
    groups = re.findall(r"^\*\*(.+?):\*\* (.+)$", index[1], re.M)
    parts = [f"**[Agartha Wiki]({PAGES})**"]
    parts += [f"**{group}**\n\n" + "\n".join(f"- {link}" for link in links.split(" · ")) for group, links in groups]
    return convert("\n\n".join(parts) + "\n", "README.md")


def main():
    if len(sys.argv) != 2:
        sys.exit(__doc__)
    out = Path(sys.argv[1]).resolve()
    if out.exists() and any(out.iterdir()) and not (out/".git").exists():
        sys.exit(f"github_wiki.py: {out} is neither empty nor a clone of the wiki")
    pages = {("Home.md" if path.name == "README.md" else path.name): convert(path.read_text(encoding="utf-8"), path.name)
             for path in sorted(WIKI.glob("*.md"))}
    pages["_Sidebar.md"] = sidebar()
    pages["_Footer.md"] = (f"These pages are made from [docs/wiki]({FILES.replace('/blob/', '/tree/')}/docs/wiki) with every release, "
                           f"so changes made here are lost. Something wrong? [Open an issue](https://github.com/{REPOSITORY}/issues).\n")
    out.mkdir(parents=True, exist_ok=True)
    for old in out.iterdir():
        if old.name != ".git":
            shutil.rmtree(old) if old.is_dir() else old.unlink()
    for name, text in pages.items():
        (out/name).write_text(text, encoding="utf-8")
    shutil.copytree(WIKI/"images", out/"images", ignore=shutil.ignore_patterns(".DS_Store"))
    print(f"Wrote {len(pages)} pages to {out}")


if __name__ == "__main__":
    main()
