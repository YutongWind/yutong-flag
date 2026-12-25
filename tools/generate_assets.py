"""Generates the mod's JSON resources and small pixel-art textures.

Run from the project root with any Python 3 environment that provides Pillow:
    python tools/generate_assets.py
All outputs are ordinary files under src/main/resources and can be edited by hand.
"""
from __future__ import annotations

import json
from pathlib import Path
from PIL import Image, ImageDraw

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "src" / "main" / "resources"
ASSETS = RES / "assets" / "yutong_flag"
DATA = RES / "data" / "yutong_flag"
MODID = "yutong_flag"


def dump(path: Path, value: object) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def pix(value: tuple[int, int, int], alpha: int = 255) -> tuple[int, int, int, int]:
    return (*value, alpha)


def texture_image(name: str, paint) -> None:
    image = Image.new("RGBA", (16, 16), (0, 0, 0, 0))
    draw = ImageDraw.Draw(image)
    paint(draw, image)
    path = ASSETS / "textures" / name
    path.parent.mkdir(parents=True, exist_ok=True)
    image.save(path)


def paint_base(draw: ImageDraw.ImageDraw, image: Image.Image) -> None:
    # Warm brass-banded timber plinth; used on both cuboids of flag_base.
    for y in range(16):
        for x in range(16):
            grain = ((x * 7 + y * 3) % 11) - 5
            c = (119 + grain, 77 + grain // 2, 43 + grain // 3)
            if y in (0, 1, 14, 15) or x in (0, 1, 14, 15):
                c = (96 + grain // 2, 58 + grain // 3, 31 + grain // 5)
            if y in (4, 5, 11, 12) and 2 <= x <= 13:
                c = (214, 158, 66) if x % 4 else (238, 190, 92)
            if y in (6, 10) and 2 <= x <= 13:
                c = (166, 112, 43)
            image.putpixel((x, y), pix(c))
    for x, y in ((3, 2), (12, 2), (3, 13), (12, 13)):
        draw.rectangle((x - 1, y - 1, x + 1, y + 1), fill=pix((64, 43, 27)))
        draw.point((x, y), fill=pix((247, 211, 126)))


def paint_top(draw: ImageDraw.ImageDraw, image: Image.Image) -> None:
    # Carved oak finial cap.
    for y in range(16):
        for x in range(16):
            grain = ((x * 5 + y * 9) % 9) - 4
            c = (134 + grain, 89 + grain, 51 + grain // 2)
            if x in (0, 1, 14, 15) or y in (0, 1, 14, 15):
                c = (100 + grain, 65 + grain, 36)
            if y in (3, 4, 11, 12) and 2 <= x <= 13:
                c = (164 + grain, 113 + grain, 64)
            if (x + y) in (15, 16) and 2 <= x <= 13:
                c = (116, 77, 45)
            image.putpixel((x, y), pix(c))
    draw.rectangle((6, 6, 9, 9), fill=pix((83, 54, 33)))
    draw.rectangle((7, 7, 8, 8), fill=pix((219, 172, 87)))


def paint_finial(draw: ImageDraw.ImageDraw, image: Image.Image) -> None:
    for y in range(16):
        for x in range(16):
            v = ((x * 3 + y * 7) % 7) - 3
            c = (236 + v, 180 + v, 67 + v) if x < 8 else (202 + v, 144 + v // 2, 46 + v // 2)
            if x in (0, 15) or y in (0, 15):
                c = (135, 90, 32)
            image.putpixel((x, y), pix(c))
    draw.line((4, 8, 11, 8), fill=pix((255, 241, 171)))
    draw.line((8, 4, 8, 11), fill=pix((255, 223, 128)))


def vertical_wood(draw: ImageDraw.ImageDraw, image: Image.Image, dark: tuple[int, int, int],
                  mid: tuple[int, int, int], light: tuple[int, int, int], bands: list[tuple[int, tuple[int, int, int]]]) -> None:
    for y in range(16):
        for x in range(16):
            stripe = (x * 5 + (y // 3) * 3 + x // 3) % 8
            c = light if stripe == 0 else mid if stripe in (1, 2, 6) else dark
            if x in (0, 15):
                c = dark
            image.putpixel((x, y), pix(c))
        for band_y, color in bands:
            if y == band_y:
                for x in range(16):
                    image.putpixel((x, y), pix(color if x not in (0, 15) else dark))


def paint_pole(draw: ImageDraw.ImageDraw, image: Image.Image) -> None:
    vertical_wood(draw, image, (92, 61, 37), (128, 87, 51), (159, 113, 68),
                  [(4, (186, 139, 82)), (11, (105, 71, 43))])


def paint_special_idle(draw: ImageDraw.ImageDraw, image: Image.Image) -> None:
    vertical_wood(draw, image, (30, 37, 55), (44, 55, 79), (61, 77, 104),
                  [(4, (72, 176, 190)), (5, (50, 124, 147)), (11, (72, 176, 190)), (12, (50, 124, 147))])
    # A dormant diamond sigil in the middle.
    for x, y in ((7, 6), (8, 6), (6, 7), (9, 7), (6, 8), (9, 8), (7, 9), (8, 9), (7, 7), (8, 8)):
        image.putpixel((x, y), pix((135, 191, 204)))
    for x, y in ((7, 7), (8, 8)):
        image.putpixel((x, y), pix((196, 235, 240)))


def paint_special_active(draw: ImageDraw.ImageDraw, image: Image.Image) -> None:
    vertical_wood(draw, image, (105, 23, 34), (143, 31, 43), (178, 46, 55),
                  [(3, (255, 212, 99)), (4, (245, 158, 51)), (11, (255, 212, 99)), (12, (245, 158, 51))])
    for x, y in ((7, 6), (8, 6), (6, 7), (7, 7), (8, 7), (9, 7),
                 (6, 8), (7, 8), (8, 8), (9, 8), (7, 9), (8, 9)):
        image.putpixel((x, y), pix((255, 230, 125)))
    for x, y in ((7, 7), (8, 8)):
        image.putpixel((x, y), pix((255, 253, 221)))
    for x, y in ((7, 4), (8, 4), (7, 12), (8, 12)):
        image.putpixel((x, y), pix((255, 250, 215)))


DISPLAY = {
    "gui": {"rotation": [30, 225, 0], "translation": [0, 0, 0], "scale": [0.625, 0.625, 0.625]},
    "ground": {"rotation": [0, 0, 0], "translation": [0, 3, 0], "scale": [0.25, 0.25, 0.25]},
    "fixed": {"rotation": [0, 0, 0], "translation": [0, 0, 0], "scale": [0.5, 0.5, 0.5]},
    "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 2.5, 0], "scale": [0.375, 0.375, 0.375]},
    "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
    "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, 0, 0], "scale": [0.4, 0.4, 0.4]},
}


def cuboid(x1: float, y1: float, z1: float, x2: float, y2: float, z2: float, texture_key: str) -> dict:
    face = {"texture": texture_key, "uv": [0, 0, 16, 16]}
    return {"from": [x1, y1, z1], "to": [x2, y2, z2],
            "faces": {name: dict(face) for name in ("north", "south", "east", "west", "up", "down")}}


def block_model(name: str, textures: dict[str, str], elements: list[dict]) -> None:
    dump(ASSETS / "models" / "block" / f"{name}.json",
         {"parent": "minecraft:block/block", "textures": textures, "elements": elements, "display": DISPLAY})


def build_json_resources() -> None:
    # Textures
    texture_image("block/pole_base.png", paint_base)
    texture_image("block/pole_top.png", paint_top)
    texture_image("block/pole_finial.png", paint_finial)
    texture_image("block/pole_basic.png", paint_pole)
    texture_image("block/pole_special.png", paint_special_idle)
    texture_image("block/pole_special_active.png", paint_special_active)

    flag_tex = ASSETS / "textures" / "entity" / "flag_entity.png"
    flag_tex.parent.mkdir(parents=True, exist_ok=True)
    Image.new("RGBA", (32, 32), (207, 35, 40, 255)).save(flag_tex)

    # Block models, matching the registered VoxelShapes.
    block_model("flag_base",
                {"particle": f"{MODID}:block/pole_base", "all": f"{MODID}:block/pole_base"},
                [cuboid(1, 0, 1, 15, 4, 15, "#all"), cuboid(4, 4, 4, 12, 8, 12, "#all")])
    block_model("flag_top",
                {"particle": f"{MODID}:block/pole_top", "wood": f"{MODID}:block/pole_top",
                 "finial": f"{MODID}:block/pole_finial"},
                [cuboid(4, 0, 4, 12, 8, 12, "#wood"), cuboid(6, 8, 6, 10, 16, 10, "#finial")])
    block_model("flag_pole",
                {"particle": f"{MODID}:block/pole_basic", "all": f"{MODID}:block/pole_basic"},
                [cuboid(6, 0, 6, 10, 16, 10, "#all")])
    block_model("flag_pole_special",
                {"particle": f"{MODID}:block/pole_special", "all": f"{MODID}:block/pole_special"},
                [cuboid(6, 0, 6, 10, 16, 10, "#all")])
    # Active form: glazed red body with raised gold collars, still a 4x4x16 pole footprint.
    active_parts = [cuboid(6, 0, 6, 10, 16, 10, "#all"),
                    cuboid(5.75, 4, 5.75, 10.25, 5, 10.25, "#trim"),
                    cuboid(5.75, 11, 5.75, 10.25, 12, 10.25, "#trim")]
    block_model("flag_pole_special_active",
                {"particle": f"{MODID}:block/pole_special_active", "all": f"{MODID}:block/pole_special_active",
                 "trim": f"{MODID}:block/pole_finial"}, active_parts)

    for name in ("flag_base", "flag_top", "flag_pole", "flag_pole_special"):
        dump(ASSETS / "blockstates" / f"{name}.json", {"variants": {"": {"model": f"{MODID}:block/{name}"}}})
        dump(ASSETS / "models" / "item" / f"{name}.json", {"parent": f"{MODID}:block/{name}"})
    dump(ASSETS / "blockstates" / "flag_pole_special.json",
         {"variants": {"activated=false": {"model": f"{MODID}:block/flag_pole_special"},
                       "activated=true": {"model": f"{MODID}:block/flag_pole_special_active"}}})

    # Loot: every piece drops itself, also when destroyed by an explosion.
    for name in ("flag_base", "flag_top", "flag_pole", "flag_pole_special"):
        dump(DATA / "loot_tables" / "blocks" / f"{name}.json", {
            "type": "minecraft:block",
            "pools": [{
                "rolls": 1.0,
                "bonus_rolls": 0.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"{MODID}:{name}"}],
            }],
            "random_sequence": f"{MODID}:blocks/{name}",
        })
    dump(RES / "data" / "minecraft" / "tags" / "blocks" / "mineable" / "axe.json", {
        "replace": False,
        "values": [f"{MODID}:flag_base", f"{MODID}:flag_top", f"{MODID}:flag_pole", f"{MODID}:flag_pole_special"],
    })

    # Language files.
    zh = {
        "block.yutong_flag.flag_base": "旗杆基底",
        "block.yutong_flag.flag_top": "旗杆顶端",
        "block.yutong_flag.flag_pole": "普通旗杆杆身",
        "block.yutong_flag.flag_pole_special": "特殊旗杆杆身",
        "gui.yutong_flag.title": "Yutong's Flag · 控制台",
        "gui.yutong_flag.activated": "已激活", "gui.yutong_flag.entity": "绑定实体",
        "gui.yutong_flag.yes": "是", "gui.yutong_flag.no": "否",
        "gui.yutong_flag.state.activated": "已激活", "gui.yutong_flag.state.entity": "绑定实体",
        "gui.yutong_flag.state.entity_y": "当前 Y", "gui.yutong_flag.state.target_y": "目标 Y",
        "gui.yutong_flag.state.moving": "移动中", "gui.yutong_flag.state.default_y": "默认 Y",
        "gui.yutong_flag.state.access": "控制权限", "gui.yutong_flag.state.position": "杆坐标",
        "gui.yutong_flag.access.allowed": "可操作", "gui.yutong_flag.access.readonly": "只读",
        "gui.yutong_flag.distance": "距离 (格)", "gui.yutong_flag.duration": "时间 (秒)",
        "gui.yutong_flag.direction": "方向", "gui.yutong_flag.operation": "操作",
        "gui.yutong_flag.up": "向上", "gui.yutong_flag.up.selected": "向上 *",
        "gui.yutong_flag.down": "向下", "gui.yutong_flag.down.selected": "向下 *",
        "gui.yutong_flag.move": "执行移动", "gui.yutong_flag.stop": "停止",
        "gui.yutong_flag.reset": "重置", "gui.yutong_flag.refresh": "刷新状态",
        "gui.yutong_flag.result": "服务端结果：%s",
        "gui.yutong_flag.readonly_hint": "只读原因：%s",
        "gui.yutong_flag.ready_hint": "控制可用，输入范围由服务端校验。",
        "gui.yutong_flag.server_note": "所有操作均由服务端校验、执行并同步状态。",
        "message.yutong_flag.result.ok": "操作成功",
        "message.yutong_flag.result.invalid_player": "无效玩家",
        "message.yutong_flag.result.rate_limited": "请求过于频繁",
        "message.yutong_flag.result.no_permission": "权限不足",
        "message.yutong_flag.result.too_far": "距离过远",
        "message.yutong_flag.result.wrong_block": "目标不是特殊旗杆",
        "message.yutong_flag.result.no_block_entity": "旗杆数据缺失",
        "message.yutong_flag.result.not_activated": "旗杆尚未激活",
        "message.yutong_flag.result.no_entity": "未找到绑定旗帜",
        "message.yutong_flag.result.invalid_params": "参数无效",
        "message.yutong_flag.result.gui_disabled": "控制界面已禁用",
    }
    en = {
        "block.yutong_flag.flag_base": "Flagpole Base",
        "block.yutong_flag.flag_top": "Flagpole Top",
        "block.yutong_flag.flag_pole": "Flagpole Shaft",
        "block.yutong_flag.flag_pole_special": "Special Flagpole",
        "gui.yutong_flag.title": "Yutong's Flag · Console",
        "gui.yutong_flag.activated": "Activated", "gui.yutong_flag.entity": "Flag entity",
        "gui.yutong_flag.yes": "Yes", "gui.yutong_flag.no": "No",
        "gui.yutong_flag.state.activated": "Activated", "gui.yutong_flag.state.entity": "Bound flag",
        "gui.yutong_flag.state.entity_y": "Current Y", "gui.yutong_flag.state.target_y": "Target Y",
        "gui.yutong_flag.state.moving": "Moving", "gui.yutong_flag.state.default_y": "Default Y",
        "gui.yutong_flag.state.access": "Access", "gui.yutong_flag.state.position": "Pole pos",
        "gui.yutong_flag.access.allowed": "Allowed", "gui.yutong_flag.access.readonly": "Read-only",
        "gui.yutong_flag.distance": "Distance", "gui.yutong_flag.duration": "Time (s)",
        "gui.yutong_flag.direction": "Direction", "gui.yutong_flag.operation": "Actions",
        "gui.yutong_flag.up": "Up", "gui.yutong_flag.up.selected": "Up *",
        "gui.yutong_flag.down": "Down", "gui.yutong_flag.down.selected": "Down *",
        "gui.yutong_flag.move": "Move", "gui.yutong_flag.stop": "Stop",
        "gui.yutong_flag.reset": "Reset", "gui.yutong_flag.refresh": "Refresh",
        "gui.yutong_flag.result": "Server result: %s",
        "gui.yutong_flag.readonly_hint": "Read-only: %s",
        "gui.yutong_flag.ready_hint": "Controls enabled; ranges are checked by the server.",
        "gui.yutong_flag.server_note": "All actions are validated, executed and synced by the server.",
        "message.yutong_flag.result.ok": "Success",
        "message.yutong_flag.result.invalid_player": "Invalid player",
        "message.yutong_flag.result.rate_limited": "Too many requests",
        "message.yutong_flag.result.no_permission": "Permission denied",
        "message.yutong_flag.result.too_far": "Too far away",
        "message.yutong_flag.result.wrong_block": "Not a special flagpole",
        "message.yutong_flag.result.no_block_entity": "Flagpole data missing",
        "message.yutong_flag.result.not_activated": "Flagpole not activated",
        "message.yutong_flag.result.no_entity": "Bound flag not found",
        "message.yutong_flag.result.invalid_params": "Invalid parameters",
        "message.yutong_flag.result.gui_disabled": "Control GUI disabled",
    }
    assert zh.keys() == en.keys()
    for locale, mapping in (("zh_cn", zh), ("en_us", en)):
        dump(ASSETS / "lang" / f"{locale}.json", mapping)

    # Mod-list icon (not used as a block/item texture).
    logo = Image.new("RGBA", (128, 128), (18, 28, 43, 255))
    d = ImageDraw.Draw(logo)
    d.rounded_rectangle((4, 4, 123, 123), radius=18, fill=(24, 38, 58, 255), outline=(78, 104, 139, 255), width=2)
    d.rectangle((58, 19, 65, 109), fill=(231, 181, 88, 255))
    d.ellipse((54, 12, 69, 27), fill=(255, 215, 125, 255))
    d.rectangle((32, 89, 92, 101), fill=(137, 92, 52, 255))
    d.rectangle((39, 81, 85, 89), fill=(169, 117, 64, 255))
    d.polygon([(65, 24), (107, 34), (108, 74), (65, 86)], fill=(223, 45, 55, 255))
    d.polygon([(65, 24), (100, 32), (100, 41), (65, 34)], fill=(246, 216, 132, 255))
    d.line((77, 48, 97, 53), fill=(255, 224, 149, 255), width=3)
    d.line((77, 60, 92, 64), fill=(255, 224, 149, 255), width=3)
    logo.save(RES / "logo.png")


if __name__ == "__main__":
    build_json_resources()
    print("Generated assets under", RES)
