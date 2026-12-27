# Contributing to Agartha

Use this public release GitHub repository for bug reports, feature requests, build proposals, and reviews. Open an [issue](https://github.com/h3rzkrn4nk/MCAgartha/issues) to report or discuss an idea. Open a [pull request](https://github.com/h3rzkrn4nk/MCAgartha/pulls) when you have changes to review. Keep follow-up discussion and attachments on the relevant issue or pull request so contributors can find them.

## Join the project

If you’d like to contribute regularly, open a GitHub issue titled `Join the project: <your area>`. Introduce yourself briefly, say what you’d like to work on, and link to any relevant examples you’d like to share (if you have any). Builders, coders, artists, playtesters, writers and documentation contributors are welcome.

If you already see an issue you’d like to work on, comment there with what you plan to tackle and any questions. You can also start with a small pull request. Use the issue or pull request to agree on scope, share progress, and ask for feedback.

Texture contributions are especially appreciated, current textures should be treated as **reference**, they are largely AI generated. They will be reworked over time; the [texture checklist](docs/texture-checklist/README.md) shows which are final.

To edit them, run `python3 tools/package_textures.py`. It writes a texture pack to `build/texture-pack/` with every texture, the block and item models, and the creature models in a form [Blockbench](https://www.blockbench.net) opens. The pack also works as a resource pack, so you can see changes in the game without a build. `python3 tools/package_textures.py --apply <folder>` copies the textures you changed back into the mod; its `README.txt` has the details.

## Report a bug

Search open and closed issues first. If you find the same problem, add any new reproduction details to that issue. For a new issue, include:

- A short title that identifies the problem.
- The Agartha version or commit, plus the Minecraft, NeoForge, and Java versions.
- Whether you tested in single-player or on a server. Mention other mods, shader packs, or Distant Horizons if relevant.
- Steps to reproduce, what you expected, and what actually happened.
- For world generation, include the seed, dimension, coordinates, biome if known, and whether the chunks were newly generated. Use a fresh world when checking a terrain change.
- For crashes, attach the crash report and relevant lines from `logs/latest.log`. For visual bugs, attach a screenshot or short clip. Remove credentials and private server details from attachments.

If you can reproduce the issue with Agartha and its required dependencies alone, mention that. If the bug only appears with a specific mod or shader setup, include the combination that triggers it.

## Suggest a feature

Open an issue and describe what you want the player to experience, where it fits in Agartha, and what a small first version could look like. Include sketches or references if they help explain the idea. For changes that span several systems, discuss the scope in the issue before starting implementation.

## Contribute a build

Use an issue to propose a landmark, ruin, interior, encounter space, or other build. You can also use an issue to ask about which structures are planned. Include:

- The intended biome or region, the build's purpose, and its approximate footprint and height.
- Screenshots from several angles, with entrances, interiors, and player routes visible where applicable.
- The Minecraft version, the block palette, and any required mod blocks. Identify the entrance, anchor point, or preferred orientation if the build would generate as a structure.
- Any work still needed, such as terrain blending, loot, or generation rules.

Attach a structure export such as a Minecraft structure block `.nbt` file if you have one. Screenshots are enough for an initial proposal. When the build is ready to integrate, link the issue from a pull request with the agreed asset and any generation changes. Submit builds and assets you made or have permission to contribute under the project's [MIT License](LICENSE), and include any required credits.

## Contribute code, data, or docs

1. Fork the repository and create a branch from `main` for the Minecraft 26.1.2 line.
2. Use Java 25 and the checked-in Gradle wrapper. See the [README](README.md) for client and packaged-build setup.
3. Edit Java code in `src/main/java` and authored resources in `src/main/resources`. Much of the data, many structures and most placeholder textures are written by the Python scripts in `dev/generators` and `dev/asset-generators`. If a script writes the file you want to change, change the script, run it and include its output. Some structure templates have been reworked by hand since: check the structure's page in [docs/structures](docs/structures/README.md) before running its generator. If you change text, an NPC, a quest or an item, run `python3 dev/generators/generate_text_index.py` so the [text index](docs/story/Text%20Index.md) stays current. If you change a biome, a creature, a glyph, a shop or a recipe, run `python3 dev/generators/generate_wiki.py` to refresh the tables of the [player wiki](docs/wiki/README.md) (after a recipe change with `--pictures`, which starts the game to retake the recipe pictures), and correct its pages if they no longer hold.
4. Run `./gradlew build` and test the affected behavior in game when practical. For worldgen changes, include a fresh-world seed and coordinates. For performance changes, include the benchmark command and comparable before-and-after results. `tools/benchmark_worldgen.sh --full` runs the full suite.
5. Open a pull request against the relevant branch. Link the issue if there is one, explain the player-visible or technical change, and list the checks you ran. Include screenshots for visual changes and reproduction details for fixes.

Keep each pull request focused on one change. Leave local worlds, logs, build output, and unrelated generated files out of the diff. If a check could not run, say so in the pull request so reviewers know what still needs verification.

## Player wiki

The [player wiki](docs/wiki/README.md) is written in `docs/wiki`. [`docs/moddedmc-wiki`](docs/moddedmc-wiki) is the same guide for the [Modded Minecraft Wiki](https://moddedmc.wiki), with a page of recipes and uses for each item. A script writes that folder, so never edit it by hand:

```
python3 dev/generators/generate_wiki.py
python3 dev/generators/generate_moddedmc_wiki.py
```

- **New item without a flat texture, or changed item stats:** run `./gradlew -PmoddedmcWiki runWikiExportClient` before the second script, with `JAVA_HOME` set to Java 21 or later. It starts the game, takes a picture of every item, writes their stats and closes again. The script keeps what the wiki needs.
- **Preview:** `./gradlew -PmoddedmcWiki previewDocs`, then open <http://localhost:3000>. This needs Node.js 24 or later. The preview shows no recipes.

### GitHub wiki

`docs/wiki` is also the [GitHub wiki](https://github.com/h3rzkrn4nk/MCAgartha/wiki) of the public repository. When a push there changes it, the workflow `publish-github-wiki.yml` converts the pages with [`tools/github_wiki.py`](tools/github_wiki.py) and replaces the whole wiki, so never edit the wiki on GitHub. To see the result first, run `python3 tools/github_wiki.py build/github-wiki`.

One maintainer does this once: open the Wiki tab of the public repository and save a first page with any text. GitHub creates the wiki only then. Afterwards run the workflow from the Actions tab.

### Modded Minecraft Wiki


One maintainer does this once:

1. In `gradle.properties`, set `modrinth_project` or `curseforge_project` to Agartha's slug on that site, and run the second script again. The project there must be public, and its source link must be the address of the repository in step 3.
2. Push `docs/moddedmc-wiki` and `.github/workflows/deploy-wiki.yml` to the public repository.
3. Log in to <https://moddedmc.wiki> with the GitHub account `h3rzkrn4nk`, choose **New Project** and enter the repository `https://github.com/h3rzkrn4nk/MCAgartha`, the branch `main` and the path `/docs/moddedmc-wiki`.
4. In the GitHub repository's settings, add the Actions variable `MODDEDMC_WIKI` with the value `true`. From then on, every push that changes the folder updates the site.

To offer pages for Minecraft 1.21.1 as well, its branch needs the same folder. Then name the branch under `versions` in `sinytra-wiki.json`, which the script writes.
