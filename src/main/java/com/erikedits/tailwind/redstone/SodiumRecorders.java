package com.erikedits.tailwind.redstone;

/**
 * Makes the Sodium recorder. Kept in its own class: the JVM only loads SodiumMovingBlockRecorder (and with it Sodium's
 * VertexBufferWriter) when this class is used, which happens only when Sodium is installed.
 */
final class SodiumRecorders {
    private SodiumRecorders() {
    }

    static MovingBlockRecorder create() {
        return new SodiumMovingBlockRecorder();
    }
}
