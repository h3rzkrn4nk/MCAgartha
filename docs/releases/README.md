# Releases

Version-specific release notes use `major.minor.patch.index-stage-channel`. Channel `p` denotes a private build, `d` denotes public GitHub development, `prs` denotes a public pre-release test build distributed on GitHub, Modrinth or CurseForge before the first stable major/minor release. Channel `s` denotes a general-purpose snapshot, such as `1.0.2.3-alpha-s`; it may skip private patch/build numbers while documenting the private source commit or build it represents. Official stable artifacts use `r`.

 The versioning cutover occurred on 2026-12-06 with `1.0.0.1-alpha-d`: old `Alpha 0.2.3.x` maps to `1.0.y.z-alpha-d/prs/r/s`, old `0.2.4.x` maps to `1.1.y.z-alpha-d/prs/r/s`, and old `0.2.N.x` maps to `1.(N-3).y.z-alpha-d/prs/r/s`. Historical `alpha-0.2.1-dev` and `alpha-0.2.2-dev` labels remain unchanged. Current private Alpha build is `1.0.3.3-alpha-p`; public Alpha is `1.0.0.0-alpha-r`, Beta is `2.0.0.0-beta-r`, and the first full release is `3.0.0.0-full-r`. Public-release repositories may skip private patch/build numbers and publish the matching general snapshot or stable release instead.

- [Guardian prototype](Guardian%20Prototype%20Notes.md) (unreleased Alpha work; placeholder arenas and assets)

- [1.0.3.3-alpha-p](../planning/Alpha%20Roadmap.md) (current private build)
- [GitHub/Modrinth/CurseForge publication guide](../planning/Alpha%20Roadmap.md) — `p` stays private, `d` goes public GitHub only, `prs` and `r` go to GitHub plus Modrinth/CurseForge, and `s` is a general-purpose snapshot.
- `1.0.3.3-alpha-prs` (example public pre-release snapshot)
- `1.0.2.3-alpha-s` (example general-purpose snapshot)
- [0.2.2](Release%20Notes%200.2.2.md) (historical development build)
- [0.2.1](Release%20Notes%200.2.1.md)
- [0.1.3](Release%20Notes%200.1.3.md)
