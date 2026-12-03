# Asset generators

One-off Python scripts that generated Agartha's sky, environment, GUI, HUD, glyph and
particle textures. They write straight into `src/main/resources/assets/agartha/`. They
are kept for regenerating or tweaking those textures. Gradle does not build them, and
`tools/package_release.sh` does not copy them to the release.

Needs Python 3 with `numpy` and `Pillow`. Run a script from this folder, for example
`python3 far_shore.py`, then `python3 check.py` to check the generated sky textures (sizes,
wrap seams, animation loops). `preview.py` writes rough composites to `preview/` here.

`seam_panoramas.py` renders the day and night sky panoramas that the Polar Maw seam window
shows (`textures/environment/seam/`, 4 cubemaps of 6 faces): Agartha's from the sky
renderer's own layers, the overworld's procedurally. `SeamPanoramaTest` checks them.
