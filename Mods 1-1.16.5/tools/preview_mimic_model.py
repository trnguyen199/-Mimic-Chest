"""Render the actual block JSON and Minecraft textures for a local model preview.

Requires Pillow and NumPy, used only by this development tool.
"""

import argparse
import io
import json
import math
import zipfile
from pathlib import Path

import numpy as np
from PIL import Image


ROOT = Path(__file__).resolve().parents[1]
parser = argparse.ArgumentParser(description=__doc__)
parser.add_argument("--client-jar", required=True, type=Path)
parser.add_argument("--output", type=Path, default=ROOT / "build/mimic-preview.png")
args = parser.parse_args()
model = json.loads((ROOT / "src/main/resources/assets/monster_chest/models/block/mimic/full.json").read_text())
atlas = json.loads((ROOT / "src/main/resources/assets/minecraft/atlases/blocks.json").read_text())
aliases = {entry.get("sprite", entry["resource"]): entry["resource"] for entry in atlas["sources"]}
textures = {}
with zipfile.ZipFile(args.client_jar) as client:
    for key, resource in model["textures"].items():
        resource = aliases.get(resource, resource)
        namespace, path = resource.split(":")
        texture_path = f"assets/{namespace}/textures/{path}.png"
        textures["#" + key] = np.asarray(Image.open(io.BytesIO(client.read(texture_path))).convert("RGBA"))


def normalized(v):
    return v / np.linalg.norm(v)


view = normalized(np.array([1.15, 0.8, -1.7]))
right = normalized(np.cross(view, [0, 1, 0]))
up = np.cross(right, view)
sun = normalized(np.array([-0.5, 1.5, -1]))
quads = []
for element in model["elements"]:
    x0, y0, z0 = element["from"]
    x1, y1, z1 = element["to"]
    vertices = {
        "down": [(x0,y0,z1),(x0,y0,z0),(x1,y0,z0),(x1,y0,z1)],
        "up": [(x0,y1,z0),(x0,y1,z1),(x1,y1,z1),(x1,y1,z0)],
        "north": [(x1,y1,z0),(x1,y0,z0),(x0,y0,z0),(x0,y1,z0)],
        "south": [(x0,y1,z1),(x0,y0,z1),(x1,y0,z1),(x1,y1,z1)],
        "west": [(x0,y1,z0),(x0,y0,z0),(x0,y0,z1),(x0,y1,z1)],
        "east": [(x1,y1,z1),(x1,y0,z1),(x1,y0,z0),(x1,y1,z0)],
    }
    for direction, face in element["faces"].items():
        points = np.array(vertices[direction], dtype=float)
        if "rotation" in element:
            rot = element["rotation"]
            origin = np.array(rot["origin"])
            a = math.radians(rot["angle"])
            c, s = math.cos(a), math.sin(a)
            matrices = {
                "x": np.array([[1,0,0],[0,c,-s],[0,s,c]]),
                "y": np.array([[c,0,s],[0,1,0],[-s,0,c]]),
                "z": np.array([[c,-s,0],[s,c,0],[0,0,1]]),
            }
            points = (points - origin) @ matrices[rot["axis"]].T + origin
        normal = normalized(np.cross(points[1] - points[0], points[2] - points[0]))
        if normal @ view <= 0:
            continue
        u0, v0, u1, v1 = face.get("uv", [0, 0, 16, 16])
        uv = np.array([(u0,v0),(u0,v1),(u1,v1),(u1,v0)])
        uv = np.roll(uv, -face.get("rotation", 0) // 90, axis=0)
        shade = 0.58 + 0.42 * max(0, normal @ sun)
        quads.append((points, uv, textures[face["texture"]], shade))

all_points = np.concatenate([quad[0] for quad in quads])
projected = np.stack((all_points @ right, -all_points @ up), axis=1)
lower, upper = projected.min(axis=0), projected.max(axis=0)
size = 1000
scale = (size - 140) / (upper - lower).max()
offset = np.array([size / 2, size / 2]) - (lower + upper) * scale / 2
canvas = np.full((size, size, 3), [242, 241, 237], dtype=np.uint8)
depth = np.full((size, size), -np.inf)

for points, uv, texture, shade in quads:
    screen = np.stack((points @ right, -points @ up), axis=1) * scale + offset
    distance = points @ view
    for indexes in [(0,1,2), (0,2,3)]:
        p = screen[list(indexes)]
        bounds_min = np.maximum(np.floor(p.min(axis=0)).astype(int), 0)
        bounds_max = np.minimum(np.ceil(p.max(axis=0)).astype(int), size - 1)
        if np.any(bounds_max < bounds_min):
            continue
        x, y = np.meshgrid(np.arange(bounds_min[0], bounds_max[0] + 1) + .5,
                           np.arange(bounds_min[1], bounds_max[1] + 1) + .5)
        denominator = (p[1,1] - p[2,1]) * (p[0,0] - p[2,0]) + (p[2,0] - p[1,0]) * (p[0,1] - p[2,1])
        if abs(denominator) < 1e-9:
            continue
        w0 = ((p[1,1]-p[2,1])*(x-p[2,0])+(p[2,0]-p[1,0])*(y-p[2,1])) / denominator
        w1 = ((p[2,1]-p[0,1])*(x-p[2,0])+(p[0,0]-p[2,0])*(y-p[2,1])) / denominator
        weights = np.stack((w0, w1, 1-w0-w1), axis=-1)
        z = weights @ distance[list(indexes)]
        coords = weights @ uv[list(indexes)] / 16
        h, w = texture.shape[:2]
        tx = np.clip((coords[:,:,0] * w).astype(int), 0, w-1)
        ty = np.clip((coords[:,:,1] * h).astype(int), 0, h-1)
        pixels = texture[ty,tx]
        ys = slice(bounds_min[1], bounds_max[1]+1)
        xs = slice(bounds_min[0], bounds_max[0]+1)
        mask = (weights.min(axis=-1) >= -1e-8) & (z >= depth[ys,xs]) & (pixels[:,:,3] > 127)
        canvas[ys,xs][mask] = np.clip(pixels[:,:,:3] * shade, 0, 255).astype(np.uint8)[mask]
        depth[ys,xs][mask] = z[mask]

args.output.parent.mkdir(parents=True, exist_ok=True)
Image.fromarray(canvas).save(args.output)
print(f"Rendered {len(model['elements'])} model elements; all {len(textures)} textures resolved: {args.output}")
