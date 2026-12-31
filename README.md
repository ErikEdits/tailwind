# Tailwind

Client-side FPS mod for Minecraft **1.21.11 (Fabric)**. Dropped items, mobs, redstone and pistons, light updates,
block entities and particles cost far fewer frames, from a few hoppers up to farms with thousands of items. It only
changes what your own client draws and computes. The server needs nothing, and nothing different is sent to it.

Tailwind was called FarmFPS before its first public release; it takes over the settings in `config/farmfps.json`.

- Fabric Loader 0.16+; Fabric API is **not** needed.
- Works next to Sodium, Lithium, EntityCulling, ImmediatelyFast, Entity Texture/Model Features, LambDynamicLights
  and Mod Menu (tested together). With an Iris shader pack on, the moving-block cache steps aside and baked chests
  use the normally shaded variant (not yet tested with a real shader pack).
- Everything can be switched off: the master switch (F7), every section and every single option.

The **[wiki](https://github.com/ErikEdits/tailwind/wiki)** explains installation, every setting with its default and
range, the presets, compatibility with other mods, and has an FAQ.

## Results

Measured with 1.0.0. 1.1.0 adds the far-light and item-light settings: in the same farm test with the mods listed
below that took Tailwind from 138 to 204 fps (in a world with its own server, so lower numbers than below).

A sea pickle farm (4 copies of a 48-module farm, about 192 modules) on a real Paper 1.21.11 server, measured
by a hidden test client standing at the farm's "AFK HERE" sign. The FPS columns show Tailwind off → on.

| Client | View | Tailwind off | Tailwind on |
|---|---|---|---|
| Tailwind only | AFK sign | 2.5 fps | 84 fps |
| Tailwind only | above the middle | 9 fps | 203 fps |
| Tailwind only | in front of the farm | 36 fps | 407 fps |
| with Sodium, Lithium, EntityCulling, ImmediatelyFast, ETF, EMF, LambDynamicLights | AFK sign | 21 fps | 344 fps |
| same | above the middle | 16 fps | 484 fps |
| same | in front of the farm | 24 fps | 834 fps |

During these runs the server ran at 12-14 TPS, and the client saw 2,000-4,000 sea pickle items at a time. Near the
camera the picture is checked to match vanilla: at most 0.21% of the pixels within 16 blocks differ, which is about
the noise between two vanilla frames.

## What it does

| Area | What changes |
|---|---|
| Dropped items | Items that are not on screen and whose position the server sends anyway (in water, lying still) skip their client physics. Item piles are drawn as a few copies per block, flat items far away without edge faces, glint only up to 24 blocks. |
| Redstone and pistons | Moving piston blocks are drawn once and then only moved (exact, about 5x cheaper). Far moving blocks are capped. Busy chunk sections are rebuilt at most every 200 ms; near the camera they are always rebuilt at once. |
| Light | Far block light changes (sea pickles growing and being harvested, lamps) are taken from the server's light packets instead of being worked out again by the client. Near the camera the client computes them at once as in vanilla. |
| Block entities | Chests, shulker boxes, beds and sign boards are baked into the chunk mesh instead of being drawn one by one every frame. Lids still open and close. Other block entities have distance limits and frustum culling. |
| Particles | Exact collision shortcut and one-pass ticking. There are caps per kind (bubbles, splashes, dust ...), and particles behind the camera are not made. Your own particles within 5 blocks are never refused. |
| Entities | Crowd limit per block (mob farms), distance limits per kind, occlusion culling of hidden mobs, and less frequent ticks for far mobs. |
| Details | Shadows, name tags, armour and small details far away. Faster translucent sorting and less memory churn. |
| Client work | Sounds start off the render thread, no interpolation work for idle entities, no empty collision searches. With LambDynamicLights: quicker light source removal, and dropped items glow only within 16 blocks. |

## Using it

- **F7**: Tailwind on/off. Shows the FPS before and after, so you can see what it does right where you stand.
- **F8**: settings. They are also reachable from Mod Menu, a button in Video Settings, and a page in Sodium's options.
- **Presets**:
  - *Vanilla-like*: only savings nobody can see.
  - *Balanced*: the defaults.
  - *Farm*: stronger limits for item piles, bubbles and redstone particles.
  - *Max FPS*: far things look simpler.
- **AFK boost** (off by default): switches to the Max FPS preset after some minutes without input, and back on the first key press.
- **F3**: shows a compact Tailwind line (counters per frame).

## What you might notice

- Moving pistons farther than 48 blocks, or beyond the nearest 128, are not drawn while they move.
- In very dense mob crowds (hundreds of mobs) some mobs 12+ blocks away are left out.
- Far item piles show fewer copies.
- Distant baked chests use the terrain's mipmaps, so they look a little smoother than vanilla's.
- Light changes farther than 24 blocks show up a tick or two later (when the server's light packet arrives).
- With LambDynamicLights, dropped items farther than 16 blocks no longer light up the blocks around them.

Every one of these has its own option, and the *Vanilla-like* preset turns all of them off.

## Tips for big farms

- **Java garbage collector**: with 4-6 GB of memory, the start option `-XX:+UseZGC -XX:+ZGenerational` removes most of
  the remaining 10-20 ms stutters.
- **LambDynamicLights**: every dropped sea pickle is a light source. Tailwind keeps only the ones within 16 blocks
  (setting "Glowing items up to"). Turning off dynamic light for *entities* in its own settings saves the rest.

## Building

`gradlew build` (Java 21) makes `build/libs/Tailwind-fabric-1.21.11-<version>.jar`. The in-game test harness and the
benchmarks are not part of the public repository.

## Support

[![Support me on PayPal](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/compact/donate/paypal-singular_vector.svg)](https://paypal.me/ErikMuks)

Want to support Tailwind? You can send a tip via [PayPal](https://paypal.me/ErikMuks).

## Community

[![Chat with us on Discord](https://cdn.jsdelivr.net/npm/@intergrav/devins-badges@3/assets/compact/social/discord-plural_vector.svg)](https://discord.gg/tFHFnRKG2f)

Join the [Discord](https://discord.gg/tFHFnRKG2f) for support, update news and sneak peeks. Bug reports and ideas are
very welcome on the [issue tracker](https://github.com/ErikEdits/tailwind/issues) or on Discord.

## License

MIT, see [LICENSE](LICENSE).
