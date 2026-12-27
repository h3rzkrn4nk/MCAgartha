#!/usr/bin/env python3
"""Convert Agartha's resources from the Minecraft 26.1 formats to 1.21.1 in place.

The 1.21.1-port branch keeps the content of main; this rewrites what the two versions read
differently, so content merged from main can be converted the same way. Every step is
idempotent: running it on converted files changes nothing.

    python3 tools/port_to_1_21_1.py [--check]

--check reports the files that would change and exits 1 if there are any.
"""
from __future__ import annotations

import argparse
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
RESOURCES = ROOT / "src" / "main" / "resources"
DATA = RESOURCES / "data"
ASSETS = RESOURCES / "assets"

# The dimension's own colours (26.1: dimension_type attributes), which biomes inherited.
DIMENSION_FOG = "#6b817d"
DIMENSION_SKY = "#14243f"
VANILLA_WATER_FOG = 0x050533

changed: list[Path] = []
CHECK = False


def load(path: Path):
    return json.loads(path.read_text(encoding="utf-8"))


def save(path: Path, data, original: str | None = None) -> None:
    text = json.dumps(data, indent=2, ensure_ascii=False) + "\n"
    if original is None and path.exists():
        original = path.read_text(encoding="utf-8")
    # Same content: leave the file (and its formatting) alone.
    if original is not None and json.loads(original) == data:
        return
    changed.append(path)
    if not CHECK:
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text, encoding="utf-8")


def color(value) -> int:
    """26.1 colours are "#rrggbb" strings; 1.21.1 reads ints."""
    if isinstance(value, str):
        return int(value.lstrip("#"), 16)
    return value


# ---------------------------------------------------------------- biomes

BIOME_TAGS: dict[str, list[str]] = {
    "minecraft:gameplay/snow_golem_melts": "snow_golem_melts",
    "minecraft:gameplay/increased_fire_burnout": "increased_fire_burnout",
}


def convert_biomes() -> None:
    tagged: dict[str, set[str]] = {tag: set() for tag in BIOME_TAGS.values()}
    for path in sorted((DATA / "agartha" / "worldgen" / "biome").glob("*.json")):
        biome = load(path)
        biome_id = "agartha:" + path.stem
        attributes = biome.pop("attributes", None)
        effects = biome.setdefault("effects", {})
        if attributes is not None:
            effects.setdefault("sky_color", attributes.get("minecraft:visual/sky_color", DIMENSION_SKY))
            effects.setdefault("fog_color", attributes.get("minecraft:visual/fog_color", DIMENSION_FOG))
            if "minecraft:visual/water_fog_color" in attributes:
                effects.setdefault("water_fog_color", attributes["minecraft:visual/water_fog_color"])
            music = attributes.get("minecraft:audio/background_music")
            if music and "default" in music:
                default = music["default"]
                effects.setdefault("music", {
                    "sound": default["sound"],
                    "min_delay": default.get("min_delay", 12000),
                    "max_delay": default.get("max_delay", 24000),
                    "replace_current_music": default.get("replace_current_music", False),
                })
            for attribute, tag in BIOME_TAGS.items():
                if attributes.get(attribute):
                    tagged[tag].add(biome_id)
        # Required in 1.21.1.
        effects.setdefault("sky_color", DIMENSION_SKY)
        effects.setdefault("fog_color", DIMENSION_FOG)
        effects.setdefault("water_fog_color", VANILLA_WATER_FOG)
        effects.pop("dry_foliage_color", None)  # 1.21.5+
        for key in ("sky_color", "fog_color", "water_color", "water_fog_color", "foliage_color", "grass_color"):
            if key in effects:
                effects[key] = color(effects[key])
        # Zombie horses moved from MONSTER to CREATURE between these versions.
        spawners = biome.get("spawners", {})
        monsters = spawners.get("monster", [])
        horses = [entry for entry in monsters if entry["type"] == "minecraft:zombie_horse"]
        if horses:
            spawners["monster"] = [entry for entry in monsters if entry["type"] != "minecraft:zombie_horse"]
            creatures = spawners.setdefault("creature", [])
            for entry in horses:
                if entry not in creatures:
                    creatures.append(entry)
        save(path, biome)
    for tag, biomes in tagged.items():
        if not biomes:
            continue
        path = DATA / "minecraft" / "tags" / "worldgen" / "biome" / f"{tag}.json"
        existing = load(path)["values"] if path.exists() else []
        values = sorted(set(existing) | biomes)
        save(path, {"replace": False, "values": values})


# ---------------------------------------------------------------- dimension type

# Per dimension type: what 26.1 no longer stores (natural, raids), and the effects used when the
# type names no neoforge:custom_skybox.
DIMENSION_TYPES = {
    "agartha": {"natural": True, "has_raids": True, "effects": "agartha:radiant"},
    # The Astral realm (dreams and the Guardian fight): End-like.
    "agartha_astral_real": {"natural": False, "has_raids": False, "effects": "agartha:astral"},
    # Where whale decks' blocks stand; nobody goes there.
    "whale_decks": {"natural": False, "has_raids": False, "effects": "minecraft:overworld"},
}


def convert_dimension_type() -> None:
    for name, defaults in DIMENSION_TYPES.items():
        path = DATA / "agartha" / "dimension_type" / f"{name}.json"
        if not path.exists():
            continue
        old = load(path)
        if "effects" in old and "attributes" not in old:
            continue
        attributes = old.get("attributes", {})
        bed_rule = attributes.get("minecraft:gameplay/bed_rule", {})
        new = {
            "ultrawarm": False,
            "natural": defaults["natural"],
            "piglin_safe": False,
            "respawn_anchor_works": attributes.get("minecraft:gameplay/respawn_anchor_works", False),
            # 26.1 bed_rule: beds work unless they may never set spawn. Sleeping follows vanilla
            # 1.21.1 (only when dark), as can_sleep "when_dark" did.
            "bed_works": bed_rule.get("can_set_spawn", "always") != "never",
            "has_raids": defaults["has_raids"],
            "has_skylight": old["has_skylight"],
            "has_ceiling": old["has_ceiling"],
            "coordinate_scale": old["coordinate_scale"],
            "ambient_light": old["ambient_light"],
            "logical_height": old["logical_height"],
            "min_y": old["min_y"],
            "height": old["height"],
            "infiniburn": old["infiniburn"],
            "monster_spawn_light_level": old["monster_spawn_light_level"],
            "monster_spawn_block_light_limit": old["monster_spawn_block_light_limit"],
            # AgarthaSkyboxRenderer.State / AstralSkyRenderer; 26.1: neoforge:custom_skybox.
            "effects": attributes.get("neoforge:custom_skybox", defaults["effects"]),
        }
        if old.get("has_fixed_time"):
            new["fixed_time"] = old.get("fixed_time", 6000)
        save(path, new)


# ---------------------------------------------------------------- recipes

def ingredient(value):
    """26.1 (1.21.2+) ingredients are "id", "#tag" or lists of them; 1.21.1 wants objects."""
    if isinstance(value, str):
        return {"tag": value[1:]} if value.startswith("#") else {"item": value}
    if isinstance(value, list):
        return [ingredient(entry) for entry in value]
    return value


def convert_recipes() -> None:
    for path in sorted((DATA / "agartha" / "recipe").glob("*.json")):
        recipe = load(path)
        kind = recipe.get("type")
        if kind == "minecraft:crafting_shaped":
            recipe["key"] = {symbol: ingredient(value) for symbol, value in recipe["key"].items()}
        elif kind == "minecraft:crafting_shapeless":
            recipe["ingredients"] = [ingredient(value) for value in recipe["ingredients"]]
        elif kind in ("minecraft:smelting", "minecraft:blasting", "minecraft:smoking",
                      "minecraft:campfire_cooking", "minecraft:stonecutting", "agartha:milling"):
            recipe["ingredient"] = ingredient(recipe["ingredient"])
        elif kind == "minecraft:smithing_transform":
            for key in ("template", "base", "addition"):
                recipe[key] = ingredient(recipe[key])
            recipe.pop("category", None)
        elif kind in ("minecraft:crafting_transmute", "agartha:crafting_transmute"):
            # dev.agartha.recipe.TransmuteRecipe: 1.21.1 has no transmute recipe.
            recipe["type"] = "agartha:crafting_transmute"
            recipe["input"] = ingredient(recipe["input"])
            recipe["material"] = ingredient(recipe["material"])
        save(path, recipe)


def convert_enchanting_tags() -> None:
    """26.1 split 1.21.1's enchantable/sword into melee_weapon (looting, knockback) and sweeping."""
    folder = DATA / "minecraft" / "tags" / "item" / "enchantable"
    melee, sweeping = folder / "melee_weapon.json", folder / "sweeping.json"
    if sweeping.exists():
        save(folder / "sword.json", load(sweeping))
    for old in (melee, sweeping):
        if old.exists():
            changed.append(old)
            if not CHECK:
                old.unlink()


# ---------------------------------------------------------------- assets

def convert_atlases() -> None:
    # 26.1 calls the chest atlas "chests"; 1.21.1 "chest".
    old = ASSETS / "minecraft" / "atlases" / "chests.json"
    if old.exists():
        save(ASSETS / "minecraft" / "atlases" / "chest.json", load(old))
        if not CHECK:
            old.unlink()


ITEM_MODELS = ASSETS / "agartha" / "models" / "item"
# Item properties registered by dev.agartha.client.AgarthaItemProperties.
ENCHANTED = "agartha:enchanted"
ANGLE = "minecraft:angle"


def model_ref(definition: dict) -> str:
    if definition.get("type") != "minecraft:model":
        raise ValueError(f"not a plain model: {definition}")
    return definition["model"]


def item_model(item: str, parent: str) -> tuple[Path, dict]:
    """The models/item file for an item whose 26.1 definition points at {@code parent}: the
    file itself when it is that model, else a child of it."""
    path = ITEM_MODELS / f"{item}.json"
    if parent == f"agartha:item/{item}" and path.exists():
        return path, load(path)
    return path, {"parent": parent}


def convert_item_models() -> None:
    """26.1 items/<id>.json definitions become 1.21.1 models/item/<id>.json models: 1.21.1
    reads only the latter. Tints are registered in Java (LacedLeafTints.registerItems);
    chests render through AgarthaChestItemRenderer."""
    for path in sorted((ASSETS / "agartha" / "items").glob("*.json")):
        item = path.stem
        model = load(path)["model"]
        kind = model.get("type")
        if kind == "minecraft:model":
            target, data = item_model(item, model_ref(model))
        elif kind == "minecraft:special" and model["model"].get("type") == "minecraft:chest":
            target, data = ITEM_MODELS / f"{item}.json", {"parent": "minecraft:item/chest"}
        elif kind == "minecraft:condition" and model.get("component") == "minecraft:enchantments":
            target, data = item_model(item, model_ref(model["on_false"]))
            data["overrides"] = [{"predicate": {ENCHANTED: 1}, "model": model_ref(model["on_true"])}]
        elif kind == "minecraft:condition" and model.get("component") == "minecraft:lodestone_tracker":
            # Both branches show the same frames (pointing at the lodestone, or spinning);
            # 1.21.1's compass angle property picks the target itself.
            dispatch = model["on_true"]
            scale = dispatch["scale"]
            entries = dispatch["entries"]
            target = ITEM_MODELS / f"{item}.json"
            data = {"parent": model_ref(entries[0]["model"]), "overrides": [
                {"predicate": {ANGLE: round(entry["threshold"] / scale, 6)}, "model": model_ref(entry["model"])}
                for entry in entries
            ]}
        else:
            raise ValueError(f"{path}: unsupported item model {kind}")
        save(target, data)


def convert_block_models() -> None:
    """Element light_emission (vanilla 1.21.2+) becomes NeoForge's neoforge_data.block_light,
    which raises the face's block light the same way (the emissive vein layers)."""
    for path in sorted((ASSETS / "agartha" / "models").rglob("*.json")):
        original = path.read_text(encoding="utf-8")
        model = json.loads(original)
        # 1.21.1 does not infer a cutout layer for custom crossed plants.
        if model.get("parent") in ("minecraft:block/cross", "minecraft:block/tinted_cross"):
            model.setdefault("render_type", "minecraft:cutout")
        for element in model.get("elements", []):
            if "light_emission" in element:
                element.setdefault("neoforge_data", {})["block_light"] = element.pop("light_emission")
        save(path, model, original)


# ---------------------------------------------------------------- worldgen

# Vanilla pale oak (1.21.4) is not in 1.21.1. The laced pale oak trees mix their glowing
# blocks with Agartha's own pale wood instead.
BLOCK_RENAMES = {
    "minecraft:pale_oak_log": "agartha:pale_log",
    "minecraft:stripped_pale_oak_log": "agartha:stripped_pale_log",
    "minecraft:pale_oak_wood": "agartha:pale_wood",
    "minecraft:stripped_pale_oak_wood": "agartha:stripped_pale_wood",
    "minecraft:pale_oak_leaves": "agartha:pale_leaves",
    "minecraft:pale_oak_sapling": "agartha:pale_sapling",
    "minecraft:pale_oak_planks": "agartha:pale_planks",
}
# 26.1 single-block vegetation features 1.21.1 lacks (its own are random patches): inlined.
SIMPLE_BLOCK_FEATURES = {
    "minecraft:tall_grass": "minecraft:tall_grass",
    "minecraft:large_fern": "minecraft:large_fern",
    "minecraft:waterlily": "minecraft:lily_pad",
}
# Placed features of 1.21.5+ blocks (bush, firefly bush, leaf litter, wildflowers, dry grass),
# vanilla or Agartha's, dropped from the biomes. Their files are removed.
DROPPED_FEATURES = {
    "minecraft:patch_bush", "minecraft:patch_firefly_bush_near_water", "minecraft:patch_leaf_litter",
    "minecraft:wildflowers_birch_forest", "minecraft:patch_dry_grass_badlands",
    "agartha:swamp_firefly_bushes", "agartha:verdant_bush",
}
# 1.21.5+ vanilla placed features with a 1.21.1 counterpart.
FEATURE_RENAMES = {"minecraft:patch_grass_meadow": "minecraft:patch_grass_plain"}
# Tree decorators of 1.21.4+ (pale moss, leaf litter on the ground): no 1.21.1 counterpart.
DROPPED_DECORATORS = {"minecraft:pale_moss", "minecraft:place_on_ground"}


def rename_blocks(value):
    if isinstance(value, str):
        return BLOCK_RENAMES.get(value, value)
    if isinstance(value, list):
        return [rename_blocks(entry) for entry in value]
    if isinstance(value, dict):
        return {key: rename_blocks(entry) for key, entry in value.items()}
    return value


def simplify_providers(value):
    """26.1's rule_based_state_provider (1.21.5+) becomes the provider it falls back on, or the
    first rule's: in Agartha's data the rules only guard dirt below trunks."""
    if isinstance(value, list):
        return [simplify_providers(entry) for entry in value]
    if not isinstance(value, dict):
        return value
    if value.get("type") == "minecraft:rule_based_state_provider":
        chosen = value.get("fallback") or value["rules"][0]["then"]
        return simplify_providers(chosen)
    return {key: simplify_providers(entry) for key, entry in value.items()}


def convert_tree(config: dict) -> dict:
    if "below_trunk_provider" in config:
        config["dirt_provider"] = simplify_providers(config.pop("below_trunk_provider"))
        config.setdefault("force_dirt", False)
    config["decorators"] = [d for d in config.get("decorators", []) if d.get("type") not in DROPPED_DECORATORS]
    return config


def convert_configured(feature: dict) -> dict:
    if feature.get("type") == "minecraft:tree":
        convert_tree(feature["config"])
    feature = simplify_providers(feature)

    # Trees nested in other features (random_selector, habitat features) as inline objects.
    def walk(value):
        if isinstance(value, dict):
            if value.get("type") == "minecraft:tree" and isinstance(value.get("config"), dict):
                convert_tree(value["config"])
            for entry in value.values():
                walk(entry)
        elif isinstance(value, list):
            for entry in value:
                walk(entry)
    walk(feature)
    return feature


# Placement fields holding an int provider (random_offset); float and height providers have
# a trapezoid of their own in 1.21.1 and are left alone.
INT_SPREAD_FIELDS = {"xz_spread", "y_spread"}


def triangle_int(provider: dict) -> dict:
    """26.1's int trapezoid (1.21.4+), symmetric with no plateau, samples
    nextInt(a + 1) - nextInt(a + 1): P(k) is proportional to a + 1 - |k|. A 1.21.1
    weighted_list of constants gives exactly that distribution."""
    low, high, plateau = provider["min"], provider["max"], provider["plateau"]
    if plateau != 0 or low != -high:
        raise SystemExit(f"int trapezoid {provider} has no exact 1.21.1 form")
    return {"type": "minecraft:weighted_list",
            "distribution": [{"data": k, "weight": high + 1 - abs(k)} for k in range(low, high + 1)]}


def convert_int_trapezoids(value):
    if isinstance(value, list):
        return [convert_int_trapezoids(entry) for entry in value]
    if not isinstance(value, dict):
        return value
    out = {}
    for key, entry in value.items():
        if key in INT_SPREAD_FIELDS and isinstance(entry, dict) and entry.get("type") == "minecraft:trapezoid":
            out[key] = triangle_int(entry)
        else:
            out[key] = convert_int_trapezoids(entry)
    return out


def convert_worldgen() -> None:
    worldgen = DATA / "agartha" / "worldgen"
    for path in sorted((worldgen / "configured_feature").glob("*.json")):
        original = path.read_text(encoding="utf-8")
        save(path, rename_blocks(convert_configured(json.loads(original))), original)
    for path in sorted((worldgen / "placed_feature").glob("*.json")):
        if "agartha:" + path.stem in DROPPED_FEATURES:
            if path.exists():
                changed.append(path)
                if not CHECK:
                    path.unlink()
            continue
        placed = load(path)
        feature = placed["feature"]
        if isinstance(feature, str) and feature in SIMPLE_BLOCK_FEATURES:
            placed["feature"] = {"type": "minecraft:simple_block", "config": {"to_place": {
                "type": "minecraft:simple_state_provider", "state": {"Name": SIMPLE_BLOCK_FEATURES[feature]}}}}
        elif isinstance(feature, dict):
            placed["feature"] = convert_configured(feature)
        save(path, convert_int_trapezoids(rename_blocks(placed)))
    for path in sorted((worldgen / "biome").glob("*.json")):
        biome = load(path)
        if isinstance(biome.get("carvers"), list):
            # 26.1 has one carving step; 1.21.1 keys carvers by step (air, liquid).
            biome["carvers"] = {"air": biome["carvers"]}
        biome["features"] = [[FEATURE_RENAMES.get(f, f) for f in step if f not in DROPPED_FEATURES]
                             for step in biome["features"]]
        save(path, biome)
    convert_noise_settings(worldgen / "noise_settings" / "agartha.json")
    # Loot tables and the laced variant table name the pale oak blocks too.
    for path in [RESOURCES / "laced_variants.json", *sorted((DATA / "agartha" / "loot_table").rglob("*.json"))]:
        original = path.read_text(encoding="utf-8")
        if "pale_oak" in original:
            save(path, rename_blocks(json.loads(original)), original)


# Dimension height (dimension_type): the gradient spans it.
MIN_Y, HEIGHT = 0, 384
# 1.21.1 finds the preliminary surface scanning down for density above this.
SURFACE_THRESHOLD = 0.390625
SURFACE_SLOPE = 1.0 / 32.0


def convert_noise_settings(path: Path) -> None:
    """26.1's router gives the preliminary surface level directly (2D); 1.21.1 derives it
    from initial_density_without_jaggedness (3D), the highest y where it exceeds 0.390625.
    The density built here, (surface - y) / 32 + 0.390625 + 1/64, crosses that threshold at
    the surface, so 1.21.1 finds the same height (to its cell size)."""
    settings = load(path)
    router = settings["noise_router"]
    if "preliminary_surface_level" not in router:
        return
    surface = router.pop("preliminary_surface_level")
    minus_y = {"type": "minecraft:y_clamped_gradient", "from_y": MIN_Y, "to_y": MIN_Y + HEIGHT,
               "from_value": -MIN_Y * SURFACE_SLOPE, "to_value": -(MIN_Y + HEIGHT) * SURFACE_SLOPE}
    router_items = list(router.items())
    density = {"type": "minecraft:add",
               "argument1": {"type": "minecraft:add",
                             "argument1": {"type": "minecraft:mul", "argument1": SURFACE_SLOPE, "argument2": surface},
                             "argument2": minus_y},
               "argument2": SURFACE_THRESHOLD + SURFACE_SLOPE / 2}
    # Keep 1.21.1's field order: initial density sits before final_density.
    new_router = {}
    for key, value in router_items:
        if key == "final_density":
            new_router["initial_density_without_jaggedness"] = density
        new_router[key] = value
    settings["noise_router"] = new_router
    save(path, settings)


# ---------------------------------------------------------------- custom registries

def convert_rituals() -> None:
    """Ritual offerings are Ingredient codecs: 1.21.1 objects, not 26.1 strings."""
    for path in sorted((DATA / "agartha" / "agartha" / "ritual").glob("*.json")):
        ritual = load(path)
        if "offering" in ritual:
            ritual["offering"] = ingredient(ritual["offering"])
        for entry in ritual.get("offering_all", []):
            entry["item"] = ingredient(entry["item"])
        save(path, ritual)


def convert_advancements() -> None:
    """Advancement tab backgrounds: 26.1 names a texture id (agartha:gui/...); 1.21.1 reads a
    full texture path (agartha:textures/gui/....png), otherwise the tab shows the missing texture."""
    for path in sorted((DATA / "agartha" / "advancement").rglob("*.json")):
        advancement = load(path)
        display = advancement.get("display", {})
        background = display.get("background")
        if isinstance(background, str) and not background.endswith(".png"):
            namespace, _, texture = background.rpartition(":")
            display["background"] = f"{namespace or 'minecraft'}:textures/{texture}.png"
        save(path, advancement)


def convert_geckolib() -> None:
    # GeckoLib 4 scans geo/ and animations/; GeckoLib 5 moved both under geckolib/.
    for namespace in ASSETS.iterdir():
        if not namespace.is_dir():
            continue
        for source, target, suffix in (("models", "geo", ".geo.json"),
                                       ("animations", "animations", ".animation.json")):
            folder = namespace / "geckolib" / source
            for path in sorted(folder.rglob("*.json")):
                relative = path.relative_to(folder)
                save(namespace / target / relative.with_name(path.stem + suffix), load(path))


# ---------------------------------------------------------------- loot tables

def convert_filtered(value):
    """26.1's filtered function has on_pass/on_fail; 1.21.1's has one "modifier" and no else
    branch. The only on_fail in use drops the map that never became a filled map."""
    if isinstance(value, list):
        out = []
        for entry in value:
            if isinstance(entry, dict) and entry.get("function") == "minecraft:filtered" and "on_pass" in entry:
                out.append({"function": entry["function"], "item_filter": entry["item_filter"],
                            "modifier": convert_filtered(entry["on_pass"])})
                if "on_fail" in entry:
                    assert entry["item_filter"] == {"items": "minecraft:filled_map"}, "unhandled on_fail"
                    out.append({"function": entry["function"], "item_filter": {"items": "minecraft:map"},
                                "modifier": convert_filtered(entry["on_fail"])})
            else:
                out.append(convert_filtered(entry))
        return out
    if isinstance(value, dict):
        return {key: convert_filtered(entry) for key, entry in value.items()}
    return value


def convert_loot_tables() -> None:
    for path in sorted((DATA / "agartha" / "loot_table").rglob("*.json")):
        table = load(path)
        converted = convert_filtered(table)
        if converted.get("type") == "minecraft:entity_interact":
            converted = {**converted, "type": "minecraft:gift"}  # Not in 1.21.1; LandWildlife rolls it itself.
        if converted != table:
            save(path, converted)


# ---------------------------------------------------------------- structure templates

# Blocks newer than 1.21.1: left as they are, they place as air.
TEMPLATE_BLOCKS = {
    "minecraft:iron_chain": "minecraft:chain",
    "minecraft:exposed_lightning_rod": "minecraft:lightning_rod",
    "minecraft:weathered_lightning_rod": "minecraft:lightning_rod",
    "minecraft:oxidized_lightning_rod": "minecraft:lightning_rod",
    "minecraft:stripped_pale_oak_wood": "minecraft:stripped_birch_wood",
}
GENERIC_ATTRIBUTES = {"armor", "armor_toughness", "max_health", "movement_speed", "knockback_resistance",
                      "oxygen_bonus"}


def plain(value):
    """An NBT text component as JSON: 26.1 stores it as NBT, 1.21.1 as a JSON string."""
    if isinstance(value, dict):
        if set(value) == {""}:
            return plain(value[""])
        return {key: plain(entry) for key, entry in value.items()}
    if isinstance(value, list):
        return [plain(entry) for entry in value]
    if hasattr(value, "tag"):
        return bool(value.value) if value.tag == 1 else value.value
    return value


def json_text(value, nbt):
    if isinstance(value, str) and value[:1] in ('"', "{", "["):
        try:
            json.loads(value)
            return value
        except ValueError:
            pass
    return nbt.String(json.dumps(plain(value), ensure_ascii=False))


def convert_template_value(value, nbt):
    if isinstance(value, list):
        for index, entry in enumerate(value):
            value[index] = convert_template_value(entry, nbt)
        return value
    if not isinstance(value, dict):
        return value
    for key, entry in list(value.items()):
        value[key] = convert_template_value(entry, nbt)
    if value.get("Name") in TEMPLATE_BLOCKS:
        value["Name"] = nbt.String(TEMPLATE_BLOCKS[value["Name"]])
    for side in ("front_text", "back_text"):
        for key in ("messages", "filtered_messages"):
            lines = value.get(side, {}).get(key)
            if lines is not None:
                value[side][key] = nbt.List(8, [json_text(line, nbt) for line in lines])
    if "CustomName" in value:
        value["CustomName"] = json_text(value["CustomName"], nbt)
    pages = value.get("minecraft:written_book_content", {}).get("pages", [])
    for index, page in enumerate(pages):
        if isinstance(page, dict):
            page["raw"] = json_text(page["raw"], nbt)
        else:
            pages[index] = json_text(page, nbt)
    for attribute in value.get("attributes", []):
        if isinstance(attribute, dict):
            name = attribute.get("id", "").removeprefix("minecraft:")
            if name in GENERIC_ATTRIBUTES:
                attribute["id"] = nbt.String("minecraft:generic." + name)
    equipment = value.pop("equipment", None) if str(value.get("id", "")) == "minecraft:armor_stand" else None
    if equipment is not None:
        value["ArmorItems"] = nbt.List(10, [equipment.get(slot, {}) for slot in ("feet", "legs", "chest", "head")])
        value["HandItems"] = nbt.List(10, [equipment.get(slot, {}) for slot in ("mainhand", "offhand")])
    return value


def convert_structures() -> None:
    sys.path.insert(0, str(ROOT / "dev" / "generators"))
    import generate_phase5_structures as nbt

    for path in sorted(DATA.rglob("*.nbt")):
        template = nbt.read_nbt(path)
        converted = convert_template_value(nbt.read_nbt(path), nbt)
        if repr_nbt(converted) != repr_nbt(template):
            changed.append(path)
            if not CHECK:
                nbt.write_nbt(str(path), converted)


def repr_nbt(value):
    """Comparable form of what read_nbt returns (Tagged has no equality of its own)."""
    if isinstance(value, dict):
        return {key: repr_nbt(entry) for key, entry in value.items()}
    if isinstance(value, list):
        return [repr_nbt(entry) for entry in value]
    return (value.tag, value.value) if hasattr(value, "tag") and hasattr(value, "value") else value


# ---------------------------------------------------------------- spawns

# Mobs added after 1.21.1: a spawner naming one would fail the whole registry load.
NEWER_ENTITIES = {"minecraft:nautilus", "minecraft:zombie_nautilus", "minecraft:copper_golem",
                  "minecraft:happy_ghast", "minecraft:camel_husk", "minecraft:parched", "minecraft:creaking"}


def convert_biome_modifiers() -> None:
    for path in sorted(DATA.glob("*/neoforge/biome_modifier/*.json")):
        data = load(path)
        spawners = data.get("spawners")
        if not isinstance(spawners, list):
            continue
        kept = [s for s in spawners if not (isinstance(s, dict) and s.get("type") in NEWER_ENTITIES)]
        if kept != spawners:
            save(path, {**data, "spawners": kept})


def drop_villager_trades() -> None:
    """26.1 loads villager and trader offers from data; 1.21.1 has no such registries. dev.agartha.climbing.ClimbingTrades
    and dev.agartha.npc.OverworldTraders make the same offers in Java, so the data copies go."""
    for root in (DATA / "agartha" / "villager_trade", DATA / "agartha" / "trade_set", DATA / "agartha" / "tags" / "villager_trade",
                 DATA / "minecraft" / "tags" / "villager_trade"):
        for path in sorted(root.rglob("*.json")) if root.exists() else []:
            changed.append(path)
            if not CHECK:
                path.unlink()


TEXT_COMPONENTS = ("minecraft:custom_name", "minecraft:item_name")


def stringify_item_text(value):
    """Item components hold text as JSON strings on 1.21.1, as plain objects on 26.1."""
    if isinstance(value, list):
        return [stringify_item_text(entry) for entry in value]
    if not isinstance(value, dict):
        return value
    out = {key: stringify_item_text(entry) for key, entry in value.items()}
    components = out.get("components")
    if isinstance(components, dict):
        for key in TEXT_COMPONENTS:
            if isinstance(components.get(key), dict):
                components[key] = json.dumps(components[key], ensure_ascii=False)
        lore = components.get("minecraft:lore")
        if isinstance(lore, list):
            components["minecraft:lore"] = [line if isinstance(line, str) else json.dumps(line, ensure_ascii=False) for line in lore]
    return out


def convert_item_text() -> None:
    for folder in (DATA / "agartha" / "agartha", DATA / "agartha" / "recipe"):
        for path in sorted(folder.rglob("*.json")):
            text = path.read_text(encoding="utf-8")
            if '"components"' in text:
                save(path, stringify_item_text(json.loads(text)), text)


def list_loot_modifiers() -> None:
    """1.21.1 only loads the loot modifiers named in this file; 26.1 loads every file in the folder."""
    names = sorted(f"agartha:{path.stem}" for path in (DATA / "agartha" / "loot_modifiers").glob("*.json"))
    save(DATA / "neoforge" / "loot_modifiers" / "global_loot_modifiers.json", {"replace": False, "entries": names})


STEPS = [drop_villager_trades, list_loot_modifiers, convert_item_text, convert_biomes, convert_dimension_type, convert_recipes, convert_enchanting_tags, convert_atlases, convert_item_models,
         convert_block_models, convert_worldgen, convert_rituals, convert_loot_tables, convert_advancements, convert_geckolib,
         convert_structures, convert_biome_modifiers]


def main() -> int:
    global CHECK
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--check", action="store_true", help="report files that would change; change nothing")
    CHECK = parser.parse_args().check
    for step in STEPS:
        step()
    for path in changed:
        print(path.relative_to(ROOT))
    print(f"{len(changed)} file(s) {'would change' if CHECK else 'changed'}", file=sys.stderr)
    return 1 if CHECK and changed else 0


if __name__ == "__main__":
    sys.exit(main())
