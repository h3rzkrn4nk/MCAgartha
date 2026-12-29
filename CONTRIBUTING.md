# Contributing to Agartha

Use this public release GitHub repository for bug reports, feature requests, build proposals, and reviews. Open an [issue](https://github.com/h3rzkrn4nk/MCAgartha/issues) to report or discuss an idea. Open a [pull request](https://github.com/h3rzkrn4nk/MCAgartha/pulls) when you have changes to review. Keep follow-up discussion and attachments on the relevant issue or pull request so contributors can find them.

## Join the project

If you’d like to contribute regularly, open a GitHub issue titled `Join the project: <your area>`. Introduce yourself briefly, say what you’d like to work on, and link to any relevant examples you’d like to share (if you have any). Builders, coders, artists, playtesters, writers and documentation contributors are welcome.

If you already see an issue you’d like to work on, comment there with what you plan to tackle and any questions. You can also start with a small pull request. Use the issue or pull request to agree on scope, share progress, and ask for feedback.

Texture contributions are especially appreciated, current textures should be treated as **reference**, they are largely AI generated. They will be reworked over time.

You find them in `src/main/resources/assets/agartha/textures`.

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
3. Edit Java code in `src/main/java` and authored resources in `src/main/resources`. Scripts outside this repository write much of the data, so say in the pull request which data files you changed, and we will carry the change over.
4. Run `./gradlew build` and test the affected behavior in game when practical. For worldgen changes, include a fresh-world seed and coordinates. For performance changes, include comparable before-and-after results.
5. Open a pull request against the relevant branch. Link the issue if there is one, explain the player-visible or technical change, and list the checks you ran. Include screenshots for visual changes and reproduction details for fixes.

Keep each pull request focused on one change. Leave local worlds, logs, build output, and unrelated generated files out of the diff. If a check could not run, say so in the pull request so reviewers know what still needs verification.

## Player wiki

The [player wiki](docs/wiki/README.md) is written in `docs/wiki`. Its tables are generated, so correct the text here and report wrong numbers in an issue. The [GitHub wiki](https://github.com/h3rzkrn4nk/MCAgartha/wiki) and the [Modded Minecraft Wiki](https://moddedmc.wiki/en/project/agartha) are copies that update themselves. Please don't edit them, or `docs/moddedmc-wiki`, by hand.
