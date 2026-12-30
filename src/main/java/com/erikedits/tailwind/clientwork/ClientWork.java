package com.erikedits.tailwind.clientwork;

/** Start-up of the "clientwork" area. Called once from Tailwind on client start. */
public final class ClientWork {
    private ClientWork() {
    }

    public static void init() {
        // the client entrypoint runs on the render thread
        Probe.setRenderThread(Thread.currentThread());
        Sounds.init();
        Ticking.init();
        ItemTicks.init();
    }
}
