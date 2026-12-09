import json
import re
from pathlib import Path

DOCS = Path(__file__).resolve().parents[2] / "docs"
SECTION = "features/default-tools"
TOOL_CARD = re.compile(r'data-tool-id="([A-Za-z0-9_]+)"')

RETIRED_PAGES = {
    "examples": "",
    "utilities": "data-math-time/",
    "text-data": "data-math-time/",
    "math-datetime": "data-math-time/",
    "filesystem": "files/",
    "documents": "files/",
    "global": "web-research/",
    "research": "web-research/",
}

FOLLOW_MOVED_TOOL = (
    "(function(){var pages=%s;var tool=decodeURIComponent(location.hash.slice(1));"
    "if(tool&&!document.getElementById(tool)&&pages[tool]){location.replace('../'+pages[tool]+'/#'+tool);}})();"
)
LEAVE_RETIRED_PAGE = (
    "(function(){var pages=%s;var tool=decodeURIComponent(location.hash.slice(1));"
    "location.replace(tool&&pages[tool]?'../'+pages[tool]+'/#'+tool:'%s'+location.hash);})();"
)


def _page_of_tool():
    pages = {}
    for page in sorted((DOCS / SECTION).glob("*.md")):
        if page.name == "index.md":
            continue
        for tool in TOOL_CARD.findall(page.read_text(encoding="utf-8")):
            pages[tool] = page.stem
    return pages


def on_post_page(output, page, config):
    if not page.file.src_uri.startswith(SECTION + "/") or page.file.src_uri.endswith("index.md"):
        return output
    script = "<script>" + FOLLOW_MOVED_TOOL % json.dumps(_page_of_tool(), separators=(",", ":")) + "</script>"
    return output.replace("</body>", script + "</body>", 1)


def on_post_build(config):
    pages = json.dumps(_page_of_tool(), separators=(",", ":"))
    for retired, fallback in RETIRED_PAGES.items():
        target = Path(config["site_dir"]) / SECTION / retired / "index.html"
        if target.exists():
            continue
        target.parent.mkdir(parents=True, exist_ok=True)
        fallback_url = "../" + fallback
        target.write_text(
            "<!doctype html><html lang=\"en\"><head><meta charset=\"utf-8\">"
            "<title>Default Tools</title>"
            f"<meta http-equiv=\"refresh\" content=\"1; url={fallback_url}\">"
            f"<link rel=\"canonical\" href=\"{fallback_url}\"></head><body>"
            f"<p>This page moved. <a href=\"{fallback_url}\">Default Tools</a></p>"
            "<script>" + LEAVE_RETIRED_PAGE % (pages, fallback_url) + "</script></body></html>",
            encoding="utf-8",
        )
