package com.erikedits.tailwind.particles;

/** Added to every Particle by ParticleMixin: its Tailwind kind and its position. */
public interface ParticleData {
    int tailwind$kind();

    void tailwind$setKind(int kind);

    double tailwind$x();

    double tailwind$y();

    double tailwind$z();
}
