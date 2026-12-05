"""Build the Minecraft-native mimic model; no external texture pack is needed."""

import json
from pathlib import Path


ROOT = Path(__file__).resolve().parents[1]
BLOCK_MODELS = ROOT / "src/main/resources/assets/monster_chest/models/block"
MODEL = BLOCK_MODELS / "mimic/full.json"
ELEMENTS = []
DIRECTIONS = ("down", "up", "north", "south", "west", "east")
HINGE = {"origin": [8, 10, 14], "axis": "x", "angle": 22.5}


def face(texture, uv=(0, 0, 16, 16), rotation=0):
    result = {"uv": list(uv), "texture": "#" + texture}
    if rotation:
        result["rotation"] = rotation
    return result


def box(name, start, end, material="rim", *, faces=None, rotation=None):
    element = {
        "name": name,
        "from": list(start),
        "to": list(end),
        "faces": {direction: face(material) for direction in DIRECTIONS},
    }
    if faces:
        element["faces"].update(faces)
    if rotation:
        element["rotation"] = rotation
    ELEMENTS.append(element)


def turn(axis, angle, origin):
    return {"origin": list(origin), "axis": axis, "angle": angle}


# Hollow lower jaw: vanilla chest timber outside, dark mouth inside.
box("mouth_floor", [1, 1.5, 1], [15, 3, 15], "mouth")
box("front_panel", [1, 2.5, 1], [15, 10, 2], "mouth", faces={
    "north": face("chest", [14, 10.75, 10.5, 8.25]),
    "up": face("rim"),
})
box("back_panel", [1, 2.5, 14], [15, 10, 15], "mouth", faces={
    "south": face("chest", [7, 10.75, 3.5, 8.25]),
    "up": face("rim"),
})
box("left_panel", [1, 2.5, 2], [2, 10, 14], "mouth", faces={
    "west": face("chest", [10.25, 10.75, 7.25, 8.25]),
    "up": face("rim"),
})
box("right_panel", [14, 2.5, 2], [15, 10, 14], "mouth", faces={
    "east": face("chest", [3.25, 10.75, 0.25, 8.25]),
    "up": face("rim"),
})

# Deep, nearly black mouth; the top remains open around the tongue.
box("dark_mouth", [2, 3, 2], [14, 8.5, 14], "mouth")
box("front_lip", [0.85, 9.5, 0.85], [15.15, 10.35, 2.1], "rim")
box("left_lip", [0.85, 9.5, 2.1], [2.1, 10.35, 15.15], "rim")
box("right_lip", [13.9, 9.5, 2.1], [15.15, 10.35, 15.15], "rim")

# Lid standing open and leaning away from the mouth around the rear hinge.
box("open_lid", [1, 10, 14], [15, 24, 17], "rim", rotation=HINGE, faces={
    "north": face("chest", [3.5, 8.25, 7, 4.75]),
    "south": face("chest", [7, 3.5, 10.5, 0]),
    "west": face("chest", [10.5, 4.75, 7, 3.5], 90),
    "east": face("chest", [3.5, 4.75, 0, 3.5], 270),
})
box("lid_inner_panel", [2.25, 11.2, 13.8], [13.75, 22.7, 14], "inner", rotation=HINGE)
box("lid_left_frame", [1, 10, 13.55], [2, 24, 14], "rim", rotation=HINGE)
box("lid_right_frame", [14, 10, 13.55], [15, 24, 14], "rim", rotation=HINGE)
box("lid_top_frame", [1, 23, 13.55], [15, 24, 14], "rim", rotation=HINGE)
box("lid_bottom_frame", [1, 10, 13.55], [15, 11, 14], "rim", rotation=HINGE)

# The silver lock is attached to the raised front edge of the lid.
box("lock_mount", [6.8, 22.1, 13.35], [9.2, 24.05, 14.2], "lock_dark", rotation=HINGE)
box("silver_lock", [7.15, 22.5, 12.95], [8.85, 24.35, 13.4], "lock", rotation=HINGE)
box("lock_glint", [7.15, 24.15, 12.9], [8.85, 24.35, 13.45], "tooth", rotation=HINGE)

# Uneven upper fangs hang from the inner edge of the raised lid.
for index, (x, length, width) in enumerate([
    (2.25, 2.8, 1.35), (4.35, 1.9, 1.45), (6.65, 2.35, 1.3),
    (9.05, 2.05, 1.4), (11.35, 2.8, 1.35),
]):
    box(f"upper_fang_{index}", [x, 22.6, 14 - length],
        [x + width, 23.85, 14.05], "tooth", rotation=HINGE)
    box(f"upper_fang_tip_{index}", [x + 0.2, 22.8, 13.45 - length],
        [x + width - 0.2, 23.65, 14.1 - length], "tooth_tip", rotation=HINGE)

# Six irregular lower fangs, with stepped ivory tips.
for index, (x, height, angle) in enumerate([
    (2.0, 4.2, -22.5), (4.0, 2.7, 0), (6.15, 2.1, 22.5),
    (8.35, 2.75, -22.5), (10.45, 3.4, 0), (12.6, 4.25, 22.5),
]):
    pivot = [x + 0.6, 10, 2.0]
    rotation = turn("z", angle, pivot) if angle else None
    box(f"lower_fang_{index}", [x, 9.9, 1.4], [x + 1.2, 10 + height, 2.8],
        "tooth", rotation=rotation)
    box(f"lower_fang_tip_{index}", [x + 0.2, 10 + height, 1.6],
        [x + 1.0, 10 + height + 0.65, 2.6], "tooth_tip", rotation=rotation)

# Long purple tongue: broad root, lifted curl, and a pink forward tip.
box("tongue_root", [4.7, 8.6, 9.1], [11.3, 10.3, 13.65], "tongue_shadow")
box("tongue_rising", [4.9, 9.5, 8.5], [11.1, 14.5, 10.1], "tongue",
    rotation=turn("x", -22.5, [8, 9.5, 9.3]))
box("tongue_fold", [4.9, 13.5, 4.2], [11.1, 15, 8.6], "tongue",
    rotation=turn("x", 22.5, [8, 14.1, 8.6]))
box("tongue_tip", [5.25, 14.45, 2.8], [10.75, 15.75, 5.5], "tongue_tip",
    rotation=turn("x", -22.5, [8, 15.1, 5.5]))
box("tongue_centre", [7.7, 15.66, 3.4], [8.05, 15.78, 4.6], "tongue_shadow",
    rotation=turn("x", -22.5, [8, 15.1, 5.5]))

# Thin purple tendons on either side of the opening.
for side, x in [("left", 2.1), ("right", 13.45)]:
    box(side + "_tendon", [x, 9.8, 10.8], [x + 0.5, 16.9, 11.4],
        "tongue_shadow", rotation=turn("x", 22.5, [8, 10, 11.1]))

# Four low splayed legs, each ending in an ochre claw.
for name, start, end, angle in [
    ("front_left", [-1.0, 0.4, -0.3], [2.7, 2.4, 2.4], -22.5),
    ("front_right", [13.3, 0.4, -0.3], [17.0, 2.4, 2.4], 22.5),
    ("rear_left", [-1.0, 0.4, 13.5], [2.7, 2.4, 16.1], 22.5),
    ("rear_right", [13.3, 0.4, 13.5], [17.0, 2.4, 16.1], -22.5),
]:
    pivot = [(start[0] + end[0]) / 2, 1.4, (start[2] + end[2]) / 2]
    rotation = turn("y", angle, pivot)
    box(name + "_foot", start, end, "rim", rotation=rotation)
    outer_x = (start[0] - 1.7, start[0] + 0.45) if "left" in name else (end[0] - 0.45, end[0] + 1.7)
    box(name + "_claw", [outer_x[0], 0.8, pivot[2] - 0.55],
        [outer_x[1], 1.9, pivot[2] + 0.55], "claw", rotation=rotation)

# Small metal plate on the lower jaw, matching the reference's clasp backing.
box("lower_lock_plate", [7.25, 7.4, 0.78], [8.75, 9.5, 1.0], "lock_dark")

model = {
    "parent": "minecraft:block/block",
    "ambientocclusion": True,
    "textures": {
        "particle": "minecraft:block/oak_planks",
        "chest": "monster_chest:block/monster_chest",
        "rim": "minecraft:block/black_terracotta",
        "mouth": "minecraft:block/black_concrete",
        "inner": "minecraft:block/dark_oak_planks",
        "tooth": "minecraft:block/bone_block_side",
        "tooth_tip": "minecraft:block/sandstone_top",
        "tongue": "minecraft:block/magenta_terracotta",
        "tongue_tip": "minecraft:block/pink_concrete",
        "tongue_shadow": "minecraft:block/purple_terracotta",
        "lock": "minecraft:block/iron_block",
        "lock_dark": "minecraft:block/gray_concrete",
        "claw": "minecraft:block/yellow_terracotta",
    },
    "display": {
        "gui": {"rotation": [20, 225, 0], "translation": [0, -2, 0], "scale": [0.52, 0.52, 0.52]},
        "ground": {"rotation": [0, 0, 0], "translation": [0, 2, 0], "scale": [0.3, 0.3, 0.3]},
        "fixed": {"rotation": [0, 180, 0], "translation": [0, -3, 0], "scale": [0.5, 0.5, 0.5]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
        "thirdperson_lefthand": {"rotation": [75, 225, 0], "translation": [0, 2.5, 0], "scale": [0.3, 0.3, 0.3]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.45, 0.45, 0.45]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.45, 0.45, 0.45]},
    },
    "elements": ELEMENTS,
}
MODEL.parent.mkdir(parents=True, exist_ok=True)
MODEL.write_text(json.dumps(model, indent=2) + "\n", encoding="utf-8")

# Individual models share the same atlas. The entity renderer animates them at runtime.
groups = {name: [] for name in ("body", "jaw", "tongue", "tendons",
                              "front_left", "front_right", "rear_left", "rear_right")}
for element in ELEMENTS:
    name = element["name"]
    group = "body"
    if name.startswith(("open_lid", "lid_", "lock_mount", "silver_lock", "lock_glint", "upper_fang")):
        group = "jaw"
    elif name.startswith("tongue_"):
        group = "tongue"
    elif "tendon" in name:
        group = "tendons"
    else:
        for foot in ("front_left", "front_right", "rear_left", "rear_right"):
            if name.startswith(foot):
                group = foot
                break
    groups[group].append(element)
for name, elements in groups.items():
    part_model = {"parent": "minecraft:block/block", "textures": model["textures"], "elements": elements}
    (MODEL.parent / f"{name}.json").write_text(json.dumps(part_model, indent=2) + "\n", encoding="utf-8")

# Before activation, both the block and its inventory item look like a regular chest.
closed = {
    "parent": "minecraft:block/block",
    "textures": {"particle": "minecraft:block/oak_planks", "chest": "monster_chest:block/monster_chest"},
    "elements": [
        {
            "from": [1, 0, 1], "to": [15, 10, 15],
            "faces": {
                "down": face("chest", [3.5, 4.75, 7, 8.25], 180),
                "north": face("chest", [14, 10.75, 10.5, 8.25]),
                "south": face("chest", [7, 10.75, 3.5, 8.25]),
                "east": face("chest", [3.5, 10.75, 0, 8.25]),
                "west": face("chest", [10.5, 10.75, 7, 8.25]),
            },
        },
        {
            "from": [1, 10, 1], "to": [15, 14, 15],
            "faces": {
                "up": face("chest", [7, 3.5, 10.5, 0], 180),
                "north": face("chest", [14, 4.75, 10.5, 3.75]),
                "south": face("chest", [7, 4.75, 3.5, 3.75]),
                "east": face("chest", [3.5, 4.75, 0, 3.75]),
                "west": face("chest", [10.5, 4.75, 7, 3.75]),
            },
        },
        {
            "from": [7, 7, 0], "to": [9, 11, 1],
            "faces": {
                "down": face("chest", [0.25, 0, 0.75, 0.25], 180),
                "up": face("chest", [0.75, 0.25, 1.25, 0], 180),
                "north": face("chest", [1.5, 1.25, 1, 0.25]),
                "east": face("chest", [0.25, 1.25, 0, 0.25]),
                "west": face("chest", [1, 1.25, 0.75, 0.25]),
            },
        },
    ],
}
(BLOCK_MODELS / "monster_chest.json").write_text(json.dumps(closed, indent=2) + "\n", encoding="utf-8")
print(f"Created closed chest and {len(groups)} animated mimic parts ({len(ELEMENTS)} elements).")
