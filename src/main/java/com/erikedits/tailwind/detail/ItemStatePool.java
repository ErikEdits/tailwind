package com.erikedits.tailwind.detail;

import com.erikedits.tailwind.stats.Stats;
import com.mojang.blaze3d.systems.RenderSystem;
import java.util.ArrayList;
import net.minecraft.client.renderer.item.ItemStackRenderState;

/**
 * Recycles the item parts of entity render states.
 *
 * Since 1.21.9 every entity gets a brand-new render state in every frame, and each state makes new item states
 * for its head, hands or item (1 to 3 per mob). With Fabric API's renderer every item state also carries a
 * quad buffer of about a kilobyte, so a farm with 1000 mobs throws away several megabytes per frame, which
 * shows up as garbage-collector stutters. Item states are built to be reused (clear() resets them completely,
 * and vanilla clears or refills them during extract anyway), so the ones made while the world's entities are
 * extracted are lent out for one frame and taken back, cleared, when the frame is done. States made anywhere
 * else (inventory previews, screens) are never pooled.
 */
public final class ItemStatePool {
    static final Stats.Counter REUSED = Stats.counter("detail.item_states_reused");
    private static final int MAX_FREE = 16384;

    /** True while LevelRenderer extracts the visible entities (set by LevelRendererMixin). */
    public static boolean inLevelExtract;

    // render thread only
    private static final ArrayList<ItemStackRenderState> FREE = new ArrayList<>();
    private static final ArrayList<ItemStackRenderState> LENT = new ArrayList<>();

    private ItemStatePool() {
    }

    /** True = take the item state of a new render state from the pool. */
    public static boolean active() {
        return DetailState.itemStatePool && inLevelExtract && RenderSystem.isOnRenderThread();
    }

    /** A cleared item state from the pool, or null when it is empty. */
    public static ItemStackRenderState poll() {
        int n = FREE.size();
        if (n == 0) {
            return null;
        }
        REUSED.inc();
        return FREE.remove(n - 1);
    }

    /** Remembers a state handed out this frame (pooled or new) so it comes back at the end of the frame. */
    public static void lend(ItemStackRenderState state) {
        LENT.add(state);
    }

    /** After the frame is drawn: nothing references this frame's render states any more. */
    static void endFrame() {
        ArrayList<ItemStackRenderState> lent = LENT;
        for (int i = 0, n = lent.size(); i < n; i++) {
            ItemStackRenderState s = lent.get(i);
            if (FREE.size() < MAX_FREE) {
                s.clear();
                FREE.add(s);
            }
        }
        lent.clear();
    }
}
