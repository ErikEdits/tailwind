package com.erikedits.tailwind.mixin.particles;

import com.erikedits.tailwind.particles.ParticleKind;
import net.minecraft.core.particles.ParticleType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

/** Keeps the Tailwind kind of a particle type (see ParticleKind). */
@Mixin(ParticleType.class)
public abstract class ParticleTypeMixin implements ParticleKind.TypeHolder {
    @Unique
    private int tailwind$kind = -1;

    @Override
    public int tailwind$kind() {
        return tailwind$kind;
    }

    @Override
    public void tailwind$setKind(int kind) {
        tailwind$kind = kind;
    }
}
