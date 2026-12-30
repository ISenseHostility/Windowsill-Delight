"""Tests the finished jars on real servers, with the newest loader and Farmer's Delight. Only needs Python and Java.

    test_jars.py --accept-eula [--only 26.4.1-fabric,1.20.1-forge,...]

Build the jars first. --accept-eula says that you agree with https://aka.ms/MinecraftEULA.

Every server starts four times in the same world: with the last release, with the new jar, with changed settings, and
with a setting that makes no sense. Everything it downloads, and the logs, end up in the build folder.
"""
import argparse
import concurrent.futures
import json
import re
import shutil
import signal
import subprocess
import sys
import threading
import time
import traceback
import zipfile

import servers
from servers import ROOT, Dialect, Server, curseforge, wait_until

WORK = ROOT / "build/test-jars"
COOLING_TICKS = 3600
GROUND = -60
PRINTING = threading.Lock()


def last_release():
    """Name and commit of the last version that was published."""
    releases = json.loads((ROOT / "releases.json").read_text())
    published = [(version, r["commit"]) for version, r in releases.items() if r["status"] == "published"]
    return max(published, key=lambda r: [int(n) for n in r[0].split(".")])


def build_last_release(targets):
    version, commit = last_release()
    folder = ROOT / f"build/release-{version}"
    if not folder.is_dir():
        subprocess.run(["git", "worktree", "prune"], cwd=ROOT, check=True)
        subprocess.run(["git", "worktree", "add", "--detach", str(folder), commit], cwd=ROOT, check=True, capture_output=True)
    for name in targets:
        p = curseforge.all_targets()[name]
        try:
            servers.jar_of(p, folder)
        except RuntimeError:
            print(f"Building {name} of version {version}", flush=True)
            subprocess.run(["sh", "./gradlew", f":{name}:build"], cwd=folder, env=servers.gradle_environment(), check=True, stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    return folder


def cases(wanted):
    """Every combination of a jar, a loader and a Farmer's Delight to test."""
    for name, p in wanted.items():
        minecraft, loader = p["minecraft_version"], p["loader"]
        if p["line"] == "26.x" and loader == "neoforge":
            for port in servers.PORTS:
                yield f"{name}-{port}", name, p, loader, port
        else:
            for other in p.get("curseforge_loaders", loader).split(","):
                yield f"{minecraft}-{other}", name, p, other, None


def farmers_delight_for(p, port):
    if port:
        return servers.newest_port(port, p["minecraft_version"])
    project = "farmers-delight-refabricated" if p["loader"] == "fabric" else "farmers-delight"
    return servers.newest_on_modrinth(project, p["minecraft_version"], p["loader"])


class Case:
    def __init__(self, title, name, p, loader, port, number, old_root):
        self.title, self.name, self.p, self.loader, self.port, self.number, self.old_root = title, name, p, loader, port, number, old_root
        self.dialect = Dialect(p)
        self.folder = WORK / title / "server"
        self.failed = []
        self.passed = 0
        self.server = None

    def check(self, what, passed, details=""):
        with PRINTING:
            print(f"{'ok    ' if passed else 'FAILED'} {self.title}: {what}{'' if passed else f' ({str(details)[:600]})'}", flush=True)
        if passed:
            self.passed += 1
        else:
            self.failed.append(what)

    # ---- Commands ----

    def start(self, jar, log):
        mods = self.folder / "mods"
        shutil.rmtree(mods, ignore_errors=True)
        mods.mkdir()
        for file in (jar, self.farmers_delight, *self.libraries):
            shutil.copy(file, mods)
        self.server = Server(self.command, self.folder, 25600 + self.number, WORK / self.title / f"{log}.log")
        return self.server

    def stop(self):
        """Animals load after the rest of the world, so the next start could not remove these."""
        for _ in range(2):
            self.server.ask("kill @e[type=!player]")
            time.sleep(1)
        self.server.stop()

    def sill(self, x, y, z, data="", wood="oak", facing="south"):
        occupied = "true" if data else "false"
        self.server.send(f"setblock {x} {y} {z} windowsilldelight:{wood}_windowsill[facing={facing},occupied={occupied}]{{{data}}}")

    def pie(self, pie="farmersdelight:apple_pie", taken=0, ticks=0, cooled=False, gifts=()):
        """Saved data of a windowsill with a pie on it."""
        data = f"Pie:{self.dialect.item(pie)},SlicesTaken:{taken},CoolingTicks:{ticks},Cooled:{int(cooled)}b"
        return data + ("" if not gifts else ",Items:[" + ",".join(self.dialect.item(g, slot=i) for i, g in enumerate(gifts)) + "]")

    def block(self, x, y, z, path=""):
        answer = self.server.ask(f"data get block {x} {y} {z} {path}".rstrip())
        found = re.search(r"has the following (?:block|entity) data: (.*)", answer)
        return found[1] if found else ""

    def drops(self, x, y, z):
        """How many of each item lie around, and whether all pie slices among them are cooled."""
        answer = self.server.ask(f"execute positioned {x} {y} {z} as @e[type=item,distance=..9] run data get entity @s Item")
        counts, cooled = {}, True
        for line in re.findall(r"entity data: (\{.*)", answer):
            name = re.search(r'\bid: "([^"]+)"', line)[1]
            counts[name] = counts.get(name, 0) + Dialect.number("(?:C|c)ount", line, 1)
            cooled &= not name.endswith("_slice") or ("Cooled" in line or "windowsilldelight:cooled" in line)
        return counts, cooled

    def settings_file(self):
        names = ["config/windowsilldelight.json", "config/windowsilldelight-server.toml", "world/serverconfig/windowsilldelight-server.toml"]
        return next((self.folder / n for n in names if (self.folder / n).is_file()), None)

    def change_setting(self, name, value):
        file = self.settings_file()
        text, count = re.subn(rf'("?\b{name}"?\s*[=:]\s*)[^,\n]+', rf"\g<1>{value}", file.read_text())
        assert count == 1, f"{name} should be in {file} once"
        file.write_text(text)

    def settings(self):
        text = self.settings_file().read_text()
        return dict(re.findall(r'^\s*"?(\w+)"?\s*[=:]\s*([^,\n]+?),?\s*$', text, re.MULTILINE))

    # ---- A place with a pie and a fox ----

    def pen(self, x, z, pie, fox=""):
        """A small yard with walls around it, a pie on a windowsill at the back, and a fox."""
        y, send = GROUND, self.server.send
        send(f"execute positioned {x} {y} {z} run kill @e[type=!player,distance=..14]")
        send(f"fill {x - 5} {y} {z - 1} {x + 5} {y + 4} {z + 9} glass")
        send(f"fill {x - 4} {y} {z} {x + 4} {y + 4} {z + 8} air")
        self.sill(x, y + 1, z, pie)
        send(f"summon fox {x} {y} {z + 6} {{Tags:[\"pen{x}\"],PersistenceRequired:1b{fox}}}")

    def fox_holds(self, x):
        path = "equipment.mainhand" if self.dialect.new else "HandItems[0]"
        return self.server.ask(f"data get entity @e[type=fox,tag=pen{x},limit=1] {path}")

    def theft(self, x, z, what, gift=None):
        """Waits until a fox took a slice, and checks what it left. It may have come back when this looks."""
        data = wait_until(lambda: (d := self.block(x, GROUND + 1, z)) and Dialect.number("SlicesTaken", d, 0) > 0 and d, 120)
        self.check(f"{what} takes a slice", data, "no slice was stolen")
        if data:
            taken = Dialect.number("SlicesTaken", data)
            items = data.partition("Items: [")[2].partition("]")[0]
            left = re.findall(r'\bid: "([^"]+)"', items)
            self.check(f"{what} leaves {gift or 'a gift'}", len(left) == taken and gift in (None, left[0]), data)
            self.check(f"{what} takes one slice at a time", taken <= 1 + (Dialect.number("CoolingTicks", data) - 200) // 600, data)

    # ---- The four starts ----

    def run(self):
        self.farmers_delight = farmers_delight_for(self.p, self.port)
        if not self.farmers_delight:
            print(f"skip   {self.title}: this port has no file for it", flush=True)
            return
        loader_version = servers.newest_loader(self.loader, self.p["minecraft_version"])
        self.libraries = [servers.newest_on_modrinth("fabric-api", self.p["minecraft_version"], "fabric")] if self.loader == "fabric" else []
        self.command = servers.install(self.folder, self.p, self.loader, loader_version)
        self.jar = servers.jar_of(self.p)
        with zipfile.ZipFile(self.jar) as jar:
            tests = [n for n in jar.namelist() if "gametest" in n.lower() or "test_instance" in n or n.endswith("yard.nbt")]
        self.check(f"the jar has no tests in it, with {self.loader} {loader_version} and {self.farmers_delight.name}", not tests, tests)
        try:
            self.make_old_world()
            self.play()
            self.play_with_other_settings()
            self.play_with_wrong_setting()
        finally:
            if self.server and self.server.process.poll() is None:
                self.server.kill()

    KEPT = {"half a pie": (0, 40), "a cooled pie": (4, 40), "a warm pie": (8, 40)}

    def saved(self):
        kept = {what: self.block(x, GROUND, z) for what, (x, z) in self.KEPT.items()}
        kept["a chest"] = self.block(12, GROUND, 40)
        return kept

    def compare(self, what, before, after):
        for name, old in before.items():
            # The time is only saved once a second.
            same = re.sub(r"CoolingTicks: \d+", "", old) == re.sub(r"CoolingTicks: \d+", "", after[name])
            ticks = [Dialect.number("CoolingTicks", d, 0) for d in (old, after[name])]
            self.check(f"{name} is the same after {what}", old and same and ticks[0] - 20 <= ticks[1] < ticks[0] + 2400, f"{old} became {after[name]}")

    def make_old_world(self):
        server = self.start(servers.jar_of(self.p, self.old_root), "1-last-release")
        for start in range(0, 192, 96):
            server.send(f"forceload add {start} 0 {start + 95} 111")
        self.sill(0, GROUND, 40, self.pie(taken=2, ticks=1000, gifts=["minecraft:emerald", "minecraft:egg"]))
        self.sill(4, GROUND, 40, self.pie("farmersdelight:chocolate_pie", taken=1, ticks=COOLING_TICKS, cooled=True), wood="cherry")
        self.sill(8, GROUND, 40, self.pie("minecraft:pumpkin_pie", ticks=20), wood="warped", facing="east")
        item = self.dialect.item
        server.send(f"setblock 12 {GROUND} 40 chest{{Items:[" + ",".join([
            item("windowsilldelight:oak_windowsill", 5, slot=0), item("windowsilldelight:crimson_windowsill", 2, slot=1),
            item("farmersdelight:apple_pie_slice", 3, cooled=True, slot=2), item("farmersdelight:apple_pie_slice", 4, slot=3)]) + "]}")
        server.ask("save-all flush")
        self.old = self.saved()
        self.check("the last release makes a world", all(self.old.values()) and self.old["a chest"].lower().count("cooled") == 1, self.old)
        server.stop()

    def play(self):
        server = self.start(self.jar, "2-new-jar")
        self.compare("an update", self.old, self.saved())
        self.check("the settings are the defaults", {**self.settings(), "smellRadius": "16"}.items() >= {
            "coolingSeconds": "180", "cooledEffectMultiplier": "2.0", "foxesStealPies": "true", "smellRadius": "16"}.items(), self.settings())

        # Foxes take a while, so do the rest in the meantime.
        pens = {"a fox": 48, "a fox with a shard": 80, "a fox near a cooled pie": 112, "a fox near a tame dog": 144}
        shard = "," + self.dialect.held(self.dialect.item("minecraft:amethyst_shard"))
        self.pen(48, 20, self.pie(ticks=190))
        self.pen(80, 20, self.pie(ticks=190), shard)
        self.pen(112, 20, self.pie(ticks=COOLING_TICKS, cooled=True))
        self.pen(144, 20, self.pie(ticks=190))
        server.send(f"summon wolf 147 {GROUND} 26 {{Owner:[I;1,2,3,4],Sitting:1b,PersistenceRequired:1b}}")

        self.all_pies_and_woods()
        self.breaking()
        self.comparator()

        self.theft(pens["a fox"], 20, "a fox")
        self.theft(pens["a fox with a shard"], 20, "a fox with a shard", "minecraft:amethyst_shard")
        # By now the other two had at least as long.
        guarded = wait_until(lambda: (Dialect.number("CoolingTicks", d := self.block(144, GROUND + 1, 20), 0) > 800) and d, 120)
        self.check("a tame dog guards a pie", guarded and Dialect.number("SlicesTaken", guarded) == 0, guarded or self.block(144, GROUND + 1, 20))
        cooled = self.block(112, GROUND + 1, 20)
        self.check("foxes leave a cooled pie alone", Dialect.number("SlicesTaken", cooled) == 0, cooled)

        server.ask("save-all flush")
        self.before_restart = self.saved()
        self.stop()
        self.check_log("2-new-jar")

    def all_pies_and_woods(self):
        pies, woods = servers.pies_in(self.farmers_delight), servers.woods(self.jar)
        places = {(wood, pie): (2 * i, 2 * j) for i, wood in enumerate(woods) for j, pie in enumerate(pies)}
        for (wood, pie), (x, z) in places.items():
            self.sill(x, GROUND, z, self.pie(pie, ticks=COOLING_TICKS - 400), wood)
        first = {place: self.block(x, GROUND, z) for place, (x, z) in places.items()}
        wrong = [place for place, d in first.items() if not d or Dialect.flag("Cooled", d) or Dialect.number("CoolingTicks", d, 0) >= COOLING_TICKS]
        self.check(f"{len(pies)} pies steam on {len(woods)} woods", not wrong, wrong)
        # The clock stops at the moment that a pie is cooled.
        done = wait_until(lambda: all(Dialect.flag("Cooled", self.block(x, GROUND, z)) for x, z in places.values()), 120, 2)
        times = {Dialect.number("CoolingTicks", self.block(x, GROUND, z)) for x, z in places.values()}
        self.check("all of them are cooled after three minutes", done and times == {COOLING_TICKS}, times)

    def breaking(self):
        warm = self.pie(taken=0, ticks=10, gifts=["minecraft:emerald"])
        half = self.pie("farmersdelight:chocolate_pie", taken=1, ticks=COOLING_TICKS, cooled=True, gifts=["minecraft:egg", "minecraft:poppy"])
        fuse = "Fuse:0s" if self.dialect.old else "fuse:0s"
        ways = {"broken": "setblock {} air destroy", "blown up": f"summon tnt {{}} {{{{{fuse}}}}}"}
        for i, (way, command) in enumerate(ways.items()):
            for j, (data, contents) in enumerate([
                (warm, {"farmersdelight:apple_pie": 1, "minecraft:emerald": 1}),
                (half, {"farmersdelight:chocolate_pie_slice": 3, "minecraft:egg": 1, "minecraft:poppy": 1}),
            ]):
                x, z = 4 + 24 * j, 60 + 20 * i
                expected = {**contents, "windowsilldelight:birch_windowsill": 1}
                self.server.send(f"fill {x - 3} {GROUND - 1} {z - 3} {x + 3} {GROUND - 1} {z + 3} obsidian")
                self.sill(x, GROUND, z, data, "birch")
                self.server.send(command.format(f"{x} {GROUND} {z}"))

                def everything():
                    counts, cooled = self.drops(x, GROUND, z)
                    # Blowing up loosens some of the ground.
                    return cooled and {k: v for k, v in counts.items() if not k.endswith(("dirt", "grass_block", "seeds"))} == expected
                self.check(f"a windowsill with {'a warm' if j == 0 else 'a cooled half'} pie that is {way} drops everything", wait_until(everything, 20), self.drops(x, GROUND, z))

    def comparator(self):
        self.server.send(f"fill 59 {GROUND - 1} 60 62 {GROUND - 1} 62 stone")
        self.sill(60, GROUND, 61, self.pie(ticks=0))
        self.server.send(f"setblock 61 {GROUND} 61 comparator[facing=west]")
        signals = []
        for taken in (1, 2, 3, 0):
            self.server.send(f"data merge block 60 {GROUND} 61 {{SlicesTaken:{taken}}}")
            wait_until(lambda: Dialect.number("OutputSignal", self.block(61, GROUND, 61)) == 4 - taken, 20)
            signals.append(Dialect.number("OutputSignal", self.block(61, GROUND, 61)))
        self.check("a comparator counts the slices", signals == [3, 2, 1, 4], signals)

    def play_with_other_settings(self):
        self.change_setting("coolingSeconds", 10)
        self.change_setting("cooledEffectMultiplier", "3.0")
        self.change_setting("foxesStealPies", "false")
        changed = self.settings()
        server = self.start(self.jar, "3-changed-settings")
        self.compare("a restart", {k: v for k, v in self.before_restart.items() if k in ("a cooled pie", "a chest")}, self.saved())
        half = self.block(0, GROUND, 40)
        self.check("gifts and slices are the same after a restart", Dialect.number("SlicesTaken", half) == 2 and "minecraft:emerald" in half and "minecraft:egg" in half, half)

        self.pen(48, 20, self.pie(ticks=0))
        cooled = wait_until(lambda: Dialect.flag("Cooled", d := self.block(48, GROUND + 1, 20)) and d, 60)
        self.check("a pie cools as fast as the settings say", cooled and Dialect.number("CoolingTicks", cooled) == 200, cooled)
        self.check("the settings are kept", self.settings().items() >= changed.items(), f"{changed} became {self.settings()}")
        self.change_setting("coolingSeconds", 3600)
        self.stop()

        server = self.start(self.jar, "3-no-thieves")
        self.pen(48, 20, self.pie(ticks=190))
        safe = wait_until(lambda: Dialect.number("CoolingTicks", d := self.block(48, GROUND + 1, 20), 0) > 700 and d, 120)
        self.check("foxes do not steal when that is turned off", safe and Dialect.number("SlicesTaken", safe) == 0, safe)
        self.stop()
        self.check_log("3-changed-settings")
        self.check_log("3-no-thieves")

    def play_with_wrong_setting(self):
        self.change_setting("foxesStealPies", "true")
        self.change_setting("coolingSeconds", '"banana"')
        server = self.start(self.jar, "4-wrong-setting")
        rule = self.dialect.rule("mobGriefing", "mob_griefing")
        server.send(f"gamerule {rule} false")
        self.pen(48, 20, self.pie(ticks=190))
        self.sill(20, GROUND, 40, self.pie(ticks=COOLING_TICKS - 100))
        safe = wait_until(lambda: Dialect.number("CoolingTicks", d := self.block(48, GROUND + 1, 20), 0) > 700 and d, 120)
        self.check("foxes respect the game rule", safe and Dialect.number("SlicesTaken", safe) == 0, safe)
        data = self.block(20, GROUND, 40)
        self.check("a wrong setting becomes the default", Dialect.flag("Cooled", data) and Dialect.number("CoolingTicks", data) == COOLING_TICKS, data)
        server.send(f"gamerule {rule} true")
        # This one was robbed just before it was saved.
        self.pen(80, 20, self.pie(taken=1, ticks=300, gifts=["minecraft:egg"]))
        self.theft(48, 20, "a fox that may again")
        holds = self.fox_holds(48)
        self.check("the fox holds the slice", "farmersdelight:apple_pie_slice" in holds, holds)
        patient = wait_until(lambda: Dialect.number("SlicesTaken", d := self.block(80, GROUND + 1, 20), 0) > 1 and d, 120)
        self.check("the next fox waits half a minute, also after a restart", patient and Dialect.number("CoolingTicks", patient) >= 900, patient)
        self.stop()

    def check_log(self, log):
        text = (WORK / self.title / f"{log}.log").read_text(encoding="utf-8")
        wrong = [line for line in text.splitlines() if re.search(r"/(WARN|ERROR|FATAL)\]", line) and re.search("windowsill ?delight", line, re.IGNORECASE) or "at isensehostility" in line]
        self.check(f"the log {log} has nothing to complain about", not wrong, wrong[:3])


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true", required=True)
    parser.add_argument("--only", default="all", help="targets, or parts of a target like 1.20.1-neoforge or 26.3-neoforge-modern")
    parser.add_argument("--jobs", type=int, default=2, help="how many servers run at the same time")
    args = parser.parse_args()
    # Also stops the servers when this script is stopped.
    signal.signal(signal.SIGTERM, lambda *_: sys.exit("Stopped"))

    everything = list(cases(curseforge.all_targets()))
    wanted = args.only.split(",")
    chosen = [c for c in everything if args.only == "all" or c[0] in wanted or c[1] in wanted]
    if not chosen:
        sys.exit(f"Choose from: {', '.join(c[0] for c in everything)}")
    old_root = build_last_release(dict.fromkeys(c[1] for c in chosen))

    def run(number, chosen_case):
        case = Case(*chosen_case, everything.index(chosen_case), old_root)
        try:
            case.run()
        except Exception as error:  # A server that does not start should not stop the others.
            case.check("the test gets to the end", False, f"{error}\n{traceback.format_exc()}")
        return case

    with concurrent.futures.ThreadPoolExecutor(args.jobs) as pool:
        done = list(pool.map(run, range(len(chosen)), chosen))
    failed = [f"{case.title}: {what}" for case in done for what in case.failed]
    print(f"\n{sum(case.passed for case in done)} checks passed, {len(failed)} failed")
    for line in failed:
        print(f"FAILED {line}")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
