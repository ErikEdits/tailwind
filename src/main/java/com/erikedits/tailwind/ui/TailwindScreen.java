package com.erikedits.tailwind.ui;

import com.erikedits.tailwind.config.Config;
import com.erikedits.tailwind.stats.Stats;
import com.erikedits.tailwind.ui.ConfigModel.Section;
import com.erikedits.tailwind.ui.ConfigModel.Setting;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.controls.KeyBindsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import org.jspecify.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The Tailwind settings screen, built from the config by reflection: one page per section (sidebar), group
 * headings, one row per @Option (label, control, reset), a search over all pages, presets on the General page
 * and a live status page (FPS, A/B test, counters, other mods, keys).
 *
 * Changes take effect at once and are saved right away (sliders: shortly after the last move, and when the
 * screen closes). In a world the screen does not pause the game and does not blur it, so changes can be seen
 * live behind it.
 */
public final class TailwindScreen extends Screen {
    static final String STATUS = "@status";
    private static final int HEADER = 36;
    private static final int FOOTER = 30;
    private static final int MAX_ROW = 430;
    private static final int ROW_H = 24;
    private static final long SAVE_DELAY_MS = 400;

    private static String lastPage = "general";
    private static String lastSearch = "";

    private final @Nullable Screen parent;
    private String page;
    private String searchText = lastSearch;
    private EditBox search;
    private SideList side;
    private OptList list;
    private Widgets.Action masterButton;
    private Widgets.Action resetPageButton;
    private boolean dirty;
    private long dirtySince;
    private boolean rejoinPending;
    private Component status = Component.empty();
    private int statsCount = -1;
    private Presets.Preset activePreset;

    // layout
    private int left;
    private int blockW;
    private int sideW;
    private int top;
    private int bottom;
    private int listX;
    private int listW;
    private int searchW;

    public TailwindScreen(@Nullable Screen parent) {
        super(Texts.ui("tailwind.screen.title"));
        this.parent = parent;
        this.page = lastPage;
    }

    // ---- layout

    private void layout() {
        sideW = Math.max(96, Math.min(132, width / 5));
        blockW = Math.min(width - 12, sideW + 8 + MAX_ROW + 18);
        left = (width - blockW) / 2;
        top = HEADER;
        bottom = height - FOOTER;
        listX = left + sideW + 6;
        listW = blockW - sideW - 6;
        searchW = Math.max(80, Math.min(150, blockW / 3));
    }

    @Override
    protected void init() {
        layout();
        if (!pageExists(page)) {
            page = "general";
        }

        search = new EditBox(font, left + blockW - searchW, 9, searchW, 18, Texts.ui("tailwind.screen.search"));
        search.setHint(Texts.ui("tailwind.screen.search").withStyle(ChatFormatting.DARK_GRAY));
        search.setMaxLength(40);
        search.setValue(searchText);
        search.setResponder(this::onSearch);
        addRenderableWidget(search);

        side = new SideList();
        addRenderableWidget(side);
        list = new OptList();
        addRenderableWidget(list);
        fillList();

        int gap = 4;
        int bw = Math.min(110, (blockW - 3 * gap) / 4);
        int x = left + (blockW - (4 * bw + 3 * gap)) / 2;
        int y = height - FOOTER + 5;
        masterButton = new Widgets.Action(Component.empty(), bw, () -> {
            Config.get().general.enabled = !Config.get().general.enabled;
            Ui.save();
            refreshAll();
        }).text(() -> Component.literal("Tailwind: ").append(Texts.onOff(Config.enabled())));
        masterButton.setTooltip(Tooltip.create(Texts.ui("tailwind.screen.master.tooltip", keyName(Keys.TOGGLE))));
        resetPageButton = new Widgets.Action(Texts.ui("tailwind.screen.reset_page"), bw, this::resetPage);
        resetPageButton.setTooltip(Tooltip.create(Texts.ui("tailwind.screen.reset_page.tooltip")));
        Widgets.Action defaults = new Widgets.Action(Texts.ui("tailwind.screen.defaults"), bw, this::askDefaults);
        defaults.setTooltip(Tooltip.create(Texts.ui("tailwind.screen.defaults.tooltip")));
        Widgets.Action done = new Widgets.Action(CommonComponents.GUI_DONE, bw, this::onClose);
        Widgets.Action[] footer = {masterButton, resetPageButton, defaults, done};
        for (Widgets.Action b : footer) {
            b.setPosition(x, y);
            x += bw + gap;
            addRenderableWidget(b);
        }
        refreshAll();
    }

    private boolean pageExists(String p) {
        if (p.equals(STATUS)) {
            return true;
        }
        Section s = ConfigModel.section(p);
        return s != null && !s.isEmpty();
    }

    private List<String> pages() {
        List<String> out = new ArrayList<>();
        for (Section s : ConfigModel.sections()) {
            if (!s.isEmpty()) {
                out.add(s.key);
            }
        }
        out.add(STATUS);
        return out;
    }

    // ---- pages

    private void showPage(String p) {
        if (!searchText.isEmpty()) {
            search.setValue("");
        }
        page = p;
        lastPage = p;
        fillList();
        list.setScrollAmount(0);
        refreshAll();
    }

    private void onSearch(String text) {
        String t = text.trim();
        if (t.equals(searchText)) {
            return;
        }
        searchText = t;
        lastSearch = t;
        fillList();
        list.setScrollAmount(0);
    }

    private boolean searching() {
        return !searchText.isEmpty();
    }

    private void fillList() {
        list.clear();
        if (searching()) {
            fillSearch();
        } else if (page.equals(STATUS)) {
            fillStatus();
        } else {
            Section s = ConfigModel.section(page);
            if (s != null) {
                fillSection(s);
            }
        }
        statsCount = Stats.all().size();
    }

    private void fillSection(Section s) {
        String desc = "tailwind.section." + s.key + ".tooltip";
        if (Texts.has(desc)) {
            list.addText(Component.translatable(desc).withStyle(ChatFormatting.GRAY));
        }
        if (s.key.equals("general")) {
            list.addHeading(Texts.ui("tailwind.screen.presets"));
            List<Presets.Preset> presets = Presets.all();
            for (int i = 0; i < presets.size(); i += 4) {
                list.add(new PresetRow(presets.subList(i, Math.min(presets.size(), i + 4))), ROW_H);
            }
            list.addText(Texts.ui("tailwind.screen.presets.hint").withStyle(ChatFormatting.GRAY));
        }
        // a group starts at the first setting that names it and goes on until the next named group (@Option.group)
        String group = "";
        for (Setting o : s.settings) {
            String g = o.group();
            if (!g.isEmpty() && !g.equals(group)) {
                list.addHeading(Texts.group(g));
                group = g;
            }
            list.add(new OptionRow(o), ROW_H);
        }
    }

    private void fillSearch() {
        String q = searchText.toLowerCase(Locale.ROOT);
        int hits = 0;
        for (Section s : ConfigModel.sections()) {
            boolean headed = false;
            String sectionName = Texts.section(s.key).getString().toLowerCase(Locale.ROOT);
            for (Setting o : s.settings) {
                if (!matches(o, q, sectionName)) {
                    continue;
                }
                if (!headed) {
                    list.addHeading(Texts.section(s.key));
                    headed = true;
                }
                list.add(new OptionRow(o), ROW_H);
                hits++;
            }
        }
        if (hits == 0) {
            list.addText(Texts.ui("tailwind.screen.search.none", searchText).withStyle(ChatFormatting.GRAY));
        }
    }

    private static boolean matches(Setting o, String q, String sectionName) {
        if (o.name.toLowerCase(Locale.ROOT).contains(q) || sectionName.contains(q)
                || Texts.label(o).getString().toLowerCase(Locale.ROOT).contains(q)) {
            return true;
        }
        Component tip = Texts.tooltip(o);
        return tip != null && tip.getString().toLowerCase(Locale.ROOT).contains(q);
    }

    private void fillStatus() {
        list.addHeading(Texts.ui("tailwind.status.now"));
        list.addLive(() -> Component.empty()
                .append(Component.literal("● ").withStyle(Config.enabled() ? ChatFormatting.GREEN : ChatFormatting.RED))
                .append(Config.enabled() ? Texts.ui("tailwind.screen.status.on") : Texts.ui("tailwind.screen.status.off").withStyle(ChatFormatting.RED))
                .append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY))
                .append(presetText()));
        list.addLive(() -> Texts.ui("tailwind.status.fps", Stats.fps(), String.format(Locale.ROOT, "%.1f", Stats.frameMillis())));
        list.addLive(this::afkText);

        list.addHeading(Texts.ui("tailwind.status.ab"));
        list.addText(Texts.ui("tailwind.status.ab.hint", keyName(Keys.TOGGLE)).withStyle(ChatFormatting.GRAY));
        list.add(new ButtonRow(() -> {
            Component running = AbTest.autoStatus();
            if (running != null) {
                return running.copy().append(" " + Math.round(AbTest.autoProgress() * 100) + "%").withStyle(ChatFormatting.AQUA);
            }
            return AbTest.result();
        }, new Widgets.Action(Texts.ui("tailwind.status.ab.measure"), 90, () -> {
            if (!AbTest.startAuto()) {
                Ui.actionBar(Texts.ui("tailwind.ab.cannot").withStyle(ChatFormatting.RED));
            }
        }), () -> !AbTest.running() && Config.enabled() && minecraft.level != null), ROW_H);

        list.addHeading(Texts.ui("tailwind.status.counters"));
        List<Stats.Counter> counters = Stats.all();
        if (counters.isEmpty()) {
            list.addText(Texts.ui("tailwind.status.counters.none").withStyle(ChatFormatting.GRAY));
        } else {
            list.addText(Texts.ui("tailwind.status.counters.hint").withStyle(ChatFormatting.GRAY));
            for (Stats.Counter c : counters) {
                list.add(new StatRow(c), 12);
            }
        }

        list.addHeading(Texts.ui("tailwind.status.mods"));
        List<CompatNotes.Mod> mods = CompatNotes.installed();
        if (mods.isEmpty()) {
            list.addText(Texts.ui("tailwind.status.mods.none").withStyle(ChatFormatting.GRAY));
        }
        for (CompatNotes.Mod m : mods) {
            ModRow row = new ModRow(m);
            list.add(row, row.height());
        }
        if (CompatNotes.otherModCount() > 0) {
            list.addText(Texts.ui("tailwind.status.mods.count", CompatNotes.otherModCount()).withStyle(ChatFormatting.DARK_GRAY));
        }

        list.addHeading(Texts.ui("tailwind.status.keys"));
        list.add(new ButtonRow(() -> Texts.ui("tailwind.status.keys.line", keyName(Keys.TOGGLE), keyName(Keys.SETTINGS)),
                new Widgets.Action(Texts.ui("tailwind.status.keys.controls"), 90, () -> minecraft.setScreen(new KeyBindsScreen(this, minecraft.options))),
                () -> true), ROW_H);

        list.addHeading(Texts.ui("tailwind.status.file"));
        list.addText(Component.literal(Config.file().toAbsolutePath().toString()).withStyle(ChatFormatting.DARK_GRAY));
    }

    private Component presetText() {
        if (AfkBoost.active()) {
            return Texts.ui("tailwind.screen.status.afk", Ui.presetName(AfkBoost.activePreset())).withStyle(ChatFormatting.AQUA);
        }
        Presets.Preset p = activePreset;
        return Texts.ui("tailwind.screen.status.preset", p == null ? Texts.ui("tailwind.preset.custom") : Ui.presetName(p.name()));
    }

    private Component afkText() {
        var g = Config.get().general;
        if (!g.afkBoost) {
            return Texts.ui("tailwind.status.afk.off").withStyle(ChatFormatting.GRAY);
        }
        if (AfkBoost.active()) {
            return Texts.ui("tailwind.status.afk.active", Ui.presetName(AfkBoost.activePreset()));
        }
        return Texts.ui("tailwind.status.afk.waiting", g.afkMinutes, Ui.presetName(g.afkPreset.name().toLowerCase(Locale.ROOT)));
    }

    static Component keyName(net.minecraft.client.KeyMapping k) {
        return k.isUnbound() ? Texts.ui("tailwind.status.keys.unbound") : k.getTranslatedKeyMessage();
    }

    // ---- changes

    private void changed(Setting s) {
        if (s.option.rejoin() && minecraft.level != null) {
            rejoinPending = true;
        }
        if (s.kind == Setting.Kind.INT || s.kind == Setting.Kind.LONG || s.kind == Setting.Kind.FLOAT || s.kind == Setting.Kind.DOUBLE
                || s.kind == Setting.Kind.NUMBER_FREE) {
            if (!dirty) {
                dirtySince = System.currentTimeMillis();
            }
            dirty = true;
            Ui.applyWithoutSaving(); // live while dragging; the file is written shortly after
        } else {
            save();
        }
        refreshAll();
    }

    private void save() {
        dirty = false;
        Ui.save();
    }

    private void saveIfDirty() {
        if (dirty) {
            save();
        }
    }

    private void resetPage() {
        Section s = searching() ? null : ConfigModel.section(page);
        if (s == null) {
            return;
        }
        s.resetToDefaults();
        save();
        refreshAll();
    }

    private void askDefaults() {
        minecraft.setScreen(new ConfirmScreen(yes -> {
            if (yes) {
                AbTest.cancelAuto(null);
                AfkBoost.end(false);
                Config.resetToDefaults();
                for (Section s : ConfigModel.sections()) {
                    if (!s.persistent()) {
                        s.resetToDefaults();
                    }
                }
                dirty = false;
            }
            minecraft.setScreen(this);
        }, Texts.ui("tailwind.screen.defaults.title"), Texts.ui("tailwind.screen.defaults.question")));
    }

    /** Re-reads every value shown (after presets, resets, the master switch ...). */
    private void refreshAll() {
        activePreset = Presets.active();
        if (list != null) {
            for (Row r : list.children()) {
                r.refresh();
            }
        }
        if (masterButton != null) {
            masterButton.refresh();
        }
        if (resetPageButton != null) {
            Section s = searching() ? null : ConfigModel.section(page);
            resetPageButton.active = s != null && !s.isDefault();
        }
        status = buildStatus();
    }

    private Component buildStatus() {
        boolean on = Config.enabled();
        MutableComponent c = Component.empty();
        c.append(Component.literal("● ").withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED));
        c.append(on ? Texts.ui("tailwind.screen.header.on").withStyle(ChatFormatting.WHITE) : Texts.ui("tailwind.screen.header.off").withStyle(ChatFormatting.RED));
        c.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
        c.append(Texts.ui("tailwind.screen.status.fps", Stats.fps()).withStyle(ChatFormatting.WHITE));
        c.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
        c.append(presetText().copy().withStyle(ChatFormatting.GRAY));
        if (rejoinPending) {
            c.append(Component.literal(" · ").withStyle(ChatFormatting.DARK_GRAY));
            c.append(Texts.ui("tailwind.screen.rejoin.short").withStyle(ChatFormatting.GOLD));
        }
        return c;
    }

    @Override
    public void tick() {
        if (dirty && System.currentTimeMillis() - dirtySince > SAVE_DELAY_MS && !minecraft.mouseHandler.isLeftPressed()) {
            save();
        }
        if (page.equals(STATUS) && !searching() && Stats.all().size() != statsCount) {
            double scroll = list.scrollAmount();
            fillList();
            list.setScrollAmount(scroll);
        }
        refreshAll();
    }

    @Override
    public void onClose() {
        saveIfDirty();
        minecraft.setScreen(parent);
    }

    @Override
    public void removed() {
        saveIfDirty();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        if (e.key() == GLFW.GLFW_KEY_F && e.hasControlDown()) {
            setFocused(search);
            return true;
        }
        return super.keyPressed(e);
    }

    // ---- drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float delta) {
        if (minecraft.level == null) {
            super.renderBackground(g, mouseX, mouseY, delta);
            return;
        }
        // no blur: the farm behind stays visible, so changes can be watched live
        g.fillGradient(0, 0, width, height, 0x90101010, 0xA0101010);
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        int x = left + 2;
        MutableComponent title = Component.literal("Tailwind").withStyle(ChatFormatting.BOLD);
        g.drawString(font, title, x, 8, 0xFFFFFFFF, true);
        g.drawString(font, version(), x + font.width(title) + 4, 8, 0xFF909090, true);
        int statusW = blockW - searchW - 10;
        drawClipped(g, status, x, 21, statusW, 0xFFFFFFFF);
    }

    private static String version;

    private static String version() {
        if (version == null) {
            version = net.fabricmc.loader.api.FabricLoader.getInstance().getModContainer("tailwind")
                    .map(m -> m.getMetadata().getVersion().getFriendlyString()).orElse("");
        }
        return version;
    }

    private void drawClipped(GuiGraphics g, Component text, int x, int y, int maxW, int color) {
        if (font.width(text) <= maxW) {
            g.drawString(font, text, x, y, color, true);
            return;
        }
        int dots = font.width("…");
        FormattedText cut = font.substrByWidth(text, Math.max(0, maxW - dots));
        FormattedCharSequence seq = Language.getInstance().getVisualOrder(cut);
        g.drawString(font, seq, x, y, color, true);
        g.drawString(font, "…", x + font.width(seq), y, 0xFFA0A0A0, true);
    }

    private static ItemStack icon(String page) {
        return new ItemStack(switch (page) {
            case "general" -> Items.COMPARATOR;
            case "entities" -> Items.ZOMBIE_HEAD;
            case "detail" -> Items.NAME_TAG;
            case "items" -> Items.ITEM_FRAME;
            case "redstone" -> Items.REDSTONE;
            case "blockEntities" -> Items.CHEST;
            case "particles" -> Items.BLAZE_POWDER;
            case "baked" -> Items.SHULKER_BOX;
            case "clientWork" -> Items.CLOCK;
            case STATUS -> Items.SPYGLASS;
            default -> Items.PAPER;
        });
    }

    private Component pageName(String p) {
        return p.equals(STATUS) ? Texts.ui("tailwind.screen.status") : Texts.section(p);
    }

    // ==== sidebar

    private final class SideList extends ContainerObjectSelectionList<SideList.Item> {
        SideList() {
            super(TailwindScreen.this.minecraft, sideW, bottom - top, top, 22);
            updateSizeAndPosition(sideW, bottom - top - 4, left, top + 2);
            centerListVertically = false;
            for (String p : pages()) {
                addEntry(new Item(p));
            }
        }

        @Override
        public int getRowWidth() {
            return sideW - (scrollbarVisible() ? 10 : 0);
        }

        @Override
        public int getRowLeft() {
            return getX();
        }

        @Override
        protected int scrollBarX() {
            return getRight() - 6;
        }

        @Override
        protected void renderListBackground(GuiGraphics g) {
        }

        @Override
        protected void renderListSeparators(GuiGraphics g) {
        }

        final class Item extends ContainerObjectSelectionList.Entry<Item> {
            private final Widgets.PageButton button;

            Item(String p) {
                button = new Widgets.PageButton(pageName(p), icon(p), sideW, 20,
                        () -> !searching() && page.equals(p), () -> showPage(p));
            }

            @Override
            public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
                button.setWidth(getRowWidth());
                button.setPosition(getX(), getY());
                button.render(g, mouseX, mouseY, delta);
            }

            @Override
            public List<? extends GuiEventListener> children() {
                return List.of(button);
            }

            @Override
            public List<? extends NarratableEntry> narratables() {
                return List.of(button);
            }
        }
    }

    // ==== option list

    private final class OptList extends ContainerObjectSelectionList<Row> {
        OptList() {
            super(TailwindScreen.this.minecraft, listW, bottom - top, top, ROW_H);
            updateSizeAndPosition(listW, bottom - top, listX, top);
            centerListVertically = false;
        }

        int rowWidth() {
            return listW - 18;
        }

        @Override
        public int getRowWidth() {
            return rowWidth();
        }

        @Override
        protected int scrollBarX() {
            return getRight() - 6;
        }

        void clear() {
            clearEntries();
        }

        void add(Row r, int height) {
            addEntry(r, height);
        }

        void addHeading(Component text) {
            boolean first = children().isEmpty();
            addEntry(new HeadingRow(text, first), first ? 16 : 22);
        }

        void addText(Component text) {
            TextRow r = new TextRow(text, rowWidth() - 4);
            addEntry(r, r.height());
        }

        void addLive(Supplier<Component> text) {
            addEntry(new LiveRow(text), 12);
        }

        void scrollToRowForTest(Row r) {
            centerScrollOn(r);
        }
    }

    // ==== rows

    abstract static class Row extends ContainerObjectSelectionList.Entry<Row> {
        void refresh() {
        }

        @Override
        public List<? extends NarratableEntry> narratables() {
            List<NarratableEntry> out = new ArrayList<>();
            for (GuiEventListener l : children()) {
                if (l instanceof NarratableEntry n) {
                    out.add(n);
                }
            }
            return out;
        }
    }

    private final class HeadingRow extends Row {
        private final Component text;
        private final boolean first;

        HeadingRow(Component text, boolean first) {
            this.text = text.copy().withStyle(ChatFormatting.BOLD);
            this.first = first;
        }

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            int y = getY() + getHeight() - 12;
            int x = getContentX();
            g.drawString(font, text, x, y, 0xFFFFD25A, true);
            int lx = x + font.width(text) + 6;
            int right = getContentRight();
            if (lx < right) {
                g.fill(lx, y + 4, right, y + 5, 0x50FFD25A);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }
    }

    private final class TextRow extends Row {
        private final List<FormattedCharSequence> lines;

        TextRow(Component text, int width) {
            this.lines = font.split(text, Math.max(40, width));
        }

        int height() {
            return lines.size() * 10 + 3;
        }

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            int y = getY() + 1;
            for (FormattedCharSequence l : lines) {
                g.drawString(font, l, getContentX(), y, 0xFFFFFFFF, false);
                y += 10;
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }
    }

    /** One line of text that follows the game state (refreshed every tick). */
    private final class LiveRow extends Row {
        private final Supplier<Component> text;
        private Component shown = Component.empty();

        LiveRow(Supplier<Component> text) {
            this.text = text;
            refresh();
        }

        @Override
        void refresh() {
            shown = text.get();
        }

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            drawClipped(g, shown, getContentX(), getY() + 2, getContentWidth(), 0xFFFFFFFF);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }
    }

    /** One setting: label, control, reset button; tooltip with the explanation and the default. */
    final class OptionRow extends Row {
        final Setting setting;
        final AbstractWidget control;
        final Widgets.Reset reset;
        private List<FormattedCharSequence> tooltip;
        private Language tooltipLang;
        private Object tooltipValue;

        OptionRow(Setting setting) {
            this.setting = setting;
            int w = Math.max(90, Math.min(150, (int) (list.rowWidth() * 0.42)));
            this.control = Widgets.control(setting, w, TailwindScreen.this::changed);
            this.reset = new Widgets.Reset(setting, TailwindScreen.this::changed);
        }

        @Override
        void refresh() {
            Widgets.sync(control);
            reset.sync();
        }

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            int y = getContentY();
            int right = getContentRight();
            reset.setPosition(right - reset.getWidth(), y);
            control.setPosition(reset.getX() - 3 - control.getWidth(), y);
            reset.render(g, mouseX, mouseY, delta);
            control.render(g, mouseX, mouseY, delta);

            boolean modified = !setting.isDefault();
            if (modified) {
                g.fill(getX(), y + 2, getX() + 2, y + 18, 0xFFFFD25A);
            }
            int lx = getContentX() + 3;
            int labelW = control.getX() - 6 - lx;
            MutableComponent label = Texts.label(setting);
            if (setting.option.rejoin()) {
                label = label.copy().append(Component.literal(" *").withStyle(ChatFormatting.GOLD));
            }
            drawClipped(g, label, lx, y + 6, labelW, modified ? 0xFFFFFFFF : 0xFFD8D8D8);

            boolean overLabel = mouseX >= getX() && mouseX < control.getX() && mouseY >= getY() && mouseY < getY() + getHeight();
            if ((overLabel || control.isHovered()) && list.isMouseOver(mouseX, mouseY)) {
                g.setTooltipForNextFrame(font, tooltip(), mouseX, mouseY);
            }
        }

        private List<FormattedCharSequence> tooltip() {
            Object v = setting.get();
            if (tooltip == null || tooltipLang != Language.getInstance() || !ConfigModel.Setting.valueEquals(v, tooltipValue)) {
                tooltipLang = Language.getInstance();
                tooltipValue = v;
                List<FormattedCharSequence> out = new ArrayList<>();
                out.addAll(font.split(Texts.label(setting).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD), 220));
                Component tip = Texts.tooltip(setting);
                if (tip != null) {
                    out.addAll(font.split(tip.copy().withStyle(ChatFormatting.GRAY), 220));
                }
                if (v instanceof Enum<?> e) {
                    Component et = Texts.enumTooltip(setting, e);
                    if (et != null) {
                        out.addAll(font.split(Component.empty().append(Texts.enumValue(setting, e).withStyle(ChatFormatting.AQUA))
                                .append(": ").append(et.copy().withStyle(ChatFormatting.GRAY)), 220));
                    }
                }
                out.addAll(font.split(Texts.ui("tailwind.screen.default", Texts.value(setting, setting.defaultValue())).withStyle(ChatFormatting.DARK_GRAY), 220));
                if (setting.option.rejoin()) {
                    out.addAll(font.split(Texts.ui("tailwind.screen.rejoin.tooltip").withStyle(ChatFormatting.GOLD), 220));
                }
                tooltip = out;
            }
            return tooltip;
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(control, reset);
        }
    }

    /** Up to four preset buttons; the active preset is marked. */
    private final class PresetRow extends Row {
        private final List<Widgets.Action> buttons = new ArrayList<>();
        private final List<Presets.Preset> presets;

        PresetRow(List<Presets.Preset> presets) {
            this.presets = presets;
            for (Presets.Preset p : presets) {
                Widgets.Action b = new Widgets.Action(Ui.presetName(p.name()), 60, () -> {
                    AfkBoost.end(false);
                    Presets.apply(p.name());
                    save();
                    refreshAll();
                    Ui.actionBar(Texts.ui("tailwind.screen.preset_applied", Ui.presetName(p.name())));
                });
                b.text(() -> isActive(p)
                        ? Component.literal("✔ ").withStyle(ChatFormatting.GREEN).append(Ui.presetName(p.name()).withStyle(ChatFormatting.WHITE))
                        : Ui.presetName(p.name()));
                b.highlighted(() -> isActive(p));
                String tipKey = "tailwind.preset." + p.name() + ".tooltip";
                MutableComponent tip = Ui.presetName(p.name()).withStyle(ChatFormatting.BOLD);
                if (Texts.has(tipKey)) {
                    tip.append("\n").append(Component.translatable(tipKey).withStyle(ChatFormatting.GRAY));
                }
                b.setTooltip(Tooltip.create(tip));
                buttons.add(b);
            }
        }

        private boolean isActive(Presets.Preset p) {
            return activePreset == p;
        }

        @Override
        void refresh() {
            for (Widgets.Action b : buttons) {
                b.refresh();
            }
        }

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            int n = Math.max(1, buttons.size());
            int gap = 4;
            int w = (getContentWidth() - gap * 3) / 4;
            int total = n * w + (n - 1) * gap;
            int x = getContentX() + (getContentWidth() - total) / 2;
            for (Widgets.Action b : buttons) {
                b.setWidth(w);
                b.setPosition(x, getContentY());
                b.render(g, mouseX, mouseY, delta);
                x += w + gap;
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return buttons;
        }
    }

    /** Live text on the left, a button on the right. */
    private final class ButtonRow extends Row {
        private final Supplier<Component> text;
        private final Widgets.Action button;
        private final java.util.function.BooleanSupplier enabled;
        private Component shown = Component.empty();

        ButtonRow(Supplier<Component> text, Widgets.Action button, java.util.function.BooleanSupplier enabled) {
            this.text = text;
            this.button = button;
            this.enabled = enabled;
            refresh();
        }

        @Override
        void refresh() {
            shown = text.get();
            button.active = enabled.getAsBoolean();
        }

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            button.setPosition(getContentRight() - button.getWidth(), getContentY());
            button.render(g, mouseX, mouseY, delta);
            drawClipped(g, shown, getContentX(), getContentY() + 6, button.getX() - 6 - getContentX(), 0xFFFFFFFF);
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of(button);
        }
    }

    /** One counter: label and value per second (gauges: current value). */
    private final class StatRow extends Row {
        private final Stats.Counter counter;
        private final Component label;
        private String value = "";
        private boolean zero;

        StatRow(Stats.Counter counter) {
            this.counter = counter;
            this.label = Texts.tr("tailwind.stat." + counter.id, counter.id);
            refresh();
        }

        @Override
        void refresh() {
            long v = counter.gauge ? counter.lastFrame() : counter.perSecond();
            zero = v == 0;
            value = counter.gauge ? Texts.compact(v) : Texts.compact(v) + Texts.get("tailwind.debug.per_second", "/s");
        }

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            int color = zero ? 0xFF808080 : 0xFFFFFFFF;
            int vw = font.width(value);
            drawClipped(g, label, getContentX() + 3, getY() + 2, getContentWidth() - vw - 12, color);
            g.drawString(font, value, getContentRight() - vw, getY() + 2, zero ? 0xFF808080 : 0xFF7CFC7C, true);
            if (hovered && list.isMouseOver(mouseX, mouseY)) {
                g.setTooltipForNextFrame(font, Component.literal(counter.id).withStyle(ChatFormatting.GRAY), mouseX, mouseY);
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }
    }

    /** One installed mod: name, how Tailwind works with it, and where Tailwind steps aside. */
    private final class ModRow extends Row {
        private final List<FormattedCharSequence> lines = new ArrayList<>();

        ModRow(CompatNotes.Mod mod) {
            int w = list.rowWidth() - 10;
            MutableComponent name = Component.literal(mod.name()).withStyle(ChatFormatting.WHITE, ChatFormatting.BOLD);
            if (mod.steppedAside()) {
                name.append(Component.literal("  ").append(Texts.ui("tailwind.status.mods.steps_aside")).withStyle(ChatFormatting.GOLD));
            }
            lines.addAll(font.split(name, w));
            lines.addAll(font.split(CompatNotes.generalNote(mod.id()).copy().withStyle(ChatFormatting.GRAY), w - 6));
            for (Component c : CompatNotes.stepAsideNotes(mod.id())) {
                lines.addAll(font.split(Component.literal("→ ").append(c).withStyle(ChatFormatting.GOLD), w - 6));
            }
        }

        int height() {
            return lines.size() * 10 + 5;
        }

        @Override
        public void renderContent(GuiGraphics g, int mouseX, int mouseY, boolean hovered, float delta) {
            int y = getY() + 2;
            boolean firstLine = true;
            for (FormattedCharSequence l : lines) {
                g.drawString(font, l, getContentX() + (firstLine ? 3 : 9), y, 0xFFFFFFFF, true);
                firstLine = false;
                y += 10;
            }
        }

        @Override
        public List<? extends GuiEventListener> children() {
            return List.of();
        }
    }

    // ---- test access (the in-game UI test drives the screen through these)

    public List<String> pagesForTest() {
        return pages();
    }

    public String pageForTest() {
        return page;
    }

    public void showPageForTest(String p) {
        showPage(p);
    }

    public void setSearchForTest(String text) {
        search.setValue(text);
    }

    /** Paths ("section.field") of the setting rows now in the list. */
    public List<String> optionPathsForTest() {
        List<String> out = new ArrayList<>();
        for (Row r : list.children()) {
            if (r instanceof OptionRow o) {
                out.add(o.setting.path);
            }
        }
        return out;
    }

    private OptionRow rowForTest(String path) {
        for (Row r : list.children()) {
            if (r instanceof OptionRow o && o.setting.path.equals(path)) {
                return o;
            }
        }
        return null;
    }

    /** The control of a setting row (positioned on screen after the next frame once scrolled into view). */
    public @Nullable AbstractWidget controlForTest(String path) {
        OptionRow r = rowForTest(path);
        return r == null ? null : r.control;
    }

    public @Nullable AbstractWidget resetForTest(String path) {
        OptionRow r = rowForTest(path);
        return r == null ? null : r.reset;
    }

    public void scrollToForTest(String path) {
        OptionRow r = rowForTest(path);
        if (r != null) {
            list.scrollToRowForTest(r);
        }
    }

    public void scrollForTest(double amount) {
        list.setScrollAmount(amount);
    }

    public double maxScrollForTest() {
        return list.maxScrollAmount();
    }

    public boolean dirtyForTest() {
        return dirty;
    }
}
