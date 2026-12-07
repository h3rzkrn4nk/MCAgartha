# Agartha: The Hollow Realm — Alpha 1.1.0.2 for Minecraft 1.21.1

**Minecraft 1.21.1** · **Development build and pre-release snapshot**

A fix for the 1.21.1 backport of Alpha 1.1.0.1. Everything else is as in [Release Notes 1.1.0.1 - 1.21.1](Release%20Notes%201.1.0.1%20-%201.21.1.md).

| Minecraft | NeoForge | Java | GeckoLib (NeoForge) | JAR |
|---|---|---|---|---|
| **1.21.1** | 21.1.268 | 21 | 4.9.6 | `agartha-1.21.1-1.1.0.2-alpha-d.jar` / `agartha-1.21.1-1.1.0.2-alpha-prs.jar` |

Worlds from `1.1.0.1-alpha` carry over.

## Fixed

- **Dreams:** dreams are offered again on later nights. Skipping to night with `/time set night` reset the day count on 1.21.1, so every night set that way counted as the night already rolled and the dream was offered only once. Completing a sleep or setting the time now starts a new night; getting up and lying down again in the same night still gives no second roll.
