# Baked block entities

Chests, shulker boxes, beds and sign boards are normally drawn one by one every frame by their block entity
renderer. This area bakes them into the chunk mesh instead (like terrain), so a storage hall or a villager
breeder costs almost nothing per frame. Nothing about the game changes: no packets, no block states, no
server interaction; turning it off re-meshes and everything is drawn the vanilla way again.

## What is baked

| Kind | Blocks | Renderer afterwards |
|------|--------|---------------------|
| Chests | chest, trapped chest, ender chest, all copper chests (every oxidation, waxed), Christmas textures when vanilla uses them, single and double | removed while closed; back while the lid moves |
| Shulker boxes | all 16 colours + uncoloured, all 6 facings | removed while closed; back while the lid moves |
| Beds | 16 colours, head and foot, 4 facings | removed |
| Sign boards | standing, wall, hanging (ceiling, ceiling middle, wall) of every wood | still draws the text only |

Bells, decorated pots and banners are not baked: bells already have a block model for the frame and a moving
bell body, pots have per-block sherd textures, banners wave every frame.

## How

* **Models** (`BakedModels`, `BakedGeometry`): built from the vanilla `LayerDefinition`s with the renderer's own
  pose (`ModelPart.visit`), one `BlockStateModel` per block state. Faces flush with the block side go into the
  cull lists. Faces that are fully transparent in the texture are dropped (double chest inner sides, bed
  joints, hidden shulker rims); faces with holes are split into opaque rectangles (cutout textures only).
* **Textures** (`BakedSprites`, mixins on `SpriteSourceList`/`SpriteLoader`/`AtlasManager`): the entity
  textures are added to the block atlas under `tailwind:baked/...`, so resource packs that change chest, bed,
  shulker or sign textures keep working. Sprites whose size would break the atlas mip levels are dropped (that
  kind stays a block entity).
* **Shading** (`BakedTint`): entity lighting (two directional lights) is not terrain shading. With
  *Match entity shading* on, quads have shade off and a per-face tint with the entity light factor (nether
  lights in the nether). With shaders (Iris) the normally shaded variant is used.
* **Lighting** (`BakedLight`): flat, without ambient occlusion, and with the light the renderer uses: the light
  at the block for every side (the mesher would light boundary sides, and all sides of a full-cube shulker box,
  from the block in front), for double chests and beds the brighter of both halves. Hooks:
  `ModelBlockRendererMixin` (vanilla), `compat_sodium.AbstractBlockRenderContextMixin`, Indigo's `flatLight`.
* **Back sides**: signs and shulker boxes are drawn without back-face culling by vanilla; planes that are
  textured on one side only (hanging sign chains) get a reversed copy, so they show from both sides.
* **Chunk building** (`BakeDecision`): vanilla `SectionCompiler` (`no_sodium.SectionCompilerMixin`): the block
  entity is left out of the section's render list and the next `getBlockModel` for the same state returns the
  baked model. Fabric API's Indigo takes the model in `TerrainRenderContext.bufferModel`
  (`compat_fabric_renderer_indigo`). Sodium (`compat_sodium.ChunkBuilderMeshingTaskMixin` + Sodium's
  `BlockEntityRenderHandler` predicate): the model is swapped by position + block entity, the predicate drops
  the block entity. Mesh and block entity list are swapped together, so there is never a frame with both or
  neither.
* **Lids** (`Lids`, `BakedMark`): chest/ender chest/shulker `triggerEvent(1, n)` marks the block entity dynamic
  and re-meshes its section (and the other double chest half) with `playerChanged`, so the renderer draws the
  animation. When the lid has been closed for 10 ticks the section is re-meshed baked again. Right-clicking a
  container pre-warms it so the opening frame is never late. Only within *Animation distance* (capped by the
  block entity distance of the blockentities area); further away lids stay baked closed.
* **Breaking cracks**: `BlockRenderDispatcherMixin` gives `renderBreakingTexture` the baked model.

## Settings (`BakedSettings`, group `baked`)

`enabled`, `chests`, `shulkerBoxes`, `beds`, `signs` (all on), `animationDistance` (64), `matchEntityShading`
(on), `respectCustomPacks` (on: with ETF/EMF, a kind whose textures or models the pack customises is left to
the renderer, see `PackCheck`). Every change re-meshes the loaded sections that contain such blocks.

## Stats

`baked.baked` (baked positions loaded), `baked.dynamic` (lids currently drawn by the renderer),
`baked.rebuilds` (section rebuilds caused this frame), `baked.meshed` (baked models meshed this frame).

## Testing

`python -I tools/run_client.py --mode baked [--with sodium|fabric-api]` (`testing/.../BakedTest.java`,
property `parts=visual,lids,perf,signs`): vanilla/baked screenshot pairs of a gallery of every kind and
facing, lid animation shots, player open/close, a 2400 chest + 200 shulker + 100 bed hall (FPS off vs on,
interleaved) and a 600 sign wall.
