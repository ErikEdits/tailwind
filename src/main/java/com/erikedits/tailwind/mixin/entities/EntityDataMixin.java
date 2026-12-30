package com.erikedits.tailwind.mixin.entities;

import com.erikedits.tailwind.entities.EntityData;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Fields of the entities area on every entity (see EntityData). */
@Mixin(Entity.class)
public abstract class EntityDataMixin implements EntityData {
    @Unique
    private byte tailwind$kind;
    @Unique
    private int tailwind$typeId;
    @Unique
    private long tailwind$crowdRound;
    @Unique
    private long tailwind$cell;
    @Unique
    private int tailwind$cellGen;
    @Unique
    private int tailwind$occEpoch;
    @Unique
    private long tailwind$occFrame;
    @Unique
    private boolean tailwind$occVisible;
    @Unique
    private int tailwind$lightTicks;
    @Unique
    private long tailwind$drawnFrame;
    @Unique
    private boolean tailwind$itemLit;

    @Override
    public byte tailwind$kind() {
        return tailwind$kind;
    }

    @Override
    public void tailwind$setKind(byte kind) {
        tailwind$kind = kind;
    }

    @Override
    public int tailwind$typeId() {
        return tailwind$typeId;
    }

    @Override
    public void tailwind$setTypeId(int id) {
        tailwind$typeId = id;
    }

    @Override
    public long tailwind$crowdRound() {
        return tailwind$crowdRound;
    }

    @Override
    public void tailwind$setCrowdRound(long round) {
        tailwind$crowdRound = round;
    }

    @Override
    public long tailwind$cell() {
        return tailwind$cell;
    }

    @Override
    public int tailwind$cellGen() {
        return tailwind$cellGen;
    }

    @Override
    public void tailwind$setCell(long cell, int gen) {
        tailwind$cell = cell;
        tailwind$cellGen = gen;
    }

    @Override
    public int tailwind$occEpoch() {
        return tailwind$occEpoch;
    }

    @Override
    public long tailwind$occFrame() {
        return tailwind$occFrame;
    }

    @Override
    public boolean tailwind$occVisible() {
        return tailwind$occVisible;
    }

    @Override
    public void tailwind$setOcc(int epoch, long frame, boolean visible) {
        tailwind$occEpoch = epoch;
        tailwind$occFrame = frame;
        tailwind$occVisible = visible;
    }

    @Override
    public int tailwind$lightTicks() {
        return tailwind$lightTicks;
    }

    @Override
    public void tailwind$setLightTicks(int ticks) {
        tailwind$lightTicks = ticks;
    }

    @Override
    public long tailwind$drawnFrame() {
        return tailwind$drawnFrame;
    }

    @Override
    public void tailwind$setDrawnFrame(long frame) {
        tailwind$drawnFrame = frame;
    }

    @Override
    public boolean tailwind$itemLit() {
        return tailwind$itemLit;
    }

    @Override
    public void tailwind$setItemLit(boolean lit) {
        tailwind$itemLit = lit;
    }
}
