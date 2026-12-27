#!/usr/bin/env python3
"""Generate the recipe-unlock advancements that put Agartha recipes in the recipe book.

A recipe only shows in the recipe book once the player has unlocked it. Vanilla unlocks
recipes with hidden advancements under minecraft:recipes/root that fire when the player
picks up a key ingredient. This writes one such advancement per recipe in
data/agartha/recipe/ to data/agartha/advancement/recipes/<tab>/<recipe>.json:

- unlocked by any key ingredient: the recipe's Agartha items and tags, or, for recipes made
  only from vanilla items, every ingredient except common filler such as sticks;
- removes advancements left over from recipes that no longer exist.

Idempotent; run it after adding, renaming or removing recipes. ./gradlew test checks that
every recipe has its advancement.

    dev/generators/generate_recipe_advancements.py
"""

import json
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
DATA = ROOT / "src/main/resources/data/agartha"
RECIPES = DATA / "recipe"
ADVANCEMENTS = DATA / "advancement/recipes"

# Vanilla items too common to unlock a recipe on their own (vanilla also never keys on them).
FILLER = {"minecraft:stick", "minecraft:string", "minecraft:iron_nugget", "minecraft:gold_nugget",
          "minecraft:redstone", "minecraft:coal", "minecraft:charcoal", "#minecraft:planks",
          "#minecraft:wooden_slabs", "#minecraft:logs"}
COMBAT = ("sword", "sunblade", "helmet", "chestplate", "leggings", "boots", "shield", "bow")


def ingredients(recipe):
    """Ingredient ids (items or #tags) of a recipe, in recipe order."""
    found = []

    def add(value):
        if isinstance(value, str):
            found.append(value)
        elif isinstance(value, list):
            for v in value:
                add(v)
        elif isinstance(value, dict):  # older {"item": ...} / {"tag": ...} forms
            if "item" in value:
                found.append(value["item"])
            elif "tag" in value:
                found.append("#" + value["tag"])

    kind = recipe["type"]
    if kind == "minecraft:crafting_shaped":
        for symbol in recipe["key"].values():
            add(symbol)
    elif kind == "minecraft:crafting_shapeless":
        add(recipe["ingredients"])
    elif "ingredient" in recipe:  # smelting, blasting, smoking, campfire, stonecutting
        add(recipe["ingredient"])
    elif kind == "minecraft:smithing_transform":
        for part in ("template", "base", "addition"):
            add(recipe.get(part))
    elif kind == "minecraft:crafting_transmute":
        for part in ("input", "material"):
            add(recipe.get(part))
    return list(dict.fromkeys(found))


def key_ingredients(recipe):
    every = ingredients(recipe)
    own = [i for i in every if i.lstrip("#").startswith("agartha:")]
    if own:
        return own
    useful = [i for i in every if i not in FILLER]
    return useful or every


def tab(name, recipe):
    category = recipe.get("category", "misc")
    if category == "equipment":
        return "combat" if any(word in name for word in COMBAT) else "tools"
    return {"building": "building_blocks", "redstone": "redstone", "food": "food"}.get(category, "misc")


def criterion_name(ingredient):
    return "has_" + ingredient.lstrip("#").split(":", 1)[1].replace("/", "_")


def advancement(recipe_id, keys):
    criteria = {"has_the_recipe": {"conditions": {"recipe": recipe_id}, "trigger": "minecraft:recipe_unlocked"}}
    for key in keys:
        criteria[criterion_name(key)] = {"conditions": {"items": [{"items": key}]}, "trigger": "minecraft:inventory_changed"}
    return {"parent": "minecraft:recipes/root", "criteria": criteria,
            "requirements": [list(criteria)], "rewards": {"recipes": [recipe_id]}}


def main():
    wanted = {}
    for file in sorted(RECIPES.glob("*.json")):
        recipe = json.loads(file.read_text())
        name = file.stem
        if recipe["type"] == "agartha:milling":  # the recipe book has no page for the mill
            continue
        path = ADVANCEMENTS / tab(name, recipe) / f"{name}.json"
        wanted[path] = advancement(f"agartha:{name}", key_ingredients(recipe))
    written = removed = 0
    for path, data in wanted.items():
        text = json.dumps(data, indent=2) + "\n"
        if not path.exists() or path.read_text() != text:
            path.parent.mkdir(parents=True, exist_ok=True)
            path.write_text(text)
            written += 1
    for path in ADVANCEMENTS.rglob("*.json") if ADVANCEMENTS.exists() else []:
        if path not in wanted:
            path.unlink()
            removed += 1
    print(f"{len(wanted)} recipe advancements ({written} written, {removed} stale removed) in {ADVANCEMENTS}")


if __name__ == "__main__":
    main()
