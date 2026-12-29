"""Uploads the built jars to CurseForge. Only needs Python.

    curseforge.py targets [all | 26.4.1-fabric,1.21.1-neoforge,...]
    curseforge.py upload <folder with jars> --type release [--dry-run]

The upload reads the API token from CURSEFORGE_TOKEN and the project from CURSEFORGE_PROJECT_ID.
"""
import argparse
import json
import os
import re
import sys
import urllib.error
import urllib.request
import uuid
from pathlib import Path

API = "https://minecraft.curseforge.com/api"
ROOT = Path(__file__).resolve().parents[2]
LOADERS = {"fabric": "Fabric", "forge": "Forge", "neoforge": "NeoForge"}


def properties(file):
    lines = (line.strip() for line in file.read_text(encoding="utf-8").splitlines())
    return dict(line.split("=", 1) for line in lines if "=" in line and not line.startswith("#"))


def all_targets():
    """Everything there is to publish, oldest Minecraft version first."""
    found = (properties(file) for file in ROOT.glob("versions/**/gradle.properties"))
    targets = {f"{p['minecraft_version']}-{p['loader']}": p for p in found}
    return dict(sorted(targets.items(), key=lambda t: ([int(n) for n in t[1]["minecraft_version"].split(".")], t[0])))


def loaders(p):
    return [LOADERS[name] for name in p.get("curseforge_loaders", p["loader"]).split(",")]


def select(names):
    targets = all_targets()
    wanted = [name.strip() for name in names.split(",") if name.strip()]
    if not wanted or wanted == ["all"]:
        return targets
    unknown = [name for name in wanted if name not in targets]
    if unknown:
        sys.exit(f"Unknown target: {', '.join(unknown)}. Choose from: all, {', '.join(targets)}")
    return {name: p for name, p in targets.items() if name in wanted}


def changelog(version):
    """The part of CHANGELOG.md about this version."""
    text = (ROOT / "CHANGELOG.md").read_text(encoding="utf-8")
    section = re.search(rf"^## {re.escape(version)}\b[^\n]*\n(.*?)(?=^## |\Z)", text, re.MULTILINE | re.DOTALL)
    if not section or not section[1].strip():
        sys.exit(f"CHANGELOG.md says nothing about version {version}.")
    return section[1].strip()


def request(path, token, body=None, content_type=None):
    headers = {"X-Api-Token": token, "User-Agent": "windowsill-delight-publisher", "Accept": "application/json"}
    if content_type:
        headers["Content-Type"] = content_type
    try:
        with urllib.request.urlopen(urllib.request.Request(API + path, body, headers), timeout=300) as response:
            return json.load(response)
    except urllib.error.HTTPError as error:
        hint = " Is CURSEFORGE_TOKEN still valid?" if error.code in (401, 403) else ""
        raise RuntimeError(f"CurseForge answered {error.code}: {error.read().decode(errors='replace')[:500]}{hint}") from None
    except urllib.error.URLError as error:
        raise RuntimeError(f"Could not reach CurseForge: {error.reason}") from None


def game_version_ids(target, token):
    """CurseForge has ids for Minecraft versions, loaders, Java versions and sides, and some names exist more than once."""
    types = {t["id"]: t["slug"] for t in request("/game/version-types", token)}
    versions = {}
    for v in request("/game/versions", token):
        slug = types.get(v["gameVersionTypeID"], "")
        kind = "minecraft" if re.fullmatch(r"minecraft-\d+-\d+", slug) else slug
        versions[kind, v["name"]] = v["id"]

    def ids(p):
        wanted = [("minecraft", p["minecraft_version"]), *(("modloader", name) for name in loaders(p)), ("java", f"Java {p['java_version']}"),
                  ("environment", "Client"), ("environment", "Server")]
        missing = [name for kind, name in wanted if (kind, name) not in versions]
        if missing:
            sys.exit(f"CurseForge does not know: {', '.join(missing)}")
        return [versions[key] for key in wanted]

    return {name: ids(p) for name, p in target.items()}


def form(metadata, jar):
    boundary = uuid.uuid4().hex
    body = (f'--{boundary}\r\nContent-Disposition: form-data; name="metadata"\r\nContent-Type: application/json\r\n\r\n'
            f'{json.dumps(metadata)}\r\n--{boundary}\r\nContent-Disposition: form-data; name="file"; filename="{jar.name}"\r\n'
            f'Content-Type: application/java-archive\r\n\r\n').encode() + jar.read_bytes() + f"\r\n--{boundary}--\r\n".encode()
    return body, f"multipart/form-data; boundary={boundary}"


def upload(folder, release_type, dry_run):
    mod = properties(ROOT / "gradle.properties")
    version = mod["mod_version"]
    token = os.environ.get("CURSEFORGE_TOKEN", "").strip()
    project = os.environ.get("CURSEFORGE_PROJECT_ID", "").strip()
    if not dry_run:
        if not token:
            sys.exit("The secret CURSEFORGE_TOKEN is not set.")
        if not project.isdigit():
            sys.exit("The variable CURSEFORGE_PROJECT_ID has to be the number from the About Project box of the CurseForge page.")

    jars = {}
    for name, p in all_targets().items():
        jar = Path(folder) / f"WindowsillDelight-{p['loader']}-{p['minecraft_version']}-{version}.jar"
        if jar.is_file():
            jars[name] = (p, jar)
    if not jars:
        sys.exit(f"There are no jars of version {version} in {folder}.")

    # Everything that can go wrong should do so before the first upload.
    notes = changelog(version)
    ids = game_version_ids({name: p for name, (p, _) in jars.items()}, token) if token else {}
    if not token:
        print("CURSEFORGE_TOKEN is not set, so this does not check the game versions.")

    done = []
    for name, (p, jar) in jars.items():
        metadata = {
            "changelog": notes,
            "changelogType": "markdown",
            "displayName": f"{mod['mod_name']} {version} [{'/'.join(loaders(p))} {p['minecraft_version']} LTS]",
            "gameVersions": ids.get(name, []),
            "releaseType": release_type,
            "relations": {"projects": [{"slug": slug, "type": "requiredDependency"} for slug in p["curseforge_dependencies"].split(",")]},
        }
        if dry_run:
            print(f"Would upload {jar.name} ({jar.stat().st_size:,} bytes)")
            print("  " + json.dumps({k: v for k, v in metadata.items() if k != "changelog"}))
            continue
        try:
            print(f"Uploaded {jar.name} as file {request(f'/projects/{project}/upload-file', token, *form(metadata, jar))['id']}", flush=True)
            done.append(name)
        except RuntimeError as error:
            left = [other for other in jars if other not in done]
            sys.exit(f"Could not upload {jar.name}. {error}\nTo upload only the rest, run this again with the targets: {','.join(left)}")
    print(f"\nChangelog:\n{notes}" if dry_run else f"\nUploaded {len(done)} files.")


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("targets").add_argument("names", nargs="?", default="all")
    uploading = commands.add_parser("upload")
    uploading.add_argument("folder")
    uploading.add_argument("--type", choices=("release", "beta", "alpha"), required=True)
    uploading.add_argument("--dry-run", action="store_true")
    args = parser.parse_args()
    if args.command == "targets":
        print(json.dumps(list(select(args.names))))
    else:
        upload(args.folder, args.type, args.dry_run)


if __name__ == "__main__":
    main()
