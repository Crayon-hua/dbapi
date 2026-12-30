"""Prepare the Compose release archive and GitHub Actions image metadata."""
import os
import re
import subprocess
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

ROOT = Path(__file__).resolve().parent


def image_tags(version, existing):
    if "-" in version:
        return [version]
    current = tuple(map(int, version.split(".")))
    stable = [tuple(map(int, tag[1:].split("."))) for tag in existing
              if re.fullmatch(r"v\d+\.\d+\.\d+", tag)]
    tags = [version]
    for size in (2, 1, 0):
        prefix = current[:size]
        if not any(v > current and v[:size] == prefix for v in stable):
            tags.append(".".join(map(str, prefix)) or "latest")
    return tags


if __name__ == "__main__":
    image = "ghcr.io/" + os.environ["GITHUB_REPOSITORY"].lower()
    version = os.environ["GITHUB_REF_NAME"][1:]
    if not re.fullmatch(r"\d+\.\d+\.\d+(?:-[a-zA-Z0-9]+(?:[.-][a-zA-Z0-9]+)*)?", version):
        raise ValueError("Invalid Docker version")
    tags = image_tags(version, subprocess.check_output(["git", "tag"], text=True).splitlines())
    template = (ROOT / ".env.example").read_text(encoding="utf-8")
    env = template.replace("DBAPI_IMAGE=\n", f"DBAPI_IMAGE={image}\n").replace(
        "DBAPI_IMAGE_TAG=latest", f"DBAPI_IMAGE_TAG={version}")
    with ZipFile("dist/dbapi-compose.zip", "w", ZIP_DEFLATED) as archive:
        archive.writestr(".env.example", env)
        for name in ("docker-compose.yml", "init/mysql/01-schema.sql", "README.md"):
            archive.write(ROOT / name, name)
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as out:
        print(f"image={image}", file=out)
        print(f"version={version}", file=out)
        print("tags=" + ",".join(f"{image}:{tag}" for tag in tags), file=out)
    with open("dist/release-notes.md", "a", encoding="utf-8") as notes:
        print(f"\n## Docker\n\n`docker pull {image}:{version}`\n", file=notes)
        print("下载并解压 `dbapi-compose.zip`，按包内 README 设置密码并启动。", file=notes)
