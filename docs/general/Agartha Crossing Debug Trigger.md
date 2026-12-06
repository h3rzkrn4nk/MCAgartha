# Agartha crossing debug trigger

The `agartha:crossing_debug_trigger` block is invisible, non-colliding, and absent from the creative tab, recipes, and worldgen. It is inert unless the server config option `debug.crossing_debug_block` is enabled. Only operators (permission level 2+) can activate it.

Operator workflow:

1. Enable `crossing_debug_block` in the server config and reload/restart the server.
2. Use `/agartha debug crossing_trigger place <x> <y> <z>` in the intended dimension.
3. Use `/agartha debug crossing_trigger status` to confirm the setting.
4. Right-click the placed block. Overworld uses the normal explicit entry route; Agartha uses the normal explicit return route.
5. Remove it with `/agartha debug crossing_trigger remove <x> <y> <z>`.

The block shares the normal crossing attachment, warmup, payload, transfer, arrival, and cancel paths. It does not replace seam/fall or Maw detection. Test repeated activation, active-session rejection, disabled-setting inertness, failure cleanup, and both entry directions separately from natural seam/fall testing.

