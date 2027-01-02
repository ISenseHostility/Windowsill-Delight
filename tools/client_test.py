"""Plays the real game on a real server, with the mouse and keyboard, and takes screenshots of everything there is to see.

    client_test.py --accept-eula --only 26.4.1-fabric[,1.20.1-forge,...] [--players 2]

Build the jars first. Needs Linux with Xvfb, xdotool, ImageMagick, Pillow, and Mesa with EGL. --accept-eula says that you
agree with https://aka.ms/MinecraftEULA. The server runs the finished jar, and the game is started by Gradle.
The screenshots end up in build/client-test/<target>/screenshots. The script only checks some of them, so look at them all.
"""
import argparse
import os
import re
import shutil
import signal
import subprocess
import sys
import tempfile
import time
import traceback

from PIL import Image, ImageChops, ImageStat

import servers
from servers import ROOT, Dialect, curseforge, wait_until
from test_jars import COOLING_TICKS, GROUND, Case

WORK = ROOT / "build/client-test"
WIDTH, HEIGHT = 1280, 720
# Where the tooltip of the second slot is.
TOOLTIP = (515, 420, 900, 540)
OPTIONS = ["pauseOnLostFocus:false", "onboardAccessibility:false", "tutorialStep:none", "joinedFirstServer:true", "skipMultiplayerWarning:true",
           "guiScale:2", "renderDistance:6", "simulationDistance:5", "maxFps:60", "enableVsync:false", "lang:en_us", "fov:0.0", "bobView:false",
           "soundCategory_master:0.0", "chatVisibility:2", "toggleCrouch:false", "realmsNotifications:false", "renderClouds:\"false\""]


class Game:
    """The game of one player, on a screen of its own."""

    def __init__(self, target, p, name, port, display, folder, world=None, mods=()):
        self.name, self.display, self.folder = name, f":{display}", folder
        project = ROOT / f"versions/{p['line']}/{p['loader']}" / (p["minecraft_version"] if p["line"] == "26.x" else "")
        run = project / "run"
        if name != "Baker":
            run /= name.lower()
        for old in ("saves", "config", "screenshots", "logs", "mods"):
            shutil.rmtree(run / old, ignore_errors=True)
        (run / "mods").mkdir(parents=True)
        for file in mods:
            shutil.copy(file, run / "mods")
        if world:
            shutil.copytree(world, run / "saves/house", ignore=shutil.ignore_patterns("session.lock"))
        (run / "options.txt").write_text("\n".join(OPTIONS) + "\n")

        self.run = run
        arguments = ["--username", name, "--width", str(WIDTH), "--height", str(HEIGHT)]
        arguments += ["--quickPlaySingleplayer", "house"] if world else ["--quickPlayMultiplayer", f"127.0.0.1:{port}"]
        quoted = ", ".join(f"'{a}'" for a in arguments)
        init = folder / f"{name}.gradle"
        init.write_text(f"""allprojects {{ p ->
    if (p.name != '{target}') return
    p.afterEvaluate {{
        def loom = p.extensions.findByName('loom')
        if (loom != null) {{
            loom.runs.client {{ programArgs({quoted}); vmArg('-Xmx2G'); runDir = '{os.path.relpath(run, project)}' }}
        }} else {{
            def runs = (p.extensions.findByName('neoForge') ?: p.extensions.findByName('legacyForge')).runs
            runs.client {{ programArguments.addAll({quoted}); jvmArguments.add('-Xmx2G'); gameDirectory = new File('{run}') }}
        }}
    }}
}}
""")
        self.screen = subprocess.Popen(["Xvfb", self.display, "-screen", "0", f"{WIDTH}x{HEIGHT}x24"], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
        runtime = tempfile.mkdtemp(prefix="windowsill-")
        self.environment = {**servers.gradle_environment(), "DISPLAY": self.display, "LIBGL_ALWAYS_SOFTWARE": "1", "SDL_VIDEO_FORCE_EGL": "1",
                            "SDL_VIDEO_X11_FORCE_EGL": "1", "SDL_VIDEODRIVER": "x11", "XDG_RUNTIME_DIR": runtime}
        self.log = folder / f"{name}.log"
        with open(self.log, "w") as log:
            self.process = subprocess.Popen(
                ["sh", "./gradlew", "--no-daemon", "--project-cache-dir", str(folder / f"gradle-{name}"), "-I", str(init), f":{target}:runClient"],
                cwd=ROOT, env=self.environment, stdout=log, stderr=subprocess.STDOUT, start_new_session=True)

    def do(self, *arguments):
        return subprocess.run(["xdotool", *map(str, arguments)], env=self.environment, capture_output=True, text=True).stdout

    def focus(self):
        window = self.do("search", "--name", "Minecraft").split()
        if window:
            self.do("windowfocus", window[-1])

    def key(self, name, pause=0.6):
        self.do("keydown", name)
        time.sleep(0.1)
        self.do("keyup", name)
        time.sleep(pause)

    def click(self, button=3, hold=0.1):
        self.do("mousedown", button)
        time.sleep(hold)
        self.do("mouseup", button)
        time.sleep(0.4)

    def move(self, x, y, pause=0.6):
        # The game only notices a mouse that moves.
        self.do("mousemove", x - 6, y - 6)
        time.sleep(0.1)
        self.do("mousemove", x, y)
        time.sleep(pause)

    def shot(self, name):
        file = self.folder / "screenshots" / f"{name}.png"
        file.parent.mkdir(exist_ok=True)
        subprocess.run(["import", "-window", "root", str(file)], env=self.environment, check=True)
        return Image.open(file).convert("RGB")

    def close(self):
        if self.process.poll() is None:
            os.killpg(self.process.pid, signal.SIGTERM)
            try:
                self.process.wait(30)
            except subprocess.TimeoutExpired:
                os.killpg(self.process.pid, signal.SIGKILL)
                self.process.wait()
        self.screen.terminate()
        self.screen.wait()
        # The in-game tests may use the same folder.
        shutil.rmtree(self.run / "mods", ignore_errors=True)


def difference(a, b, box=None):
    """How much two screenshots differ, from 0 to 255."""
    if box:
        a, b = a.crop(box), b.crop(box)
    return sum(ImageStat.Stat(ImageChops.difference(a, b)).mean) / 3


class ClientCase(Case):
    """Uses the server of the other test script, but with the Farmer's Delight that the game is built with."""

    def __init__(self, name, p, number, players):
        super().__init__(name, name, p, p["loader"], None, number, None)
        self.work = WORK / name
        self.folder = self.work / "server"
        self.players = players
        self.games = []

    def tp(self, x, y, z, yaw=180, pitch=0, player="Baker"):
        self.server.ask(f"tp {player} {x} {y} {z} {yaw} {pitch}")
        time.sleep(0.8)

    def hold(self, item, slot="weapon.mainhand", count=1, player="Baker"):
        self.server.ask(f"item replace entity {player} {slot} with {item} {count}")
        time.sleep(0.4)

    def inventory(self, player="Baker"):
        return self.server.ask(f"data get entity {player} Inventory")

    def join(self, *names, mods=()):
        for i, name in enumerate(names):
            # One after the other, because Gradle writes the settings of both to the same files.
            game = Game(self.name, self.p, name, 25600 + self.number, 90 + 2 * self.number + i, self.work, mods=mods)
            self.games.append(game)

            def joined():
                if game.process.poll() is not None:
                    raise RuntimeError(f"The game stopped, see {game.log}")
                return "data:" in self.server.ask(f"data get entity {game.name} Health")
            if not wait_until(joined, 900, 3):
                game.shot("did-not-join")
                raise RuntimeError(f"{game.name} did not join, see {game.log}")
            game.focus()
            self.server.ask(f"gamemode survival {game.name}")
        # The world takes a while to show up.
        time.sleep(12)

    def leave(self):
        for game in self.games:
            game.close()
        self.games = []

    def run(self):
        shutil.rmtree(self.work, ignore_errors=True)
        self.work.mkdir(parents=True)
        (self.work / "screenshots").mkdir()
        self.farmers_delight = servers.pinned_farmers_delight(self.p)
        self.libraries = [servers.newest_on_modrinth("fabric-api", self.p["minecraft_version"], "fabric")] if self.loader == "fabric" else []
        self.command = servers.install(self.folder, self.p, self.loader, servers.newest_loader(self.loader, self.p["minecraft_version"]))
        self.jar = servers.jar_of(self.p)
        try:
            self.begin("server")
            self.build_house()
            self.join("Baker")
            game = self.games[0]
            self.play_like_a_player(game)
            self.foxes(game)
            self.cat(game)
            self.look_around(game)
            self.items(game)
            self.advancements(game)
            self.tooltip(game, "tooltip-default")
            self.leave()
            self.server.stop()
            if self.loader == "neoforge":
                self.settings_screen()

            self.change_setting("cooledEffectMultiplier", "3.0")
            self.begin("server-changed-settings")
            self.join(*["Baker", "Taster"][:self.players])
            self.tooltip(self.games[0], "tooltip-times-three")
            default, three = (Image.open(self.work / f"screenshots/{n}-cooled.png").convert("RGB") for n in ("tooltip-default", "tooltip-times-three"))
            self.check("the tooltip follows the settings of the server", difference(default, three, TOOLTIP) > 0.005)
            if self.players > 1:
                self.together(*self.games)
            self.leave()
            self.server.stop()
            self.pies_of_other_add_ons()
        finally:
            self.leave()
            if self.server and self.server.process.poll() is None:
                self.server.stop()

    def begin(self, log, add_ons=()):
        mods = self.folder / "mods"
        shutil.rmtree(mods, ignore_errors=True)
        mods.mkdir()
        for file in (self.jar, self.farmers_delight, *self.libraries, *add_ons):
            shutil.copy(file, mods)
        self.server = servers.Server(self.command, self.folder, 25600 + self.number, self.work / f"{log}.log")
        rule = self.dialect.rule
        self.server.ask("time set 6000", f"gamerule {rule('doDaylightCycle', 'advance_time')} false", f"gamerule {rule('doWeatherCycle', 'advance_weather')} false",
                        f"gamerule {rule('doMobSpawning', 'spawn_mobs')} false", "forceload add 0 0 95 95", f"setworldspawn 20 {GROUND} 20")

    # ---- What there is to see ----

    def build_house(self):
        """One wall with a windowsill of every wood, and one with every pie in every state."""
        send = self.server.send
        self.woods, self.pies = servers.woods(self.jar), servers.pies_in(self.farmers_delight)
        for z, count in ((10, len(self.woods)), (40, 4 * len(self.pies))):
            send(f"fill 9 {GROUND} {z - 1} {10 + 2 * count} {GROUND + 6} {z - 1} spruce_planks")
            send(f"fill 9 {GROUND + 7} {z - 5} {10 + 2 * count} {GROUND + 7} {z} spruce_slab")
        for i, wood in enumerate(self.woods):
            for y in (GROUND + 1, GROUND + 4):
                send(f"setblock {10 + 2 * i} {y} 9 glass")
                self.sill(10 + 2 * i, y, 10, self.pie(self.pies[i % len(self.pies)]) if y == GROUND + 1 and i % 2 else "", wood)
        for i, pie in enumerate(self.pies):
            for taken in range(4):
                x = 10 + 8 * i + 2 * taken
                send(f"setblock {x} {GROUND + 1} 39 glass")
                gifts = ["minecraft:emerald", "minecraft:sweet_berries", "minecraft:feather"][:taken]
                self.sill(x, GROUND + 1, 40, self.pie(pie, taken=taken, ticks=COOLING_TICKS, cooled=True, gifts=gifts))
                self.sill(x, GROUND + 3, 40, self.pie(pie, taken=taken, ticks=COOLING_TICKS, cooled=True))

    def look_around(self, game):
        self.server.ask("gamemode spectator Baker")
        time.sleep(1)
        game.key("F1")
        middle = 10 + len(self.woods)
        for i in range(0, len(self.woods), 5):
            self.tp(12.5 + 2 * i, GROUND + 0.2, 15, 180, 0)
            game.shot(f"woods-front-{i // 5 + 1}")
        self.tp(8.5, GROUND + 0.2, 12.5, -115, 12)
        game.shot("woods-side")
        self.tp(middle, GROUND, 11.8, 180, -45)
        game.shot("woods-below")
        for i, pie in enumerate(self.pies):
            self.tp(13.5 + 8 * i, GROUND + 1.2, 43.6, 180, 25)
            game.shot(f"pie-{pie.split(':')[1]}")
        self.tp(15.5, GROUND + 0.6, 42.2, 180, 35)
        game.shot("gifts-close")
        self.sill(10, GROUND + 1, 62, self.pie(taken=3, ticks=COOLING_TICKS, cooled=True, gifts=["minecraft:snowball", "minecraft:fern", "minecraft:salmon"]))
        self.server.ask(f"summon fox 11.8 {GROUND} 61.6 {{Type:\"snow\",NoAI:1b,Rotation:[150f,0f]}}")
        self.tp(11.2, GROUND + 0.6, 64.4, 170, 35)
        game.shot("gifts-snow")
        self.server.ask("kill @e[type=fox]", "setblock 10 -59 62 air")

        plants = [None, "poppy", "fern", "cactus", "azalea", "bamboo", "oak_sapling", "red_mushroom", "crimson_fungus", "blue_orchid"]
        self.server.send(f"fill 9 {GROUND} 79 {10 + 2 * len(plants)} {GROUND + 4} 79 spruce_planks")
        for i, plant in enumerate(plants):
            self.server.send(f"setblock {10 + 2 * i} {GROUND + 1} 79 glass")
            self.sill(10 + 2 * i, GROUND + 1, 80, self.flower_pot(plant and f"minecraft:{plant}"), self.woods[i])
        for i in range(0, len(plants), 5):
            self.tp(14.5 + 2 * i, GROUND + 0.6, 84, 180, 10)
            game.shot(f"flower-pots-{i // 5 + 1}")
        # Next to real ones, which should look the same.
        self.server.send(f"setblock 11 {GROUND + 1} 80 potted_poppy")
        self.server.send(f"setblock 13 {GROUND + 1} 80 potted_fern")
        self.tp(12.2, GROUND + 0.5, 82, 165, 20)
        game.shot("flower-pots-close")

        # Steam moves, and a cooled pie does not.
        self.sill(10, GROUND + 1, 60, self.pie(ticks=0))
        self.tp(10.5, GROUND + 0.6, 62.5, 180, 10)
        box = (400, 100, 880, 420)
        shots = [game.shot(f"steam-{i}") for i in range(8)]
        self.check("a warm pie steams", max(difference(shots[0], s, box) for s in shots[1:]) > 0.05)
        self.sill(10, GROUND + 1, 60, self.pie(ticks=COOLING_TICKS, cooled=True), wood="birch")
        # The first windowsill dropped its pie, and that moves too.
        self.server.ask("kill @e[type=item]")
        time.sleep(6)
        shots = [game.shot("no-steam") for _ in range(4)]
        self.check("a cooled pie does not steam", max(difference(shots[0], s, box) for s in shots[1:]) < 0.05)
        game.key("F1")

    def pies_of_other_add_ons(self):
        if self.name in ("1.20.1-fabric", "1.20.1-forge", "1.21.1-fabric"):
            # The names in the code of these are different in a finished jar. The other test script does test them.
            print(f"skip   {self.title}: a game that is started by Gradle cannot load the finished jars of add-ons", flush=True)
            return
        # Methods without a name are numbered differently in a game that Gradle made, and this one changes one of them.
        files, pies = self.add_ons(without=["muffins-thais-delight"] if self.loader == "neoforge" else [])
        if not pies:
            print(f"skip   {self.title}: there are no add-ons with pies for it", flush=True)
            return
        self.begin("server-add-ons", files)
        z = 90
        self.server.send(f"fill 9 {GROUND} {z - 1} {10 + 2 * len(pies)} {GROUND + 5} {z - 1} spruce_planks")
        for i, pie in enumerate(pies):
            self.sill(10 + 2 * i, GROUND + 1, z, self.pie(pie, ticks=COOLING_TICKS, cooled=True))
            self.sill(10 + 2 * i, GROUND + 3, z, self.pie(pie, taken=1 + i % 3, ticks=COOLING_TICKS, cooled=True, gifts=["minecraft:salmon"]))
        self.join("Baker", mods=files)
        game = self.games[0]
        x, y = 10, GROUND + 1
        self.server.ask("clear Baker", f"setblock {x} {y} {z} air")
        self.sill(x, y, z)
        self.tp(x + 0.5, GROUND, z + 2.2, 180, 21)
        self.hold(pies[0])
        game.click()
        self.check(f"{pies[0]} goes on the windowsill", wait_until(lambda: f'"{pies[0]}"' in self.block(x, y, z), 10) and pies[0] not in self.inventory(), self.block(x, y, z))
        self.server.ask("gamemode spectator Baker")
        time.sleep(1)
        game.key("F1")
        for i in range(0, len(pies), 4):
            self.tp(13.5 + 2 * i, GROUND + 2.6, z + 4.2, 180, 30)
            game.shot(f"add-ons-{i // 4 + 1}")
        self.leave()

    # ---- Playing ----

    def play_like_a_player(self, game):
        """Everything someone does with a windowsill, with the mouse and the keyboard."""
        x, y, z = 30, GROUND + 1, 70
        self.server.send(f"fill 28 {GROUND} 69 32 {GROUND + 3} 69 spruce_planks")
        self.sill(x, y, z)
        # A player looks from a height of 1.62, or a bit less when sneaking.
        self.tp(x + 0.5, GROUND, z + 2.2, 180, 21)
        self.server.ask("clear Baker")
        time.sleep(1)
        empty = game.shot("play-0-empty-windowsill")
        self.hold("farmersdelight:apple_pie")
        game.shot("play-1-holding-a-pie")
        game.click()
        on_sill = lambda: self.block(x, y, z)  # noqa: E731
        self.check("a pie goes on the windowsill", wait_until(lambda: "farmersdelight:apple_pie" in on_sill(), 10) and "apple_pie" not in self.inventory(), on_sill())
        shelf = (420, 250, 860, 480)
        self.check("the pie can be seen", difference(empty, game.shot("play-2-pie-on-windowsill"), shelf) > 2)

        self.tp(x + 0.5, GROUND, z + 2.2, 180, 5)
        game.do("keydown", "Shift_L")
        time.sleep(0.8)
        game.click()
        game.do("keyup", "Shift_L")
        self.tp(x + 0.5, GROUND, z + 2.2, 180, 21)
        self.check("a warm pie comes back", "farmersdelight:apple_pie" in self.inventory() and "Pie:" not in on_sill(), on_sill())
        # The steam takes a while to disappear.
        self.server.ask("clear Baker")
        gone = wait_until(lambda: difference(empty, game.shot("play-2-pie-is-gone"), shelf) < 0.5, 15, 1)
        self.check("the pie can no longer be seen", gone, difference(empty, game.shot("play-2-pie-is-gone"), shelf))

        self.hold("farmersdelight:apple_pie")
        game.click()
        self.hold("farmersdelight:iron_knife")
        game.click()
        self.check("a knife cuts a slice", wait_until(lambda: Dialect.number("SlicesTaken", on_sill()) == 1, 10), on_sill())
        self.tp(x + 0.5, GROUND, z + 1.2, 180, 21)
        self.check("the slice can be picked up", wait_until(lambda: "farmersdelight:apple_pie_slice" in self.inventory(), 10), self.inventory())
        self.tp(x + 0.5, GROUND, z + 2.2, 180, 21)

        self.check("a warm slice is no advancement", not self.reached("cooled_slice"))
        for cooled, what, least, most in ((False, "warm", 15, 30), (True, "cooled", 45, 60)):
            self.server.ask("clear Baker", "effect clear Baker", f"effect give Baker hunger 60 200")
            wait_until(lambda: Dialect.number("data", self.server.ask("data get entity Baker foodLevel"), 20) < 14, 60)
            self.server.ask("effect clear Baker", f"data merge block {x} {y} {z} {{Cooled:{int(cooled)}b,SlicesTaken:1}}")
            time.sleep(0.5)
            game.click()
            self.check(f"a bare hand eats a {what} slice", wait_until(lambda: Dialect.number("SlicesTaken", on_sill()) == 2, 10), on_sill())
            effects = self.server.ask("data get entity Baker " + ("ActiveEffects" if self.dialect.old else "active_effects"))
            ticks = Dialect.number("(?:D|d)uration", effects, 0)
            self.check(f"a {what} slice gives speed for the right time", least * 20 <= ticks <= most * 20, effects)

        self.server.ask("effect clear Baker", f"data merge block {x} {y} {z} {{Items:[{self.dialect.item('minecraft:emerald', slot=0)}]}}")
        time.sleep(0.5)
        game.shot("play-3-a-gift")
        game.click()
        self.check("a bare hand takes the gift", wait_until(lambda: "minecraft:emerald" in self.inventory(), 10)
                   and "Items" not in on_sill() and Dialect.number("SlicesTaken", on_sill()) == 2, on_sill())
        game.shot("play-4-advancement")
        self.server.ask("clear Baker")
        self.hold("minecraft:iron_axe")
        self.tp(x + 0.5, GROUND, z + 1.6, 180, 24)
        # Not any longer than it takes, or the axe also breaks the wall behind it and the drops fly out of the house.
        game.do("mousedown", 1)
        broken = wait_until(lambda: not on_sill(), 15, 0.05)
        game.do("mouseup", 1)
        self.check("an axe breaks the windowsill", broken, on_sill())
        self.tp(x + 0.5, GROUND, z + 0.8)
        self.check("the windowsill and its slices can be picked up", wait_until(
            lambda: (i := self.inventory()) and "windowsilldelight:oak_windowsill" in i and "apple_pie_slice" in i, 15), self.inventory())

        self.hold("windowsilldelight:oak_windowsill")
        self.tp(x + 0.5, GROUND, z + 2.2, 180, 8)
        game.click()
        self.check("a windowsill goes on the wall", wait_until(lambda: "windowsilldelight:windowsill" in on_sill(), 10), on_sill())

        self.flower_pot_like_a_player(game, x, y, z)

    def flower_pot_like_a_player(self, game, x, y, z):
        on_sill = lambda: self.block(x, y, z)  # noqa: E731
        shelf = (420, 150, 860, 480)
        self.server.ask("clear Baker", "kill @e[type=item]")
        self.tp(x + 0.5, GROUND, z + 2.2, 180, 21)
        time.sleep(1)
        empty = game.shot("pot-0-empty-windowsill")
        self.hold("minecraft:flower_pot")
        game.click()
        self.check("a flower pot goes on the windowsill", wait_until(lambda: "Pot:" in on_sill(), 10) and "flower_pot" not in self.inventory(), on_sill())
        game.shot("pot-1-on-windowsill")
        self.hold("minecraft:poppy")
        game.click()
        self.check("a poppy goes in the flower pot", wait_until(lambda: "Plant:" in on_sill(), 10) and "poppy" not in self.inventory(), on_sill())
        time.sleep(1)
        self.check("the flower pot can be seen", difference(empty, game.shot("pot-2-with-poppy"), shelf) > 1)
        game.click()
        self.check("a bare hand takes the poppy", wait_until(lambda: "minecraft:poppy" in self.inventory(), 10) and "Plant:" not in on_sill() and "Pot:" in on_sill(), on_sill())
        self.server.ask("clear Baker")
        time.sleep(0.5)
        game.click()
        self.check("a bare hand then takes the flower pot", wait_until(lambda: "minecraft:flower_pot" in self.inventory(), 10) and "Pot:" not in on_sill(), on_sill())
        self.server.ask("clear Baker")
        gone = wait_until(lambda: difference(empty, game.shot("pot-3-is-gone"), shelf) < 0.5, 15, 1)
        self.check("the flower pot can no longer be seen", gone, difference(empty, game.shot("pot-3-is-gone"), shelf))

    def foxes(self, game):
        self.server.ask("clear Baker", "effect clear Baker")
        self.pen(48, 20, self.pie(ticks=0))
        self.tp(51.5, GROUND, 27.5, 150, 15)
        self.server.ask(f"data merge block 48 {GROUND + 1} 20 {{CoolingTicks:190}}")
        safe = wait_until(lambda: Dialect.number("CoolingTicks", d := self.block(48, GROUND + 1, 20), 0) > 700 and d, 120)
        self.check("foxes stay away from a player who stands", safe and Dialect.number("SlicesTaken", safe) == 0, safe)
        game.do("keydown", "Shift_L")
        time.sleep(1)
        self.tp(51.5, GROUND, 24.5, 135, 20)
        # One picture after another, until the fox is gone with its slice.
        stolen, last, end = None, 0, time.time() + 120
        near = f"execute positioned 48.5 {GROUND} 21.5 run data get entity @e[type=fox,tag=pen48,distance=..6,limit=1] Pos"
        while time.time() < end and last < 40:
            data = self.block(48, GROUND + 1, 20)
            if not stolen and Dialect.number("SlicesTaken", data, 0) > 0:
                stolen, end = data, time.time() + 4
            if stolen or Dialect.number("CoolingTicks", data, 0) > 190 and "data:" in self.server.ask(near):
                last += 1
                game.shot(f"fox-{last:02}{'-with-slice' if stolen else ''}")
        game.do("keyup", "Shift_L")
        self.check("a fox steals from a player who sneaks", stolen and "Items" in stolen, stolen)
        self.server.ask("kill @e[type=fox]")

    def cat_on_sill(self, x, z):
        """Whether there is a cat on the windowsill of a pen."""
        return "data:" in self.server.ask(f"execute positioned {x + 0.5} {GROUND + 1.125} {z + 0.5} run data get entity @e[type=cat,distance=..0.45,limit=1] Pos")

    def cat(self, game):
        """A cat takes a nap, and makes room when the player puts down a pie."""
        x, y, z = 80, GROUND + 1, 20
        self.server.ask("clear Baker", "effect clear Baker")
        # A tame cat does nothing by itself unless its owner is there.
        owner = re.search(r"\[I; ?[-\d, ]+\]", self.server.ask("data get entity Baker UUID"))[0]
        self.pen(x, z, "")
        # The player goes first, or the cat teleports to where its owner was. Not in its way, because animals push players around.
        self.tp(x + 3.5, GROUND, z + 3.5, 135, 15)
        self.server.ask("kill @e[type=fox]", f"summon cat {x} {GROUND} {z + 6} {{Tags:[\"pen{x}\"],Owner:{owner},PersistenceRequired:1b}}")
        self.check("a cat naps next to a player", wait_until(lambda: self.cat_on_sill(x, z), 120))
        self.tp(x + 0.5, GROUND, z + 3, 180, 25)
        time.sleep(3)
        game.shot("cat-front")
        self.tp(x + 2.5, GROUND, z + 1.5, 115, 20)
        game.shot("cat-side")
        self.tp(x + 0.5, GROUND, z + 1.3, 180, 45)
        time.sleep(6)
        self.check("a cat keeps napping while a player leans on the windowsill", self.cat_on_sill(x, z))
        # The middle of the edge of the shelf. Any higher is a click on the cat, which tells it to sit.
        self.tp(x + 0.5, GROUND, z + 2.2, 180, 23.8)
        self.hold("farmersdelight:apple_pie")
        game.click()
        self.check("a pie goes below a cat", wait_until(lambda: "farmersdelight:apple_pie" in self.block(x, y, z), 10), self.block(x, y, z))
        time.sleep(1)
        game.shot("cat-wakes-up")
        self.check("the cat gets off the pie", wait_until(lambda: not self.cat_on_sill(x, z), 20))
        self.server.ask("kill @e[type=cat]", "clear Baker")

    # ---- Items ----

    def items(self, game):
        self.server.ask("gamemode survival Baker", "clear Baker")
        self.tp(20.5, GROUND, 30, 0, 0)
        for start in range(0, len(self.woods), 9):
            for slot, wood in enumerate(self.woods[start:start + 9]):
                self.hold(f"windowsilldelight:{wood}_windowsill", f"hotbar.{slot}")
            game.key("1", 1.5)
            game.shot(f"hand-{start // 9 + 1}")
            self.hold("windowsilldelight:oak_windowsill")
        time.sleep(1.5)
        # Only the cloth of the windowsill is red here.
        hand = game.shot("hand-oak").crop((830, 300, WIDTH, HEIGHT)).getdata()
        cloth = sum(1 for r, g, b in hand if r > 150 and g < 120 and b < 130)
        self.check("the windowsill in the hand can be seen", cloth > 300, cloth)
        self.hold("windowsilldelight:cherry_windowsill")
        game.key("F5")
        game.key("F5")
        game.shot("hand-from-outside")
        game.key("F5")
        # In creative mode, the chat key goes to the search box. Items are only there if they are in a tab.
        self.server.ask("clear Baker", "gamemode creative Baker")
        time.sleep(1)
        game.key("e", 2)
        game.key("t", 1)
        game.do("type", "--delay", "80", "windowsill")
        time.sleep(1)
        game.move(WIDTH // 2 - 195 + 36, HEIGHT // 2 - 136 + 50)
        game.shot("creative-search")
        game.key("Escape", 1)
        self.server.ask("gamemode survival Baker")

    def reached(self, advancement):
        name = f"windowsilldelight:{advancement}"
        return "passed" in self.server.ask(f"execute if entity @a[name=Baker,advancements={{{name}=true}}]").lower()

    def advancements(self, game):
        """Playing should have reached all of them by now. This opens the screen that shows them."""
        for name in ("cooled_slice", "gift", "emerald"):
            self.check(f"the advancement {name} is reached", self.reached(name))
        game.key("l", 2)
        game.shot("advancements")
        game.key("Escape", 1)

    def tooltip(self, game, name):
        self.server.ask("clear Baker", "gamemode survival Baker")
        self.hold(self.dialect.give("farmersdelight:apple_pie_slice"), "hotbar.0")
        self.hold(self.dialect.give("farmersdelight:apple_pie_slice", cooled=True), "hotbar.1")
        self.hold("minecraft:stone", "hotbar.8")
        game.key("e", 1.5)
        shots = []
        for slot, what in enumerate(("warm", "cooled")):
            game.move(WIDTH // 2 - 176 + 2 * (16 + 18 * slot), HEIGHT // 2 - 166 + 300, 1)
            shots.append(game.shot(f"{name}-{what}"))
        self.check(f"{name}: a cooled slice looks different from a warm one", difference(*shots) > 0.1)
        game.key("Escape", 1)

    def settings_screen(self):
        """Settings of a world can only be changed by who plays in it alone, so this opens the world of the server in the game."""
        game = Game(self.name, self.p, "Baker", 0, 90 + 2 * self.number, self.work, self.folder / "world")
        self.games = [game]
        if not wait_until(lambda: game.process.poll() is not None or "joined the game" in game.log.read_text(errors="replace"), 900, 3):
            raise RuntimeError(f"The world did not open, see {game.log}")
        time.sleep(15)
        game.focus()
        game.key("Escape", 2)
        game.shot("settings-1-menu")
        minecraft = self.p["minecraft_version"]
        old_menu, old_list = minecraft in ("1.21.1", "26.1.2"), minecraft == "1.21.1"
        for name, place in {"settings-2-mods": (640, 395) if old_menu else (544, 312), "settings-3-mod": (96, 196) if old_list else (340, 263),
                            "settings-4-screen": (113, 635) if old_list else (956, 623)}.items():
            game.move(*place)
            game.click(1)
            time.sleep(1.5)
            game.move(5, 5)
            game.shot(name)
        # Turns off the foxes, and then clicks on "Done".
        game.move(799, 193)
        game.click(1)
        game.shot("settings-5-changed")
        game.move(896, 687)
        game.click(1)
        files = [game.run / "config/windowsilldelight-server.toml", game.run / "saves/house/serverconfig/windowsilldelight-server.toml"]
        saved = lambda: any(re.search(r"foxesStealPies\s*=\s*false", f.read_text()) for f in files if f.is_file())  # noqa: E731
        self.check("the settings screen changes a setting", wait_until(saved, 20), files)
        self.leave()

    # ---- Two players ----

    def together(self, baker, taster):
        x, z = 60, 70
        self.sill(x, GROUND + 1, z, self.pie(ticks=COOLING_TICKS, cooled=True))
        for game in (baker, taster):
            self.server.ask(f"gamemode spectator {game.name}")
            time.sleep(1)
            game.key("F1")
            self.tp(x + 0.5, GROUND + 0.6, z + 2.2, 180, 25, game.name)
        time.sleep(3)
        whole = [g.shot(f"together-1-{g.name}") for g in (baker, taster)]
        self.check("both see the same pie", difference(*whole) < 1.5, difference(*whole))

        # The one takes a slice, and the other sees it.
        self.server.ask("gamemode survival Baker", "clear Baker")
        self.tp(x + 0.5, GROUND, z + 2.2, 180, 21)
        self.hold("farmersdelight:iron_knife")
        baker.click()
        self.check("one of two players takes a slice", wait_until(lambda: Dialect.number("SlicesTaken", self.block(x, GROUND + 1, z)) == 1, 10))
        self.server.ask("kill @e[type=item]", "clear Baker", f"data merge block {x} {GROUND + 1} {z} {{Items:[{self.dialect.item('minecraft:emerald', slot=0)}]}}",
                        "gamemode spectator Baker")
        self.tp(x + 0.5, GROUND + 0.6, z + 2.2, 180, 25)
        time.sleep(3)
        half = [g.shot(f"together-2-{g.name}") for g in (baker, taster)]
        self.check("both see the same slices and gifts", difference(*half) < 1.5 and difference(whole[1], half[1]) > 0.3, (difference(*half), difference(whole[1], half[1])))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--accept-eula", action="store_true", required=True)
    parser.add_argument("--only", required=True, help="one or more targets")
    parser.add_argument("--players", type=int, choices=(1, 2), help="the default is 2 on 1.20.1, 1.21.1 and the newest version, and 1 on the others")
    args = parser.parse_args()
    # Also stops the servers and games when this script is stopped.
    signal.signal(signal.SIGTERM, lambda *_: sys.exit("Stopped"))

    targets = curseforge.all_targets()
    newest = list(targets.values())[-1]["minecraft_version"]
    failed = []
    for name, p in curseforge.select(args.only).items():
        players = args.players or (2 if p["minecraft_version"] in ("1.20.1", "1.21.1", newest) else 1)
        case = ClientCase(name, p, 40 + list(targets).index(name), players)
        try:
            case.run()
        except Exception as error:  # A game that does not start should not stop the others.
            case.check("the test gets to the end", False, f"{error}\n{traceback.format_exc()}")
        failed += [f"{name}: {what}" for what in case.failed]
    print(f"\n{len(failed)} checks failed. Now look at the screenshots in {WORK}.")
    for line in failed:
        print(f"FAILED {line}")
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
