package com.erikedits.tailwind.mixin.ui;

import com.erikedits.tailwind.ui.FarmDebugEntry;
import net.minecraft.client.gui.components.debug.DebugScreenEntryList;
import net.minecraft.client.gui.components.debug.DebugScreenEntryStatus;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Map;

/**
 * The Tailwind F3 entry is shown with the F3 overlay unless the user picked something else for it in F3+F6
 * (vanilla's profiles only list vanilla entries, so a new entry would otherwise start as "never").
 */
@Mixin(DebugScreenEntryList.class)
public abstract class DebugScreenEntryListMixin {
    @Shadow
    private Map<Identifier, DebugScreenEntryStatus> allStatuses;

    @Inject(method = "rebuildCurrentList", at = @At("HEAD"))
    private void tailwind$defaultStatus(CallbackInfo ci) {
        if (this.allStatuses != null && !this.allStatuses.containsKey(FarmDebugEntry.ID)) {
            try {
                this.allStatuses.put(FarmDebugEntry.ID, DebugScreenEntryStatus.IN_OVERLAY);
            } catch (UnsupportedOperationException ignored) {
                // an immutable map from another mod: leave it alone
            }
        }
    }
}
