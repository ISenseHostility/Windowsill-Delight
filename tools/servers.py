"""Downloads and runs real Minecraft servers with the finished jar of a target. Used by the test scripts next to it."""
import json
import os
import queue
import re
import shutil
import subprocess
import sys
import threading
import time
import urllib.error
import urllib.request
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / ".github/scripts"))
import curseforge  # noqa: E402

CACHE = ROOT / "build/test-downloads"
MODRINTH = "https://api.modrinth.com/v2"
NEOFORGE_1_20_1 = "1.20.1-47.1.106"
# CurseForge projects of the two community ports of Farmer's Delight for NeoForge 26.x.
PORTS = {"neoforged": 1782500, "modern": 1707272}


def fetch(url):
    """Downloads something, and waits a while when a server is busy."""
    for attempt in range(5):
        try:
            with urllib.request.urlopen(urllib.request.Request(url, headers={"User-Agent": "windowsill-delight-tests"}), timeout=120) as response:
                return response.read()
        except (urllib.error.URLError, TimeoutError, ConnectionError) as error:
            if attempt == 4 or getattr(error, "code", 500) not in (429, 500, 502, 503, 504):
                raise RuntimeError(f"Could not download {url}: {error}") from None
            time.sleep(30 * (attempt + 1))


def fetch_json(url):
    return json.loads(fetch(url))


def download(url, name=None):
    file = CACHE / (name or url.rsplit("/", 1)[1])
    if not file.is_file():
        CACHE.mkdir(parents=True, exist_ok=True)
        part = file.with_name(f"{file.name}.{os.getpid()}-{threading.get_ident()}")
        part.write_bytes(fetch(url))
        part.replace(file)
    return file


def java(version):
    """The java command of the given version."""
    homes = [os.environ.get(f"JAVA_HOME_{version}_X64"), *sorted(Path("/usr/lib/jvm").glob(f"*{version}*")), os.environ.get("JAVA_HOME")]
    for home in filter(None, homes):
        command = Path(home) / "bin/java"
        if command.is_file():
            shown = subprocess.run([command, "-version"], capture_output=True, text=True).stderr
            if re.search(rf'version "{version}\b', shown):
                return str(command)
    sys.exit(f"Needs Java {version}.")


def gradle_environment():
    """Gradle needs Java 25, whatever the version of Minecraft."""
    return {**os.environ, "JAVA_HOME": str(Path(java(25)).parents[1])}


# ---- The newest files ----

def modrinth_file(version):
    file = next((f for f in version["files"] if f["primary"]), version["files"][0])
    return download(file["url"], f"{version['id']}-{file['filename'].replace(' ', '_')}")


def newest_on_modrinth(project, minecraft, loader):
    versions = fetch_json(f"{MODRINTH}/project/{project}/version?loaders=%5B%22{loader}%22%5D&game_versions=%5B%22{minecraft}%22%5D")
    if not versions:
        raise RuntimeError(f"There is no {project} for {loader} {minecraft}")
    return modrinth_file(max(versions, key=lambda v: v["date_published"]))


def with_dependencies(projects, minecraft, loader):
    """The newest files of mods and of everything they need, without Farmer's Delight and Fabric API. Leaves out mods that have no file for this version."""
    files, waiting, seen = {}, list(projects), {"R2OftAxM", "7vxePowz", "P7dR8mSH"}
    while waiting:
        project = waiting.pop(0)
        if project in seen:
            continue
        seen.add(project)
        versions = fetch_json(f"{MODRINTH}/project/{project}/version?loaders=%5B%22{loader}%22%5D&game_versions=%5B%22{minecraft}%22%5D")
        if versions:
            newest = max(versions, key=lambda v: v["date_published"])
            files[project] = modrinth_file(newest)
            waiting += [d["project_id"] for d in newest["dependencies"] if d["dependency_type"] == "required" and d["project_id"]]
    return files


def curse_file(project, file):
    return download(f"https://www.cursemaven.com/curse/maven/fd-{project}/{file}/fd-{project}-{file}.jar")


def newest_port(port, minecraft):
    """The newest file of a community port, or None if it does not support this version."""
    files = fetch_json(f"https://www.curseforge.com/api/v1/mods/{PORTS[port]}/files?pageIndex=0&pageSize=50&sort=dateCreated&sortDescending=true")["data"]
    files = [f for f in files if minecraft in f["gameVersions"]]
    return curse_file(PORTS[port], max(files, key=lambda f: f["dateCreated"])["id"]) if files else None


def pinned_farmers_delight(p):
    """The file that the target is built with."""
    group, project, version = p["farmersdelight_dependency"].split(":")
    if group == "curse.maven":
        return curse_file(project.rsplit("-", 1)[1], version)
    return modrinth_file(fetch_json(f"{MODRINTH}/version/{version}"))


def newest_loader(loader, minecraft):
    if loader == "fabric":
        return next(v["version"] for v in fetch_json("https://meta.fabricmc.net/v2/versions/loader") if v["stable"])
    if loader == "forge":
        promos = fetch_json("https://files.minecraftforge.net/net/minecraftforge/forge/promotions_slim.json")["promos"]
        return f"{minecraft}-{promos[f'{minecraft}-latest']}"
    if minecraft == "1.20.1":
        return NEOFORGE_1_20_1
    prefix = (minecraft[2:] if minecraft.startswith("1.") else minecraft if minecraft.count(".") == 2 else f"{minecraft}.0") + "."
    versions = fetch_json("https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/neoforge")["versions"]
    return [v for v in versions if v.startswith(prefix)][-1]


def jar_of(p, root=ROOT):
    """The finished jar of a target."""
    version = curseforge.properties(root / "gradle.properties")["mod_version"]
    name = f"WindowsillDelight-{p['loader']}-{p['minecraft_version']}-{version}.jar"
    found = list(root.glob(f"versions/**/build/libs/{name}"))
    if not found:
        raise RuntimeError(f"There is no {name}. Build it first.")
    return found[0]


def install(folder, p, loader, loader_version):
    """Installs a server and returns the command that starts it."""
    minecraft = p["minecraft_version"]
    run = [java(p["java_version"]), "-Xmx2G"]
    shutil.rmtree(folder, ignore_errors=True)
    if loader == "fabric":
        folder.mkdir(parents=True)
        installer = next(v["version"] for v in fetch_json("https://meta.fabricmc.net/v2/versions/installer") if v["stable"])
        jar = download(f"https://meta.fabricmc.net/v2/versions/loader/{minecraft}/{loader_version}/{installer}/server/jar",
                       f"fabric-server-{minecraft}-{loader_version}-{installer}.jar")
        return [*run, "-jar", str(jar), "nogui"]

    # Installing takes long, so keep a clean copy.
    clean = CACHE / f"{loader}-{loader_version}"
    if not (clean / "done").is_file():
        shutil.rmtree(clean, ignore_errors=True)
        clean.mkdir(parents=True)
        if loader == "forge":
            url = f"https://maven.minecraftforge.net/net/minecraftforge/forge/{loader_version}/forge-{loader_version}-installer.jar"
        else:
            name = "forge" if minecraft == "1.20.1" else "neoforge"
            url = f"https://maven.neoforged.net/releases/net/neoforged/{name}/{loader_version}/{name}-{loader_version}-installer.jar"
        installer = download(url, f"{loader}-{loader_version}-installer.jar")
        for attempt in range(4):
            done = subprocess.run([run[0], "-jar", str(installer), "--installServer"], cwd=clean, capture_output=True, text=True)
            if done.returncode == 0:
                break
            time.sleep(60)
        else:
            raise RuntimeError(f"Could not install {loader} {loader_version}:\n{done.stdout[-2000:]}")
        (clean / "done").touch()
    shutil.copytree(clean, folder)
    arguments = next(folder.glob("libraries/**/unix_args.txt")).relative_to(folder)
    return [*run, f"@{arguments}", "nogui"]


# ---- Running ----

class Server:
    """A running server, controlled through its console."""

    def __init__(self, command, folder, port, log):
        self.lines = queue.Queue()
        self.log = log
        self.count = 0
        properties = {
            "server-port": port, "server-ip": "127.0.0.1", "white-list": "false", "online-mode": "false", "enforce-secure-profile": "false", "spawn-protection": 0,
            "level-type": "minecraft\\:flat", "generate-structures": "false", "difficulty": "normal", "view-distance": 6, "simulation-distance": 6, "pause-when-empty-seconds": -1, "max-tick-time": -1,
            "sync-chunk-writes": "false", "level-seed": 0, "allow-flight": "true",
        }
        (folder / "server.properties").write_text("".join(f"{k}={v}\n" for k, v in properties.items()))
        # The test scripts only get here with --accept-eula.
        (folder / "eula.txt").write_text("eula=true\n")
        self.process = subprocess.Popen(command, cwd=folder, stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT,
                                        text=True, encoding="utf-8", errors="replace")
        threading.Thread(target=self._read, daemon=True).start()
        try:
            self.wait_for_line(r"Done \([\d.,]+s\)!", 600)
            # Only one of these exists. The settings of the server for this would also remove the foxes of the tests.
            self.ask("gamerule doMobSpawning false", "gamerule spawn_mobs false")
        except RuntimeError:
            self.kill()
            raise

    def _read(self):
        with open(self.log, "w", encoding="utf-8") as log:
            for line in self.process.stdout:
                log.write(line)
                log.flush()
                self.lines.put(line.rstrip())
        self.lines.put(None)

    def wait_for_line(self, pattern, seconds):
        """Returns everything up to the first line that matches."""
        end = time.time() + seconds
        seen = []
        while True:
            try:
                line = self.lines.get(timeout=max(0.01, end - time.time()))
            except queue.Empty:
                raise RuntimeError(f"Waited too long for {pattern!r}, see {self.log}") from None
            if line is None:
                self.lines.put(None)
                raise RuntimeError(f"The server stopped, see {self.log}")
            seen.append(line)
            if re.search(pattern, line):
                return seen

    def send(self, command):
        self.process.stdin.write(command + "\n")
        self.process.stdin.flush()

    def ask(self, *commands):
        """Runs commands and returns what the server says about them."""
        for command in commands:
            self.send(command)
        self.count += 1
        self.send(f"say sync-{self.count}-")
        return "\n".join(self.wait_for_line(rf"sync-{self.count}-", 180)[:-1])

    def stop(self):
        self.send("stop")
        self.process.wait(timeout=180)

    def kill(self):
        self.process.kill()
        self.process.wait()


def wait_until(check, seconds, pause=0.5):
    """Repeats a check until it returns something, and returns that."""
    end = time.time() + seconds
    while True:
        result = check()
        if result or time.time() > end:
            return result
        time.sleep(pause)


def pies_in(mod, namespace="farmersdelight"):
    """The items in the pies tag of a mod."""
    with zipfile.ZipFile(mod) as jar:
        name = next(n for n in jar.namelist() if re.fullmatch(rf"data/{namespace}/tags/items?/pies\.json", n))
        values = json.loads(jar.read(name))["values"]
    return [v if isinstance(v, str) else v["id"] for v in values]


class Dialect:
    """What commands look like in a version of Minecraft."""

    def __init__(self, p):
        self.old = p["minecraft_version"] == "1.20.1"
        self.new = p["line"] == "26.x"

    def item(self, name, count=1, cooled=False, slot=None):
        parts = [] if slot is None else [f"Slot:{slot}b"]
        parts += [f'id:"{name}"', f"Count:{count}b" if self.old else f"count:{count}"]
        if cooled:
            parts.append("tag:{windowsilldelight:{Cooled:1b}}" if self.old else 'components:{"windowsilldelight:cooled":{}}')
        return "{" + ",".join(parts) + "}"

    def give(self, name, cooled=False):
        """An item as it is written in /give and /item."""
        return name + ("" if not cooled else "{windowsilldelight:{Cooled:1b}}" if self.old else "[windowsilldelight:cooled={}]")

    def held(self, item):
        return f"equipment:{{mainhand:{item}}}" if self.new else f"HandItems:[{item},{{}}]"

    def rule(self, old, new):
        return new if self.new else old

    @staticmethod
    def flag(name, text):
        """Whether a boolean in saved data is on. New versions write true, older ones 1b."""
        return bool(re.search(rf"\b{name}: (1b|true)", text))

    @staticmethod
    def number(name, text, default=None):
        found = re.search(rf'\b{name}"?: (-?\d+)', text)
        return int(found[1]) if found else default


def has_block(jar, block):
    """Whether a mod has this block."""
    with zipfile.ZipFile(jar) as file:
        return "assets/{}/blockstates/{}.json".format(*block.split(":")) in file.namelist()


def woods(jar):
    """The woods that a jar has windowsills of."""
    with zipfile.ZipFile(jar) as file:
        return sorted(m[1] for m in (re.fullmatch(r"assets/windowsilldelight/blockstates/(\w+)_windowsill\.json", n) for n in file.namelist()) if m)
