"""Woodland mansion allays (1.19+): Minecraft 1.20.1's mansion room 2x2_a1 is 1.12's room with four
"Group of Allays" data markers added in its cells. This copies those markers into Aero's (1.12) template, so
WoodlandMansionPieces can put 1 to 3 allays in each cell the way 1.20 does.

Usage: python3 convert_mansion_allays.py [path to 1.20.1 data/minecraft/structures/woodland_mansion]
Rewrites desktopRuntime/resources/assets/minecraft/structures/mansion/2x2_a1.nbt (running it again changes nothing).
"""
import copy
import os
import sys

sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
from convert_bastions import ASSETS, S, load_nbt, plain, save_nbt  # noqa: E402

MARKER = "Group of Allays"


def main(src_dir):
    src = plain(load_nbt(os.path.join(src_dir, "2x2_a1.nbt")))
    pal = src["palette"]
    wanted = sorted(tuple(b["pos"]) for b in src["blocks"]
                    if pal[b["state"]]["Name"] == "minecraft:structure_block" and b["nbt"].get("metadata") == MARKER)
    dst = os.path.join(ASSETS, "structures", "mansion", "2x2_a1.nbt")
    tag = load_nbt(dst)
    d = tag[1]
    palette = d["palette"][1]
    sb = next(i for i, p in enumerate(palette) if plain(p)["Name"] == "minecraft:structure_block")
    blocks = d["blocks"][1]
    template = next(b for b in blocks if b[1]["state"][1] == sb)  # the room's "Warrior" marker
    done = 0
    for b in blocks:
        pos = tuple(plain(b[1]["pos"]))
        if pos not in wanted:
            continue
        if b[1]["state"][1] == sb:
            done += 1
            continue  # already there
        assert plain(palette[b[1]["state"][1]])["Name"] == "minecraft:air", pos
        b[1]["state"] = copy.deepcopy(template[1]["state"])
        nbt = copy.deepcopy(template[1]["nbt"])
        nbt[1]["metadata"] = S(MARKER)
        b[1]["nbt"] = nbt
        done += 1
    assert done == len(wanted) == 4, (done, wanted)
    save_nbt(dst, tag)
    print("mansion/2x2_a1: %d allay markers %s" % (done, wanted))


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "/home/claude/misode/mcmeta/data/minecraft/structures/woodland_mansion")
