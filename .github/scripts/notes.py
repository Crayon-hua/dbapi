"""Generate Chinese release notes from the checked-out commit."""
import os
import re
import subprocess
from pathlib import Path

VERSION = re.compile(r"v\d+\.\d+\.\d+(?:-[a-zA-Z0-9]+(?:[.-][a-zA-Z0-9]+)*)?")
GROUPS = {
    "⚠️ 不兼容变更": (),
    "✨ 新功能": ("feat", "feature"),
    "🐛 修复": ("fix", "bugfix", "hotfix", "revert"),
    "🚀 改进": ("perf", "refactor", "improve", "enhancement", "style"),
    "📚 文档": ("docs", "doc"),
    "🔧 工程维护": ("chore", "ci", "build", "test"),
    "📦 其他变更": (),
}


def git(*args):
    return subprocess.check_output(["git", *args], encoding="utf-8").strip()


def classify(title, body):
    match = re.match(r"^(\w+)(\([^)]+\))?(!)?[:：]\s*(.+)", title.strip())
    kind, scope, bang, message = match.groups() if match else ("", "", "", title)
    if bang or re.search(r"^BREAKING[ -]CHANGE:", body, re.M):
        return "⚠️ 不兼容变更", title
    for group, kinds in GROUPS.items():
        if kind.lower() in kinds:
            return group, f"{scope[1:-1]} · {message}" if scope else message
    return "📦 其他变更", title


def main():
    tag = os.getenv("RELEASE_TAG", "")
    if tag and not VERSION.fullmatch(tag):
        raise ValueError("Expected vX.Y.Z or vX.Y.Z-rc.1")
    url = "https://github.com/" + os.getenv("GITHUB_REPOSITORY", "Crayon-hua/dbapi")
    sponsor = os.getenv("SPONSOR_URL", "").strip()
    lines = []
    if sponsor:
        if not re.fullmatch(r"https://[^\s()<>]+", sponsor):
            raise ValueError("Invalid SPONSOR_URL")
        lines.extend(["## ❤️ 赞助与支持", ""])
        lines.append(f"[赞助 dbapi]({sponsor})，支持持续开发与维护。")
        lines.append(f"欢迎为 [dbapi]({url}) 点亮 Star、[反馈问题]({url}/issues) 或提交 PR。")

    # Walk the release branch, ignoring tags on merged side branches.
    tags = {}
    for name in git("tag", "--merged", "HEAD", "--list", "v*").splitlines():
        if VERSION.fullmatch(name) and ("-" in tag or "-" not in name):
            tags[git("rev-list", "-1", name)] = name
    previous = next((tags[c] for c in git("rev-list", "--first-parent", "HEAD")
                     .splitlines()[1:] if c in tags), None)
    revision = f"{previous}..HEAD" if previous else "HEAD"
    entries = {key: [] for key in GROUPS}
    log = git("log", "--no-merges", "--format=%H%x00%s%x00%b%x00", revision)
    fields = log.split("\0")
    for i in range(0, len(fields) - 2, 3):
        sha, title, body = fields[i:i+3]
        sha = sha.strip()
        section, message = classify(title.strip(), body)
        message = re.sub(r"([\\*_\[\]<>`~])", r"\\\1", message)
        entries[section].append(f"- {message} ([{sha[:7]}]({url}/commit/{sha}))")
    for section, items in entries.items():
        if items:
            lines.extend(["", f"## {section}", "", *items])
    end = tag or git("rev-parse", "HEAD")
    path = f"compare/{previous}...{end}" if previous else f"commits/{end}"
    lines.extend(["", f"[完整提交记录]({url}/{path})", ""])
    Path("release-notes.md").write_text("\n".join(lines).lstrip(), encoding="utf-8")


if __name__ == "__main__":
    main()
