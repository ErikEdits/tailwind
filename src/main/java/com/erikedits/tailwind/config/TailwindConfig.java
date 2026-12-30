package com.erikedits.tailwind.config;

/**
 * All settings, one public field per section. The field name is the section key in config/tailwind.json and
 * in the lang keys (tailwind.option.&lt;section&gt;.&lt;field&gt;). The screen shows the sections in this order.
 */
public final class TailwindConfig {
    public GeneralSettings general = new GeneralSettings();
    public EntitySettings entities = new EntitySettings();
    public DetailSettings detail = new DetailSettings();
    public ItemSettings items = new ItemSettings();
    public RedstoneSettings redstone = new RedstoneSettings();
    public BlockEntitySettings blockEntities = new BlockEntitySettings();
    public ParticleSettings particles = new ParticleSettings();
    public BakedSettings baked = new BakedSettings();
    public ClientWorkSettings clientWork = new ClientWorkSettings();
}
