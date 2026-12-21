#!/usr/bin/env python3
"""Validate tracked Markdown and GitHub issue templates before a release is built.

Four checks, all read-only and stdlib-only so CI needs no extra setup:

1. Every local Markdown link resolves to a *tracked* file or directory. Using
   the index rather than the working tree is deliberate: internal notes that
   are not in the repository must not be linked from a shipped document, or
   the link works locally and 404s for everyone else.
2. Every ``§N.N`` reference has a matching numbered heading. Headings in this
   repository are written ``## 1. title``, so the trailing dot is optional in
   the pattern -- missing it reports top-level sections as dangling.
3. User-facing documents must not advertise hooks that were retired in 4.4.0.
4. GitHub Issue Form YAML files under ``.github/ISSUE_TEMPLATE/`` satisfy
   GitHub's schema rules (required top-level fields, valid types, unique IDs,
   quoted colons in scalars, no unquoted boolean dropdown options).

Run from anywhere: ``python3 scripts/check_docs.py``. Exit 1 on any finding.
"""

from __future__ import annotations

import posixpath
import re
import subprocess
import sys
from pathlib import Path
from urllib.parse import unquote

ROOT = Path(__file__).resolve().parents[1]

LINK_RE = re.compile(r"!?\[[^\]]*\]\(([^)]+)\)")
SECTION_REF_RE = re.compile(r"§\s*(\d+(?:\.\d+)*)")
HEADING_RE = re.compile(r"^#{2,4}\s+(\d+(?:\.\d+)*)\.?\s")
EXTERNAL_RE = re.compile(r"^(?:[a-z][a-z0-9+.-]*:|//|#)", re.IGNORECASE)

USER_DOCS = ("README.md", "README_EN.md", "HELP.md", "HELP_EN.md")

# Method / class names removed from the install surface. A document is allowed
# to discuss a removal (FCM_HOOK_TECH_DOC.md does), but must not present one as
# a live hook -- hence the check is limited to the user-facing documents.
RETIRED_HOOKS = {
    "isNeedCachedBroadcast": "4.4.0 removed the broadcast-cache gate (S11)",
    "deferBroadcast": "S3/S6 removed 2026-10-30; covers deferBroadcastForMiui too",
    "isNeedCachedAlarmForAurogon": "S31, removed 2026-10-30",
    "GmsObserver#disableGmsApps": "no such method on OS3/OS4 dex",
    "setGmsDnsBlockerState": "NetdExecutor, no caller on OS4",
    "triggerGMSLimitAction": "no automatic trigger surface on OS3/OS4",
    "UserConfigureHelper": "arg-force hook removed as structurally dead",
    "TrafficProbe": "removed in 4.4.0",
    "WakePathProbe": "removed in 4.4.0",
    "UnsafeUtils": "removed in 4.4.0",
}


def git(*args: str) -> str:
    result = subprocess.run(
        ["git", *args], cwd=ROOT, capture_output=True, text=True, check=True
    )
    return result.stdout


def tracked_files() -> set[str]:
    return {line.strip() for line in git("ls-files").splitlines() if line.strip()}


def markdown_files(index: set[str]) -> list[str]:
    return sorted(p for p in index if p.lower().endswith(".md") and (ROOT / p).exists())


def link_target(raw: str) -> str | None:
    target = raw.strip()
    if target.startswith("<") and ">" in target:
        target = target[1:target.index(">")]
    else:
        # A title may follow the path after whitespace: [x](file "Title").
        target = target.split()[0] if target.split() else ""
    if not target or EXTERNAL_RE.match(target):
        return None
    target = unquote(target.split("#", 1)[0])
    return target or None


def check_links(index: set[str], docs: list[str]) -> list[str]:
    findings: list[str] = []
    for doc in docs:
        base = posixpath.dirname(doc)
        text = (ROOT / doc).read_text(encoding="utf-8", errors="replace")
        for lineno, line in enumerate(text.splitlines(), 1):
            for raw in LINK_RE.findall(line):
                target = link_target(raw)
                if target is None:
                    continue
                resolved = posixpath.normpath(posixpath.join(base, target))
                if resolved.startswith("../") or resolved == "..":
                    findings.append(f"{doc}:{lineno}: link escapes repository: {raw}")
                elif resolved in index or any(
                    p.startswith(resolved + "/") for p in index
                ):
                    continue
                else:
                    findings.append(f"{doc}:{lineno}: untracked/missing target: {raw}")
    return findings


def numbered_headings(docs: list[str]) -> set[str]:
    headings: set[str] = set()
    for doc in docs:
        text = (ROOT / doc).read_text(encoding="utf-8", errors="replace")
        for line in text.splitlines():
            match = HEADING_RE.match(line)
            if match:
                headings.add(match.group(1))
    return headings


def check_sections(index: set[str], docs: list[str]) -> list[str]:
    headings = numbered_headings(docs)
    checked = [d for d in docs if d in USER_DOCS or d == "FCM_HOOK_TECH_DOC.md"]
    findings: list[str] = []
    for doc in checked:
        text = (ROOT / doc).read_text(encoding="utf-8", errors="replace")
        for lineno, line in enumerate(text.splitlines(), 1):
            for number in SECTION_REF_RE.findall(line):
                if number not in headings:
                    findings.append(f"{doc}:{lineno}: dangling section §{number}")
    return findings


def check_retired_hooks(docs: list[str]) -> list[str]:
    findings: list[str] = []
    for doc in docs:
        if doc not in USER_DOCS:
            continue
        text = (ROOT / doc).read_text(encoding="utf-8", errors="replace")
        for lineno, line in enumerate(text.splitlines(), 1):
            for name, why in RETIRED_HOOKS.items():
                if name in line:
                    findings.append(
                        f"{doc}:{lineno}: retired hook advertised ({why}): {name}"
                    )
    return findings


ISSUE_TEMPLATE_DIR = ROOT / ".github" / "ISSUE_TEMPLATE"
VALID_FORM_TYPES = {"markdown", "input", "textarea", "dropdown", "checkboxes", "upload"}
FORM_ID_RE = re.compile(r"^[A-Za-z0-9_-]+$")
FORBIDDEN_LABEL_RE = re.compile(r"\bpassword\b", re.IGNORECASE)
YAML_BOOL_LITERALS = {"yes", "no", "true", "false", "on", "off"}
YAML_KV_RE = re.compile(r"^(\s*)(?:-\s+)?([A-Za-z_][A-Za-z0-9_-]*):(?:\s*(.*))?$")


def _unquote_yaml_scalar(raw: str) -> tuple[str, bool]:
    val = raw.strip()
    if len(val) >= 2 and val[0] == val[-1] and val[0] in ('"', "'"):
        return val[1:-1], True
    return val, False


def _check_issue_config(rel: str, lines: list[str]) -> list[str]:
    findings: list[str] = []
    for lineno, line in enumerate(lines, 1):
        stripped = line.strip()
        if not stripped or stripped.startswith("#"):
            continue
        match = YAML_KV_RE.match(line)
        if not match:
            continue
        key = match.group(2)
        raw_val = (match.group(3) or "").strip()
        val, quoted = _unquote_yaml_scalar(raw_val)
        if key == "blank_issues_enabled" and val not in ("true", "false"):
            findings.append(f"{rel}:{lineno}: blank_issues_enabled must be true or false")
        if key in ("name", "about") and not quoted and ": " in val:
            findings.append(f"{rel}:{lineno}: unquoted ': ' in YAML scalar ({key})")
        if key in ("name", "url", "about") and not val:
            findings.append(f"{rel}:{lineno}: empty contact_links field ({key})")
    return findings


def _check_issue_form(rel: str, lines: list[str]) -> list[str]:
    findings: list[str] = []
    top_name: str | None = None
    top_desc: str | None = None
    has_body = False
    seen_ids: dict[str, int] = {}
    non_markdown_count = 0
    current_type: str | None = None
    in_dropdown_options = False
    dropdown_options_indent = -1
    block_scalar_indent: int | None = None

    for lineno, line in enumerate(lines, 1):
        stripped = line.strip()
        indent = len(line) - len(line.lstrip(" "))

        if block_scalar_indent is not None:
            if not stripped or indent > block_scalar_indent:
                continue
            block_scalar_indent = None

        if not stripped or stripped.startswith("#"):
            continue

        if in_dropdown_options and indent <= dropdown_options_indent and not stripped.startswith("- "):
            in_dropdown_options = False

        if in_dropdown_options and stripped.startswith("- "):
            opt_raw = stripped[2:].strip()
            opt_val, quoted = _unquote_yaml_scalar(opt_raw)
            if not quoted and opt_val.lower() in YAML_BOOL_LITERALS:
                findings.append(
                    f"{rel}:{lineno}: unquoted boolean dropdown option '{opt_val}' must be quoted"
                )
            if not quoted and ": " in opt_val:
                findings.append(f"{rel}:{lineno}: unquoted ': ' in dropdown option")
            continue

        match = YAML_KV_RE.match(line)
        if not match:
            continue

        key = match.group(2)
        raw_val = (match.group(3) or "").strip()
        if raw_val in ("|", ">", "|-", ">-", "|+", ">+"):
            block_scalar_indent = indent
            continue

        val, quoted = _unquote_yaml_scalar(raw_val)
        is_inline_list = raw_val.startswith("[") and raw_val.endswith("]")
        if raw_val and not quoted and not is_inline_list and ": " in val:
            findings.append(f"{rel}:{lineno}: unquoted ': ' in YAML scalar ({key})")

        if indent == 0:
            if key == "name":
                top_name = val
            elif key == "description":
                top_desc = val
            elif key == "body":
                has_body = True
            continue

        if key == "type" and line.lstrip().startswith("- "):
            current_type = val
            in_dropdown_options = False
            if val not in VALID_FORM_TYPES:
                findings.append(f"{rel}:{lineno}: unsupported form field type '{val}'")
            elif val != "markdown":
                non_markdown_count += 1
        elif key == "id":
            if not FORM_ID_RE.match(val):
                findings.append(f"{rel}:{lineno}: invalid field id '{val}'")
            elif val in seen_ids:
                findings.append(
                    f"{rel}:{lineno}: duplicate field id '{val}' (first seen line {seen_ids[val]})"
                )
            else:
                seen_ids[val] = lineno
        elif key == "label":
            if not val:
                findings.append(f"{rel}:{lineno}: empty label")
            elif FORBIDDEN_LABEL_RE.search(val):
                findings.append(f"{rel}:{lineno}: label contains forbidden word 'password'")
        elif key == "options" and current_type == "dropdown":
            in_dropdown_options = True
            dropdown_options_indent = indent

    if not top_name or len(top_name) <= 3:
        findings.append(f"{rel}: top-level 'name' must be longer than 3 characters")
    if not top_desc:
        findings.append(f"{rel}: missing or empty top-level 'description'")
    if not has_body:
        findings.append(f"{rel}: missing top-level 'body'")
    elif non_markdown_count == 0:
        findings.append(f"{rel}: 'body' must contain at least one non-markdown input field")
    return findings


def check_issue_templates() -> tuple[list[str], int]:
    if not ISSUE_TEMPLATE_DIR.is_dir():
        return [], 0
    templates = sorted(
        p for p in ISSUE_TEMPLATE_DIR.iterdir()
        if p.is_file() and p.suffix.lower() in (".yml", ".yaml")
    )
    findings: list[str] = []
    for path in templates:
        rel = path.relative_to(ROOT).as_posix()
        lines = path.read_text(encoding="utf-8", errors="replace").splitlines()
        if path.name.lower() in ("config.yml", "config.yaml"):
            findings.extend(_check_issue_config(rel, lines))
        else:
            findings.extend(_check_issue_form(rel, lines))
    return findings, len(templates)


def main() -> int:
    index = tracked_files()
    docs = markdown_files(index)
    template_findings, template_count = check_issue_templates()
    findings = (
        check_links(index, docs)
        + check_sections(index, docs)
        + check_retired_hooks(docs)
        + template_findings
    )
    if findings:
        print(
            f"doc check: {len(findings)} finding(s) across {len(docs)} tracked docs "
            f"and {template_count} issue templates"
        )
        for finding in findings:
            print(f"  - {finding}")
        return 1
    print(
        f"doc check: OK ({len(docs)} tracked docs, {template_count} issue templates, "
        f"links/sections/forms valid)"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
