#!/usr/bin/env python3
"""Imports the Default Dark Mode resource pack (by nebulr, CC BY-NC-SA 4.0) into the mod.

    python3 -I tools/import_darkmode.py <checkout of nebuIr/Default-Dark-Mode at tag 2026.2.0>

The images are copied byte for byte; only their place changes, so that the dark copy of a texture can
exist next to the normal one and DarkMode can switch between them without reloading resources.

index.txt, one line per texture:
    T <namespace> <path>   a texture file, e.g. minecraft textures/gui/container/inventory.png
    S <namespace> <name>   a GUI sprite, e.g. minecraft widget/button
"""
import json
import shutil
import sys
from pathlib import Path

pack = Path(sys.argv[1])
root = Path(__file__).resolve().parent.parent / "src/client/resources/assets/resurgence-client"
textures = root / "textures"
info = root / "darkmode"
JEI = "textures/jei/atlas/gui/"
SPRITES = "textures/gui/sprites/"
# The pack has no scaling data for JEI: JEI applies its own to sprites that keep its names, which the
# dark copies do not. These are JEI's values (MIT, github.com/mezz/JustEnoughItems): size, border
# left, right. Top and bottom equal the left border.
JEI_NINE_SLICE = {
    "bookmark_list_background": (64, 16, 16), "bookmark_list_slot_background": (18, 4, 4),
    "button_disabled": (20, 6, 6), "button_enabled": (20, 6, 6), "button_highlight": (20, 6, 6),
    "catalyst_tab": (28, 8, 9), "gui_background": (64, 16, 16), "ingredient_list_background": (64, 16, 16),
    "ingredient_list_slot_background": (18, 4, 4), "recipe_catalyst_slot_background": (18, 4, 4),
    "search_background": (20, 6, 6), "single_recipe_background": (64, 16, 16),
}

for old in (textures / "darkmode", textures / "darkmode_sprites", textures / "jei", info):
    shutil.rmtree(old, ignore_errors=True)

index = []
for source in sorted((pack / "assets").rglob("*")):
    if not source.is_file():
        continue
    namespace, *rest = source.relative_to(pack / "assets").parts
    path = "/".join(rest)
    if source.name.upper().startswith(("LICENSE", "LICENCE", "CREDITS")):
        target = info / "licenses" / namespace / source.name
    elif path.endswith((".png", ".png.mcmeta")):
        if path.startswith(SPRITES):
            kind, name = "S", path[len(SPRITES):]
            target = textures / "darkmode_sprites" / namespace / name
        elif namespace == "jei" and path.startswith(JEI):
            # JEI now draws these from the vanilla GUI atlas; older builds had an atlas of their own.
            # A copy in each gives both the same dark sprite name.
            kind, name = "S", path[len(JEI):]
            target = textures / "darkmode_sprites" / namespace / name
            old_atlas = textures / "jei/atlas/gui/darkmode_sprites" / namespace / name
            old_atlas.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(source, old_atlas)
        else:
            kind, name = "T", path
            target = textures / "darkmode" / namespace / path.removeprefix("textures/")
        if path.endswith(".png"):
            index.append(f"{kind} {namespace} {name if kind == 'T' else name[:-4]}")
    else:
        continue  # readmes, shaders, OptiFine and Adorn data: see THIRD_PARTY_NOTICES.txt
    target.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(source, target)

for name, (size, left, right) in JEI_NINE_SLICE.items():
    scaling = {"type": "nine_slice", "width": size, "height": size,
               "border": {"left": left, "right": right, "top": left, "bottom": left}}
    for folder in (textures / "darkmode_sprites/jei", textures / "jei/atlas/gui/darkmode_sprites/jei"):
        (folder / (name + ".png.mcmeta")).write_text(json.dumps({"gui": {"scaling": scaling}}) + "\n")

info.mkdir(parents=True, exist_ok=True)
(info / "index.txt").write_text("\n".join(index) + "\n")
shutil.copyfile(pack / "LICENSE.txt", info / "LICENSE-Default-Dark-Mode.txt")
print(len(index), "textures")

atlas = root.parent / "minecraft/atlases/gui.json"
atlas.parent.mkdir(parents=True, exist_ok=True)
atlas.write_text('{\n  "sources": [\n    {\n      "type": "minecraft:directory",\n'
                 '      "source": "darkmode_sprites",\n      "prefix": "darkmode_sprites/"\n    }\n  ]\n}\n')
