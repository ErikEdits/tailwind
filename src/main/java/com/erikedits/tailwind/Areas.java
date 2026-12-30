package com.erikedits.tailwind;

/** Calls the start-up code of every area; each area owns its own init class. */
final class Areas {
    private Areas() {
    }

    static void init() {
        com.erikedits.tailwind.entities.Entities.init();
        com.erikedits.tailwind.detail.Detail.init();
        com.erikedits.tailwind.items.Items.init();
        com.erikedits.tailwind.redstone.Redstone.init();
        com.erikedits.tailwind.blockentities.BlockEntities.init();
        com.erikedits.tailwind.particles.Particles.init();
        com.erikedits.tailwind.baked.Baked.init();
        com.erikedits.tailwind.clientwork.ClientWork.init();
        com.erikedits.tailwind.ui.Ui.init();
    }
}
