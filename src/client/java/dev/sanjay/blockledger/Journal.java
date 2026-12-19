package dev.sanjay.blockledger;

import dev.sanjay.blockledger.model.Counters;
import dev.sanjay.blockledger.model.CollectionFilter;
import dev.sanjay.blockledger.model.Mission;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import static dev.sanjay.blockledger.StatCatalog.key;
import static dev.sanjay.blockledger.StatCatalog.stack;

final class Journal extends Screen {
    private static final int INK = 0xFFF6F1DF, MUTED = 0xFFB5C0CA, SPRUCE = 0xFF0E1116;
    private static final int PAPER = 0xFF252B34, COPPER = 0xFFD88A55, EMERALD = 0xFF236457;
    private static final int ROW = 32;
    private static final int BEVEL = 0xFF586371, PATINA = 0xFF6DCBB1, GOLD = 0xFFFFC86A;
    private static final int POSITIVE = 0xFFB7E878, DANGER = 0xFFFF9382, SLOT = 0xFF171C24, SEARCH = 0xFF10151B;
    private static final String[] BLOCK_STATUS = {"All", "Mined", "Not mined"};
    private static final String[] MOB_STATUS = {"All mobs", "Killed", "Never killed", "Killed me", "Other combat", "Hostile", "Passive", "Neutral", "Bosses"};
    private static final String[] BLOCK_SORT = {"Most mined", "Least mined", "A–Z", "Z–A"};
    private static final String[] MOB_SORT = {"Most kills", "Most deaths", "Name"};
    private static final List<String> FAMILIAR_MOBS = List.of("zombie", "skeleton", "creeper", "spider",
        "cow", "pig", "sheep", "slime", "fox", "bee", "turtle", "ghast");
    private static final String[] TABS = {"Overview", "Blocks", "Items", "Mobs", "General", "Oddities", "Missions", "Settings", "Collections"};
    private static final String[] TAB_ICONS = {"book", "grass_block", "iron_pickaxe", "air",
        "compass", "bread", "map", "redstone", "bundle"};
    private static final String[] ITEM_FAMILIES = {"crafted", "used", "broken", "picked_up", "dropped"};
    private static final String[] MISSION_TABS = {"Daily", "Session", "Milestones", "Secrets", "Deep Freeze"};
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private record Entry(String title, String summary, ItemStack icon, String tooltip, Runnable action,
                         String portrait, String deaths, boolean muted) {
        Entry(String title, String summary, ItemStack icon, String tooltip, Runnable action) {
            this(title, summary, icon, tooltip, action, null, null, false);
        }
    }
    private record View(String query, int group, int offset, int status, int sort, int minimum,
                        boolean favorites, boolean compact) {}
    private final Map<Integer, View> views = new HashMap<>();
    private final Portraits portraits = new Portraits();
    private int status, sort, minimum, searchX, searchW, toolbarY;
    private int thumbY, thumbH, scrollEnd, results, totalTypes;
    private long totalMined;
    private boolean dragging, menuOpen;
    private String emptyTitle, emptyReason;
    private Object translations;

    private final BlockLedger ledger;
    private Screen parent;

    static Screen settingsScreen(Screen parent) {
        var journal = new Journal(BlockLedger.INSTANCE);
        journal.parent = parent;
        journal.tab = 7;
        return journal;
    }
    private final List<Entry> entries = new ArrayList<>();
    private final List<Button> visible = new ArrayList<>();
    private int tab, itemFamily, missionTab, group, offset, priorOffset;
    private boolean session, favorites, compact;
    private String query = "";
    private LocalDate date;
    private int revision = -1;
    private StatCatalog.Row detail;
    private Mission missionDetail;
    private Oddities.Card oddityDetail;
    private int left, top, right, bottom, page, pageWidth, body, columns, capacity;
    private String heading = "", caption = "";
    private EditBox search;
    private List<Sample> trend = List.of();
    private record Sample(LocalDate day, long count) {}

    Journal(BlockLedger ledger) {
        super(Component.literal("Block Ledger"));
        this.ledger = ledger;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean isInGameUi() { return true; }
    @Override public Component getNarrationMessage() { return Component.literal("Block Ledger. " + heading + ". " + caption); }

    @Override protected void init() {
        int panelWidth = Math.min(484, width - 36);
        int panelHeight = Math.min(248, height - 42);
        left = (width - panelWidth) / 2;
        right = left + panelWidth;
        top = (height - panelHeight + 26) / 2;
        bottom = top + panelHeight;
        page = left + 12;
        pageWidth = right - page - 15;
        toolbarY = top + 39;
        int tabWidth = Math.min(43, (panelWidth - 10) / TABS.length);
        int tabStart = (width - tabWidth * TABS.length) / 2;
        for (int i = 0; minecraft.player != null && i < TABS.length; i++) {
            int index = i;
            var label = Component.translatableWithFallback("journal.blockledger.tab." + TABS[i].toLowerCase(Locale.ROOT), TABS[i]).getString();
            var button = (PrintedButton) control(tabStart + i * tabWidth, top - (i == tab ? 30 : 28), tabWidth - 2, 29,
                label, "", minecraft.player == null ? ItemStack.EMPTY : stack("minecraft:" + TAB_ICONS[i]), "", tab == i,
                () -> { if (minecraft.player != null || index == 7) selectTab(index); }, label);
            if (i == 3 && minecraft.player != null) button.portrait = "minecraft:zombie";
        }
        if (tab != 7 && !showingDetail()) {
            int x = right - 147;
            control(x, top + 13, 50, 19, "World / Server", minecraft.getSingleplayerServer() != null ? "World" : "Server",
                ItemStack.EMPTY, "", !session, () -> setScope(false), null);
            control(x + 54, top + 13, 52, 19, "This Session", "Session", ItemStack.EMPTY, "", session,
                () -> setScope(true), null);
            control(x + 110, top + 13, 24, 19, "Refresh statistics", "↻", ItemStack.EMPTY, "", false,
                ledger::request, "Refresh statistics");
        }
        search = null;
        searchW = pageWidth;
        if (tab >= 1 && tab <= 5 && !showingDetail() && !menuOpen) createSearch();
        addFilters();
        refreshContent();
    }

    private void setScope(boolean next) {
        if (session == next) return;
        session = next;
        offset = 0;
        rebuild();
    }

    private void createSearch() {
        searchX = page;
        searchW = pageWidth >= 355 && tab == 1 ? pageWidth - 254
            : pageWidth >= 355 && tab == 3 ? pageWidth - 192 : pageWidth;
        int fieldX = searchX + 17;
        int fieldW = searchW - 33;
        search = addRenderableWidget(new EditBox(font, fieldX, toolbarY + (20 - font.lineHeight) / 2,
            fieldW, font.lineHeight + 1, Component.literal("Search statistics")) {
            @Override public void extractWidgetRenderState(GuiGraphicsExtractor gui) {
                gui.enableScissor(fieldX, toolbarY + 2, fieldX + fieldW, toolbarY + 18);
                super.extractWidgetRenderState(gui);
                gui.disableScissor();
            }
            @Override public boolean isMouseOver(double x, double y) {
                return x >= fieldX && x < fieldX + fieldW && y >= toolbarY && y < toolbarY + 20;
            }
        });
        search.setBordered(false);
        search.setTextColor(INK);
        search.setMaxLength(180);
        search.setValue(query);
        search.setResponder(value -> { query = value; offset = 0; refreshContent(); });
        control(searchX + searchW - 16, toolbarY + 3, 13, 14, "Clear search", "×", ItemStack.EMPTY, "", false,
            () -> { search.setValue(""); setFocused(search); search.setFocused(true); }, null);
    }

    private void selectTab(int index) {
        views.put(tab, new View(query, group, showingDetail() ? priorOffset : offset, status, sort, minimum, favorites, compact));
        tab = index;
        detail = null;
        missionDetail = null;
        oddityDetail = null;
        menuOpen = false;
        var view = views.getOrDefault(index, new View("", 0, 0, index == 1 ? preferredFilter() : 0, 0, 0, false, false));
        query = view.query();
        group = view.group();
        offset = view.offset();
        status = view.status();
        sort = view.sort();
        minimum = view.minimum();
        favorites = view.favorites();
        compact = view.compact();
        rebuild();
    }

    private int preferredFilter() {
        return Math.max(0, Arrays.asList(BLOCK_STATUS).indexOf(ledger.profile.defaultBlockFilter));
    }

    private boolean showingDetail() { return detail != null || missionDetail != null || oddityDetail != null; }

    private void addFilters() {
        if (showingDetail()) {
            int w = Math.min(74, pageWidth / 3);
            filter(0, w, "Back", this::closeDetail);
            if (detail != null) {
                filter(w, w, ledger.profile.favorites.contains(detail.key()) ? "Unfavorite" : "Favorite", () -> {
                    if (!ledger.profile.favorites.remove(detail.key())) ledger.profile.favorites.add(detail.key());
                    ledger.changed();
                    rebuild();
                });
            }
            if (missionDetail != null && (!missionDetail.secret() || ledger.stamped(missionDetail))) {
                filter(w, w, ledger.profile.pinned.equals(missionDetail.id()) ? "Unpin" : "Pin HUD", () -> {
                    ledger.profile.pinned = ledger.profile.pinned.equals(missionDetail.id()) ? "" : missionDetail.id();
                    ledger.changed();
                    rebuild();
                });
                if (ledger.profile.earned.contains(missionDetail.id())) {
                    filter(w * 2, w, "Equip title", () -> {
                        ledger.profile.equipped = ledger.profile.equipped.equals(missionDetail.id()) ? "" : missionDetail.id();
                        ledger.changed();
                        rebuild();
                    });
                }
            }
        } else if (menuOpen) {
            filter(0, 70, "Back", this::closeMenu);
        } else if (tab >= 1 && tab <= 4) {
            boolean inline = searchW < pageWidth;
            int x = inline ? searchW + 4 : 0;
            int y = inline ? toolbarY : toolbarY + 24;
            int w = pageWidth - x;
            if (tab == 1) {
                int[] widths = w >= 245 ? new int[]{30, 39, 61, 77}
                    : new int[]{w * 12 / 100, w * 17 / 100, w * 26 / 100, w * 28 / 100};
                for (int i = 0; i < BLOCK_STATUS.length; i++) {
                    int selected = i;
                    toolbar(x, y, widths[i], BLOCK_STATUS[i], status == i, () -> { setStatus(selected); rebuild(); });
                    x += widths[i];
                }
                toolbar(x, y, widths[3], BLOCK_SORT[sort] + " ▾", false,
                    () -> menu("Sort blocks", BLOCK_SORT, sort, choice -> sort = choice));
                x += widths[3];
            } else if (tab == 3) {
                toolbar(x, y, w * 37 / 100, MOB_STATUS[status] + " ▾", false,
                    () -> menu("Filter mobs", MOB_STATUS, status, this::setStatus));
                x += w * 37 / 100;
                toolbar(x, y, w * 37 / 100, MOB_SORT[sort] + " ▾", false,
                    () -> menu("Sort mobs", MOB_SORT, sort, choice -> sort = choice));
                x += w * 37 / 100;
            } else {
                int segment = w / 3;
                String metric = tab == 2 ? familyLabel(ITEM_FAMILIES[itemFamily]) : groupNames()[group];
                toolbar(x, y, segment, metric + " ▾", false, () -> {
                    if (tab == 2) menu("Item metric", Arrays.stream(ITEM_FAMILIES).map(Journal::familyLabel).toArray(String[]::new),
                        itemFamily, choice -> itemFamily = choice);
                    else menu("Statistic category", groupNames(), group, choice -> group = choice);
                });
                x += segment;
                String[] choices = {"Highest count", "Lowest count", "A–Z", "Z–A"};
                toolbar(x, y, segment, choices[sort] + " ▾", false,
                    () -> menu("Sort statistics", choices, sort, choice -> sort = choice));
                x += segment;
            }
            toolbar(x, y, pageWidth - x, "More", favorites || minimum > 0 || group > 0, this::more);
        } else if (tab == 6) {
            int w = pageWidth / 4;
            for (int i = 0; i < MISSION_TABS.length; i++) {
                int index = i;
                filter(i * w, w, MISSION_TABS[i], () -> { missionTab = index; offset = 0; rebuild(); });
            }
        }
    }

    private String[] groupNames() {
        return switch (tab) {
            case 1 -> new String[]{"All groups", "Ore", "Stone", "Wood", "Other", "Technical / modded", "Hide technical / modded", "New in 26.4", "Modded blocks"};
            case 2 -> new String[]{"All groups", "Pickaxes", "Other", "New in 26.4", "Freezing variants"};
            case 4 -> new String[]{"All groups", "Time", "Movement", "Combat", "Interactions", "Other"};
            default -> new String[]{"All groups", "With icon", "Without icon"};
        };
    }

    private void filter(int dx, int w, String label, Runnable action) {
        toolbar(dx, toolbarY, w, label, false, action);
    }

    private void toolbar(int dx, int y, int w, String label, boolean selected, Runnable action) {
        control(page + dx, y, w - 3, 20, label, label, ItemStack.EMPTY, "", selected, action, null);
    }

    private void setStatus(int next) {
        status = next;
        if (next != 1) minimum = 0;
        offset = 0;
    }

    private String menuTitle;
    private List<Entry> menuEntries = List.of();
    private int menuOffset;

    private void menu(String title, String[] labels, int selected, java.util.function.IntConsumer select) {
        var options = new ArrayList<Entry>();
        for (int i = 0; i < labels.length; i++) {
            int index = i;
            options.add(new Entry((i == selected ? "✓  " : "") + labels[i], "", ItemStack.EMPTY, null,
                () -> { menuOpen = false; offset = 0; select.accept(index); rebuild(); }));
        }
        showMenu(title, options);
    }

    private void showMenu(String title, List<Entry> options) {
        menuTitle = title;
        menuEntries = List.copyOf(options);
        if (!menuOpen) menuOffset = offset;
        offset = 0;
        menuOpen = true;
        rebuild();
    }

    private void closeMenu() { menuOpen = false; offset = menuOffset; rebuild(); }

    private void more() {
        var rows = new ArrayList<Entry>();
        if (tab == 1 || tab == 2) rows.add(new Entry("Category", groupNames()[group], ItemStack.EMPTY, null,
            () -> menu("Category", groupNames(), group, choice -> group = choice)));
        if (tab == 1) rows.add(new Entry("Minimum mined", minimum == 0 ? "Any" : minimum + "+", ItemStack.EMPTY, null,
            () -> menu("Minimum mined", new String[]{"Any", "1+", "10+", "100+"}, -1, choice -> {
                minimum = new int[]{0, 1, 10, 100}[choice];
                if (minimum > 0) status = 1;
            })));
        rows.add(new Entry("Favorites", favorites ? "Starred only" : "All entries", ItemStack.EMPTY, null,
            () -> { favorites = !favorites; menuOffset = 0; closeMenu(); }));
        if (tab <= 3) rows.add(new Entry("Layout", compact ? "List" : "Grid", ItemStack.EMPTY, null,
            () -> { compact = !compact; menuOffset = 0; closeMenu(); }));
        if (tab == 2 || tab == 4) rows.add(new Entry("Count filter", status == 0 ? "All entries" : "Recorded only", ItemStack.EMPTY, null,
            () -> { status = status == 0 ? 1 : 0; menuOffset = 0; closeMenu(); }));
        showMenu("More options", rows);
    }

    private void rebuild() {
        clearFocus();
        clearWidgets();
        init();
    }

    @Override public void tick() {
        if (revision != ledger.revision || translations != net.minecraft.locale.Language.getInstance()
            || !LocalDate.now().equals(date)) refreshContent();
    }

    private void refreshContent() {
        revision = ledger.revision;
        translations = net.minecraft.locale.Language.getInstance();
        date = LocalDate.now();
        entries.clear();
        collectionBars.clear();
        trend = List.of();
        body = toolbarY + (search != null && searchW == pageWidth && tab <= 4 ? 48 : 25);
        if (!menuOpen && (tab == 0 || tab == 7 || tab == 8)) body = top + 41;
        emptyTitle = null;
        emptyReason = null;
        if (menuOpen) {
            heading = menuTitle;
            entries.addAll(menuEntries);
            renderPage();
            return;
        }
        caption = "";
        heading = TABS[tab];
        if (detail != null) statDetail();
        else if (missionDetail != null) missionDetail();
        else if (oddityDetail != null) oddityDetail();
        else switch (tab) {
            case 0 -> { if (query.isBlank()) receipt(); else statistics(); }
            case 1, 2, 3, 4 -> statistics();
            case 5 -> oddities();
            case 6 -> missions();
            case 7 -> settings();
            case 8 -> collections();
            default -> throw new IllegalStateException("Unknown journal page");
        }
        renderPage();
    }

    private void renderPage() {
        for (var widget : visible) {
            if (getFocused() == widget) clearFocus();
            removeWidget(widget);
        }
        visible.clear();
        boolean grid = tab >= 1 && tab <= 3 && !showingDetail() && !compact && !menuOpen;
        columns = grid ? Math.max(1, Math.min(4, (pageWidth - 8) / 89)) : 1;
        int available = Math.max(24, bottom - body - 22);
        int rowHeight = grid ? Math.min(45, Math.max(34, available / 3)) : ROW;
        capacity = Math.max(1, available / rowHeight) * columns;
        int max = Math.max(0, (entries.size() + columns - 1) / columns - capacity / columns) * columns;
        offset = Math.min(Math.max(0, offset / columns * columns), max);
        scrollEnd = max;
        thumbH = Math.min(available, Math.max(14, available * capacity / Math.max(capacity, entries.size())));
        thumbY = body + (max == 0 ? 0 : (available - thumbH) * offset / max);
        int cell = (pageWidth - 8) / columns;
        if (emptyTitle != null) {
            int x = page + (pageWidth - 100) / 2;
            String reset = emptyTitle.equals("No blocks mined yet") ? "Show all blocks" : "Clear filters";
            visible.add(control(x, body + Math.min(47, available - 20), 100, 18, reset,
                reset, ItemStack.EMPTY, "", false, this::clearFilters, null));
        }
        for (int i = 0; i < capacity && offset + i < entries.size(); i++) {
            Entry entry = entries.get(offset + i);
            var card = (PrintedButton) control(page + i % columns * cell, body + i / columns * rowHeight, cell - 3,
                rowHeight - 3, entry.title() + (entry.summary().isEmpty() ? "" : ". " + entry.summary()),
                entry.title(), entry.icon(), entry.summary(), false, entry.action(), null);
            card.card = true;
            card.portrait = entry.portrait();
            card.deaths = entry.deaths();
            card.muted = entry.muted();
            card.diagnostic = entry.tooltip();
            card.progress = collectionBars.getOrDefault(offset + i, -1F);
            if (font.width(entry.title()) > cell - 37) {
                card.setTooltip(Tooltip.create(Component.literal(entry.title())));
                card.setTooltipDelay(Duration.ofMillis(650));
            }
            visible.add(card);
        }
    }

    private void clearFilters() {
        status = 0;
        minimum = 0;
        favorites = false;
        group = 0;
        query = "";
        offset = 0;
        rebuild();
    }

    private void scroll(int amount) { offset += amount; renderPage(); }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (x >= page && x < page + pageWidth && y >= body && y < bottom - 21 && vertical != 0) {
            scroll(vertical > 0 ? -columns : columns);
            return true;
        }
        return super.mouseScrolled(x, y, horizontal, vertical);
    }

    private boolean overScroll(double x, double y) {
        return scrollEnd > 0 && x >= page + pageWidth - 8 && x < page + pageWidth && y >= body && y < bottom - 21;
    }

    private void dragTo(double y) {
        double track = Math.max(1, bottom - body - 22 - thumbH);
        offset = columns * (int) Math.round((scrollEnd / columns) * (y - body - thumbH / 2.0) / track);
        renderPage();
    }

    @Override public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && overScroll(event.x(), event.y())) {
            dragging = true;
            dragTo(event.y());
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging) { dragTo(event.y()); return true; }
        return super.mouseDragged(event, dx, dy);
    }

    @Override public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging) { dragging = false; return true; }
        return super.mouseReleased(event);
    }

    @Override public boolean keyPressed(KeyEvent event) {
        if (event.key() == InputConstants.KEY_ESCAPE) {
            if (menuOpen) { closeMenu(); return true; }
            if (search != null && search.isFocused()) { clearFocus(); return true; }
        }
        if (search == null || !search.isFocused()) {
            int step = switch (event.key()) {
                case InputConstants.KEY_PAGEUP -> -capacity;
                case InputConstants.KEY_PAGEDOWN -> capacity;
                case InputConstants.KEY_UP -> -columns;
                case InputConstants.KEY_DOWN -> columns;
                default -> 0;
            };
            if (step != 0 && scrollEnd > 0) { scroll(step); return true; }
        }
        return super.keyPressed(event);
    }

    @Override public void onClose() {
        if (showingDetail()) closeDetail();
        else if (parent != null) minecraft.gui.setScreen(parent);
        else super.onClose();
    }

    private void closeDetail() {
        detail = null;
        missionDetail = null;
        oddityDetail = null;
        offset = priorOffset;
        rebuild();
    }

    private void open(Collection<String> sources) {
        sources.stream().map(ledger.catalog::row).filter(Objects::nonNull).findFirst().ifPresent(this::open);
    }

    private void open(StatCatalog.Row row) {
        if (!showingDetail()) priorOffset = offset;
        detail = row;
        missionDetail = null;
        oddityDetail = null;
        offset = 0;
        rebuild();
    }

    private void open(Mission mission) {
        if (!showingDetail()) priorOffset = offset;
        missionDetail = mission;
        detail = null;
        oddityDetail = null;
        offset = 0;
        rebuild();
    }

    private Counters.Snapshot values() {
        return session ? ledger.session : ledger.world == null ? Counters.EMPTY : ledger.world;
    }

    private void receipt() {
        heading = "The Receipt";
        caption = session ? "Filed for this connection" : "Filed for this world or server";
        if (!ledger.profile.equipped.isEmpty()) ledger.missions.stream()
            .filter(m -> m.id().equals(ledger.profile.equipped)).findFirst().ifPresent(m ->
                line("Equipped title", reward(m), "name_tag", null));
        Mission pinned = ledger.pinned();
        if (pinned != null) line("Pinned objective", missionName(pinned) + " · " + missionProgress(pinned),
            iconPath(pinned.icon()), () -> open(pinned));
        if (ledger.world == null) {
            line("Waiting for statistics", "The first usable reply opens your journal.", "clock", null);
            return;
        }
        var values = values();
        if (values.values().values().stream().noneMatch(value -> value > 0))
            line("A fresh page", "Play a little and refresh to start filling this receipt.", "paper", null);
        metric("Recorded play", "clock", key("custom", "play_time"));
        var blocks = Oddities.ranked(ledger.catalog, values, r -> r.family().equals("minecraft:mined"));
        long ores = blocks.stream().filter(r -> r.group().equals("Ore")).mapToLong(r -> values.get(r.key())).sum();
        line("Blocks mined", "%,d blocks · %,d types · %,d ore blocks".formatted(values.sum("minecraft:mined"),
            blocks.size(), ores), "stone_pickaxe", () -> selectTab(1));
        if (!blocks.isEmpty()) {
            var topBlock = blocks.getFirst();
            entries.add(new Entry("Top block", topBlock.name().getString() + " · " + formatted(topBlock.key(), values),
                topBlock.icon(), topBlock.id(), () -> open(topBlock)));
        }
        line("Items worn out", "%,d".formatted(values.sum("minecraft:broken")), "iron_pickaxe", () -> {
            itemFamily = 2;
            selectTab(2);
        });
        long distance = ledger.catalog.rows().stream().filter(r -> r.group().equals("Movement") && !r.id().endsWith("fall_one_cm"))
            .mapToLong(r -> values.get(r.key())).sum();
        line("Travel recorded", "%,.2f m across movement counters".formatted(distance / 100.0), "leather_boots",
            () -> { selectTab(4); group = 2; rebuild(); });
        metric("Deaths", "skeleton_skull", key("custom", "deaths"));
        var cards = Oddities.cards(ledger.catalog, values);
        if (!cards.isEmpty()) {
            var card = cards.getFirst();
            entries.add(new Entry(card.heading().getString(), card.line(), stack(card.icon()), card.line(),
                () -> selectTab(5)));
        }
    }

    private void metric(String title, String icon, String source) {
        line(title, formatted(source, values()), icon, () -> open(List.of(source)));
    }

    private String formatted(String source, Counters.Snapshot data) {
        var row = ledger.catalog.row(source);
        return ledger.world == null || row == null ? "—" : row.format(data.get(source));
    }

    private void statistics() {
        String family = switch (tab) {
            case 1 -> "mined";
            case 2 -> ITEM_FAMILIES[itemFamily];
            case 3 -> "killed";
            default -> "custom";
        };
        var values = values();
        boolean confirmed = ledger.world != null;
        var catalog = ledger.catalog.rows();
        if (tab == 1) {
            totalMined = catalog.stream().filter(r -> r.family().equals("minecraft:mined") && r.trackable())
                .mapToLong(r -> values.get(r.key())).sum();
            totalTypes = (int) catalog.stream().filter(r -> r.family().equals("minecraft:mined") && r.trackable()
                && values.get(r.key()) > 0).count();
        }
        var alphabet = Comparator.comparing((StatCatalog.Row row) -> row.name().getString(), String.CASE_INSENSITIVE_ORDER);
        Comparator<StatCatalog.Row> sortOrder;
        if (tab == 3) {
            sortOrder = sort == 2 ? alphabet : Comparator.<StatCatalog.Row>comparingLong(
                row -> sort == 1 ? deaths(row) : values.get(row.key())).reversed()
                .thenComparingInt(row -> {
                    int index = FAMILIAR_MOBS.indexOf(iconPath(row.id()));
                    return index < 0 ? FAMILIAR_MOBS.size() : index;
                }).thenComparing(alphabet);
        } else {
            sortOrder = switch (sort) {
                case 1 -> Comparator.<StatCatalog.Row>comparingLong(row -> values.get(row.key())).thenComparing(alphabet);
                case 2 -> alphabet;
                case 3 -> alphabet.reversed();
                default -> Comparator.<StatCatalog.Row>comparingLong(row -> values.get(row.key())).reversed().thenComparing(alphabet);
            };
        }
        var shown = catalog.stream().filter(r -> r.family().equals("minecraft:" + family) || (tab == 4 && !standard(r.family())))
            .filter(r -> !favorites || ledger.profile.favorites.contains(r.key()))
            .filter(this::inGroup)
            .filter(r -> CollectionFilter.matches(query, r.name().getString(), r.id())
                || tab == 2 && group == 4 && FreezingItems.supports(r.id())
                && CollectionFilter.matches(query, FreezingItems.stack(r.id()).getHoverName().getString(), r.id()))
            .filter(r -> switch (tab) {
                case 1 -> CollectionFilter.mined(status, confirmed, r.trackable(), values.get(r.key()), minimum);
                case 3 -> status >= 5 ? MobGroups.matches(r, status)
                    : CollectionFilter.mobs(status, confirmed, r.mob(), values.get(r.key()), deaths(r));
                default -> status == 0 || confirmed && values.get(r.key()) > 0;
            })
            .sorted(sortOrder.thenComparing(StatCatalog.Row::id).thenComparing(StatCatalog.Row::key)).toList();
        results = shown.size();
        for (var row : shown) {
            long count = values.get(row.key());
            String name = (ledger.profile.favorites.contains(row.key()) ? "★ " : "") + row.name().getString();
            String amount = !confirmed ? "—" : !row.trackable() && count == 0 ? "—  Untracked"
                : row.format(count) + (tab == 1 ? " mined" : tab == 2 ? " " + familyLabel(family).toLowerCase(Locale.ROOT) : "");
            if (tab == 2 && group == 4) {
                var variant = FreezingItems.stack(row.id());
                String label = variant.getHoverName().getString();
                entries.add(new Entry(label, "Shared item count · " + amount, variant, row.key(), () -> open(row)));
                continue;
            }
            String diagnostic = row.key() + " · raw " + (confirmed ? count : "unavailable");
            String portrait = tab == 3 ? row.id() : row.icon().isEmpty() && tab == 1 ? "block" : null;
            entries.add(new Entry(name, amount, row.icon(), diagnostic, () -> open(row), portrait,
                tab == 3 ? confirmed ? "%,d".formatted(deaths(row)) : "—" : null, !confirmed || count == 0));
        }
        if (shown.isEmpty()) {
            emptyTitle = tab == 1 && status == 1 && confirmed && totalTypes == 0 ? "No blocks mined yet" : "No matching entries";
            emptyReason = !confirmed ? "Counts are still unavailable." : emptyTitle.equals("No blocks mined yet")
                ? "This scope has no recorded mining." : "Try clearing search and filters.";
        }
        if (net.fabricmc.loader.api.FabricLoader.getInstance().isDevelopmentEnvironment())
            com.mojang.logging.LogUtils.getLogger().debug("Ledger family={} scope={} results={} queryLength={} filter={} group={} sort={} minimum={} favorites={}",
                family, session ? "session" : "world", results, query.length(), status, group, sort, minimum, favorites);
    }

    private long deaths(StatCatalog.Row row) {
        return values().get(Counters.key("minecraft:killed_by", row.id()));
    }

    private static boolean standard(String family) {
        return switch (family) {
            case "minecraft:mined", "minecraft:crafted", "minecraft:used", "minecraft:broken",
                 "minecraft:picked_up", "minecraft:dropped", "minecraft:killed", "minecraft:killed_by",
                 "minecraft:custom" -> true;
            default -> false;
        };
    }

    private boolean inGroup(StatCatalog.Row row) {
        if (tab == 0 || group == 0) return true;
        if (tab == 1 && group == 7 || tab == 2 && group == 3) return StatCatalog.newContent(row.id());
        if (tab == 1 && group == 8) return !row.id().startsWith("minecraft:");
        if (tab == 2 && group == 4) return FreezingItems.supports(row.id());
        if (tab == 1 && group == 6) return !row.group().equals("Technical / modded");
        return row.group().equals(groupNames()[group]);
    }

    private void statDetail() {
        var row = detail;
        heading = row.name().getString();
        caption = row.family() + " / " + row.id();
        String world = formatted(row.key(), ledger.world == null ? Counters.EMPTY : ledger.world);
        String current = formatted(row.key(), ledger.session);
        entries.add(new Entry("World / Server", world, row.icon(), raw(row, ledger.world), null));
        entries.add(new Entry("This Session", current, row.icon(), raw(row, ledger.world == null ? null : ledger.session), null));
        if (!row.trackable()) line("Technical block", "Vanilla does not normally track mining for this block.", "compass", null);
        if (row.family().equals("minecraft:killed")) {
            if (row.id().equals("minecraft:sulfur_cube"))
                entries.add(new Entry("Cold archetype", "Shares the Sulfur Cube combat counters.", ItemStack.EMPTY,
                    null, null, "blockledger:cold_sulfur_cube", null, false));
            String source = Counters.key("minecraft:killed_by", row.id());
            line("World · Killed by", formatted(source, ledger.world == null ? Counters.EMPTY : ledger.world), "skeleton_skull", null);
            line("Session · Killed by", formatted(source, ledger.session), "skeleton_skull", null);
        }
        if (Arrays.stream(ITEM_FAMILIES).anyMatch(f -> row.family().equals("minecraft:" + f))) {
            for (String family : ITEM_FAMILIES) {
                String source = Counters.key("minecraft:" + family, row.id());
                entries.add(new Entry(familyLabel(family), formatted(source, values()), row.icon(), raw(ledger.catalog.row(source), ledger.world == null ? null : values()), null));
            }
        }
        if (row.family().equals("minecraft:mined")) {
            line("Since tracking began", "Daily snapshots · unrecorded days are omitted", "clock", null);
            trend = ledger.profile.history.entrySet().stream().sorted(Map.Entry.comparingByKey())
                .map(sample -> new Sample(LocalDate.parse(sample.getKey()), sample.getValue().getOrDefault(row.key(), 0L)))
                .toList();
            if (!trend.isEmpty() && bottom - top >= 190) body += 42;
            for (Sample sample : trend.reversed())
                line(sample.day().toString(), row.format(sample.count()), "paper", null);
        }
    }

    private static String raw(StatCatalog.Row row, Counters.Snapshot snapshot) {
        return row.key() + " · raw " + (snapshot == null ? "unavailable" : snapshot.get(row.key()));
    }

    private void oddities() {
        caption = session ? "This Session · playful equivalents" : "World / Server · playful equivalents";
        if (ledger.world != null) for (var card : Oddities.cards(ledger.catalog, values())) {
            String title = card.heading().getString();
            if (!matches(title + " " + card.id())) continue;
            entries.add(new Entry(title, card.line(), stack(card.icon()), card.line(), () -> {
                priorOffset = offset;
                offset = 0;
                oddityDetail = card;
                rebuild();
            }));
        }
        if (entries.isEmpty()) line("Nothing to file yet", "Eligible observations appear as your counters move.", "paper", null);
    }

    private void oddityDetail() {
        var card = oddityDetail;
        heading = card.heading().getString();
        entries.add(new Entry(heading, card.line(), stack(card.icon()), card.line(), null));
        for (String source : card.sources()) {
            var row = ledger.catalog.row(source);
            if (row != null) entries.add(new Entry(row.name().getString(), formatted(source, values()),
                row.icon(), raw(row, values()), () -> open(row)));
            else if (source.startsWith("minecraft:custom/minecraft:ledger_"))
                line(localObjective(source), "%,d recorded".formatted(values().get(source)), "compass", null);
        }
    }

    private void missions() {
        caption = missionTab == 0 ? "Three daily draws · resets at local midnight" : "Local titles and journal stamps";
        for (Mission mission : ledger.missions) {
            boolean show = switch (missionTab) {
                case 0 -> mission.scope() == Mission.Scope.DAILY && ledger.available(mission);
                case 1 -> mission.scope() == Mission.Scope.SESSION;
                case 2 -> mission.scope() == Mission.Scope.WORLD && !mission.secret() && !mission.id().startsWith("freeze_");
                case 3 -> mission.secret() && !mission.id().startsWith("freeze_");
                case 4 -> mission.id().startsWith("freeze_");
                default -> false;
            };
            if (!show) continue;
            boolean hidden = mission.secret() && !ledger.stamped(mission);
            String title = hidden ? "Sealed entry" : missionName(mission);
            String text = hidden ? BlockLedger.label(mission, "secretHint", mission.secretHint()).getString() : missionProgress(mission);
            if (matches(title + " " + text)) line(title, text, hidden ? "paper" : iconPath(mission.icon()), () -> open(mission));
        }
        if (entries.isEmpty()) line("No entries to show", "Daily missions begin on the first usable sync of the day.", "clock", null);
    }

    private void missionDetail() {
        Mission mission = missionDetail;
        if (mission.secret() && !ledger.stamped(mission)) {
            heading = "Sealed entry";
            line("Hint", BlockLedger.label(mission, "secretHint", mission.secretHint()).getString(), "paper", null);
            return;
        }
        heading = missionName(mission);
        caption = missionProgress(mission);
        String description = BlockLedger.label(mission, "description", mission.description()).getString();
        line("Assignment", description, iconPath(mission.icon()), null);
        for (var rule : mission.rules()) {
            var keys = rule.entries().stream().map(id -> Counters.key(rule.family(), id)).toList();
            String title = keys.isEmpty() ? familyLabel(iconPath(rule.family()))
                : String.join(" / ", keys.stream().map(source -> {
                    var row = ledger.catalog.row(source);
                    return row == null ? localObjective(source) : row.name().getString();
                }).toList());
            if (rule.distinct()) title = "Different types · " + title;
            String amount = ledger.world == null ? "—" : "%,d / %,d".formatted(rule.progress(ledger.progress(mission)), rule.target());
            if (keys.size() <= 1) {
                line(title, amount, "map", () -> {
                    if (keys.isEmpty()) openFamily(rule.family());
                    else open(keys);
                });
            } else {
                line(title, amount, "map", null);
                for (String source : keys) {
                    var row = ledger.catalog.row(source);
                    if (row != null) entries.add(new Entry(row.name().getString(), formatted(source, ledger.progress(mission)),
                        row.icon(), source, () -> open(row)));
                }
            }
        }
        line(ledger.stamped(mission) ? "Stamped" : "Reward title", reward(mission), "name_tag", null);
    }

    private static String localObjective(String source) {
        return switch (source.substring(source.lastIndexOf(':') + 1)) {
            case "ledger_ice_visits" -> "Ice Caves visits · local";
            case "ledger_ice_ticks" -> "Ice Caves ticks · local";
            case "ledger_ice_cm" -> "Ice Caves centimetres · local";
            case "ledger_bare_ice_ticks" -> "Barefoot ice ticks · local";
            case "ledger_freezing_survived" -> "Freezing effects survived · local";
            case "ledger_return_advancement" -> "What Goes Around Comes Around";
            default -> source;
        };
    }

    private void openFamily(String family) {
        switch (family) {
            case "minecraft:mined" -> selectTab(1);
            case "minecraft:crafted", "minecraft:picked_up" -> {
                itemFamily = family.equals("minecraft:crafted") ? 0 : 3;
                selectTab(2);
            }
            case "minecraft:killed" -> selectTab(3);
            default -> selectTab(4);
        }
    }

    static String missionName(Mission mission) {
        return BlockLedger.label(mission, "title", mission.title()).getString();
    }

    private static String reward(Mission mission) {
        return BlockLedger.label(mission, "rewardTitle", mission.rewardTitle()).getString();
    }

    private String missionProgress(Mission mission) {
        if (ledger.stamped(mission)) return "Stamped · " + reward(mission);
        if (ledger.world == null || !ledger.available(mission)) return "Awaiting statistics";
        return String.join(" · ", mission.rules().stream()
            .map(rule -> "%,d/%,d".formatted(rule.progress(ledger.progress(mission)), rule.target())).toList());
    }

    private void collections() {
        heading = "Collections";
        caption = "World statistics and discoveries recorded by Block Ledger";
        var world = ledger.world;
        if (world == null) {
            line("Awaiting statistics", "Collections update after the first confirmed sync.", "clock", null);
            return;
        }
        collection("Mining Collection", "stone_pickaxe", "minecraft:mined",
            row -> row.trackable() && !row.icon().isEmpty() && !row.group().equals("Technical / modded"), world);
        collection("Ore Collection", "diamond_ore", "minecraft:mined", row -> row.group().equals("Ore"), world);
        collection("Mobs defeated", "iron_sword", "minecraft:killed", MobGroups::collectible, world);
        countOnly("Unique items crafted", "crafting_table", "minecraft:crafted", world);
        collection("Recipe collection", "crafting_table", "minecraft:crafted",
            row -> StatCatalog.craftable(row.id()), world);
        countOnly("Unique items collected", "bundle", "minecraft:picked_up", world);
        collection("Craftable materials collected", "bundle", "minecraft:picked_up",
            row -> StatCatalog.craftable(row.id()), world);
        var registeredBiomes = minecraft.getConnection().registryAccess()
            .lookupOrThrow(net.minecraft.core.registries.Registries.BIOME).keySet();
        var biomes = registeredBiomes.stream().filter(id -> !id.getPath().equals("the_void"))
            .map(Object::toString).sorted().toList();
        collectionProgress("Biomes discovered", "compass", biomes.size(),
            biomes.stream().filter(ledger.profile.discoveredBiomes::contains).count(),
            biomes.stream().filter(id -> !ledger.profile.discoveredBiomes.contains(id))
                .map(id -> new Entry(id, "Since installation", ItemStack.EMPTY, null, null)).toList());
        collection("Music discs collected", "jukebox", "minecraft:picked_up",
            row -> row.icon().has(net.minecraft.core.component.DataComponents.JUKEBOX_PLAYABLE), world);
        missionCollection("Deep Freeze collection", "ice_crystal", mission -> mission.id().startsWith("freeze_"));
        missionCollection("Mission completion", "map", mission -> !mission.secret());
        missionCollection("Secret mission completion", "book", Mission::secret);
    }

    private void countOnly(String title, String icon, String family, Counters.Snapshot snapshot) {
        long count = ledger.catalog.rows().stream().filter(row -> row.family().equals(family) && snapshot.get(row.key()) > 0).count();
        line(title, "%,d recorded".formatted(count), icon, null);
    }

    private void collection(String title, String icon, String family,
                            java.util.function.Predicate<StatCatalog.Row> eligible, Counters.Snapshot snapshot) {
        var candidates = ledger.catalog.rows().stream().filter(row -> row.family().equals(family)).filter(eligible)
            .sorted(Comparator.comparing(row -> row.name().getString())).toList();
        var missing = candidates.stream().filter(row -> snapshot.get(row.key()) == 0)
            .map(row -> new Entry(row.name().getString(), "", row.icon(), null, () -> { menuOpen = false; open(row); },
                family.equals("minecraft:killed") ? row.id() : null, null, false)).toList();
        collectionProgress(title, icon, candidates.size(), candidates.size() - missing.size(), missing);
    }

    private void missionCollection(String title, String icon, java.util.function.Predicate<Mission> eligible) {
        var candidates = ledger.missions.stream().filter(eligible).toList();
        var missing = candidates.stream().filter(mission -> !ledger.profile.earned.contains(mission.id()))
            .map(mission -> new Entry(mission.secret() ? "Sealed entry" : missionName(mission),
                mission.secret() ? mission.secretHint() : mission.description(), ItemStack.EMPTY, null, () -> {
                    menuOpen = false;
                    open(mission);
                })).toList();
        collectionProgress(title, icon, candidates.size(), candidates.size() - missing.size(), missing);
    }

    private void collectionProgress(String title, String icon, long total, long completed, List<Entry> missing) {
        String progress = total == 0 ? "—" : "%,d / %,d · %.1f%%".formatted(completed, total, 100.0 * completed / total);
        int index = entries.size();
        line(title, progress, icon, missing.isEmpty() ? null : () -> showMenu(title, missing));
        collectionBars.put(index, total == 0 ? 0 : (float) completed / total);
    }

    private final Map<Integer, Float> collectionBars = new HashMap<>();

    private void settings() {
        var p = ledger.profile;
        line("About Block Ledger", "Deep Freeze Update · 1.1.0 · Sanjay G", "book",
            () -> showMenu("About", List.of(new Entry("Block Ledger 1.1.0", "Deep Freeze Update · Sanjay G", ItemStack.EMPTY, null, null))));
        line("Theme", Theme.current().label, "amethyst_shard",
            () -> menu("Theme", Arrays.stream(Theme.values()).map(theme -> theme.label).toArray(String[]::new),
                Theme.current().ordinal(), Theme::select));
        if (ledger.catalog == null || minecraft.player == null) {
            line("World settings", "Join a world to configure its journal profile.", "compass", null);
            return;
        }
        line("Blocks · Default filter", BLOCK_STATUS[preferredFilter()], "grass_block",
            () -> menu("Blocks · Default filter", BLOCK_STATUS, preferredFilter(), choice -> {
                p.defaultBlockFilter = BLOCK_STATUS[choice];
                views.remove(1);
                ledger.changed();
            }));
        line("Completion toasts", p.notifications ? "On" : "Off", "paper", () -> { p.notifications = !p.notifications; change(); });
        line("Completion sound", p.sound ? "On" : "Off", "note_block", () -> { p.sound = !p.sound; change(); });
        line("Auto-refresh", p.interval > 0 ? "Every " + p.interval + " seconds while visible" : "Off", "clock", () -> {
            p.interval = switch (p.interval) { case 60 -> 120; case 120 -> 0; default -> 60; };
            change();
        });
        String[] corners = {"Top left", "Top right", "Bottom left", "Bottom right"};
        line("HUD corner", corners[Math.floorMod(p.corner, corners.length)], "map", () -> { p.corner = (p.corner + 1) % 4; change(); });
        line("Profile slot", "Slot " + (ledger.slot() + 1) + " of 4 · click to switch", "book", () -> {
            ledger.nextSlot();
            refreshContent();
        });
    }

    private void change() { ledger.changed(); refreshContent(); }

    private boolean matches(String value) { return value.toLowerCase(Locale.ROOT).contains(query.strip().toLowerCase(Locale.ROOT)); }

    private static String iconPath(String id) { return id.substring(id.indexOf(':') + 1); }

    private static String familyLabel(String family) {
        String text = family.replace('_', ' ');
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    private void line(String title, String summary, String icon, Runnable onClick) {
        entries.add(new Entry(title, summary, minecraft.player == null ? ItemStack.EMPTY : stack("minecraft:" + icon), title + " · " + summary, onClick));
    }

    private Button control(int x, int y, int w, int h, String narration, String label, ItemStack icon,
                           String summary, boolean selected, Runnable action, String tooltip) {
        var button = new PrintedButton(x, y, Math.max(1,w), h, narration, label, icon, summary, selected, action);
        if (tooltip != null) {
            button.setTooltip(Tooltip.create(Component.literal(tooltip)));
            button.setTooltipDelay(Duration.ofMillis(450));
        }
        return addRenderableWidget(button);
    }

    @Override public void extractBackground(GuiGraphicsExtractor gui) {
        gui.fill(0, 0, width, height, 0x65080B10);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor gui) {
        frame(gui);
        int headerY = top + 17;
        int headingX = page;
        JournalLogo.draw(gui, page, headerY + font.lineHeight / 2);
        headingX += 26;
        if (pageWidth >= 343 && !showingDetail() && !menuOpen) {
            gui.text(font, "Block Ledger", headingX, headerY, INK, true);
            headingX = page + 112;
            gui.fill(headingX - 8, headerY - 1, headingX - 6, headerY + 9, COPPER);
        }
        if (detail != null) {
            if (detail.family().equals("minecraft:killed")) portraits.draw(gui, detail.id(), headingX, headerY - 7, 26);
            else if (detail.icon().isEmpty()) Portraits.silhouette(gui, "block", headingX, headerY - 7, 26);
            else smallItem(gui, detail.icon(), headingX, headerY - 7, 26);
            headingX += 32;
        }
        int headingEnd = tab != 7 && !showingDetail() ? right - 152 : right - 15;
        gui.text(font, fit(heading, headingEnd - headingX), headingX, headerY, GOLD, true);
        if (search != null) {
            bevel(gui, searchX, toolbarY, searchW, 20, SEARCH, search.isFocused() ? PATINA : BEVEL);
            int x = searchX + 5, y = toolbarY + 5;
            gui.outline(x, y, 7, 7, MUTED);
            gui.fill(x + 6, y + 6, x + 8, y + 8, MUTED);
            gui.fill(x + 8, y + 8, x + 10, y + 10, MUTED);
            if (query.isEmpty() && !search.isFocused())
                gui.text(font, fit("Search " + TABS[tab].toLowerCase(Locale.ROOT) + "…", searchW - 35),
                    search.getX(), search.getY(), MUTED, false);
        }
        if (emptyTitle != null) {
            bevel(gui, page, body, pageWidth - 8, Math.min(71, bottom - 22 - body), SLOT, BEVEL);
            gui.centeredText(font, emptyTitle, page + (pageWidth - 8) / 2, body + 9, INK);
            gui.centeredText(font, fit(emptyReason, pageWidth - 20), page + (pageWidth - 8) / 2, body + 22, MUTED);
        }
        if (scrollEnd > 0) {
            int x = page + pageWidth - 7;
            bevel(gui, x, body, 6, bottom - 22 - body, SEARCH, 0xFF343D49);
            bevel(gui, x, thumbY, 6, thumbH, COPPER, GOLD);
        }
        if (!trend.isEmpty() && body > top + 95) extractTrend(gui);
        footer(gui, gui.mouseX(), gui.mouseY());
        super.extractRenderState(gui);
    }

    private void footer(GuiGraphicsExtractor gui, int mouseX, int mouseY) {
        int y = bottom - 20;
        gui.fill(page, y, right - 13, y + 1, BEVEL);
        if (minecraft.player == null) return;
        boolean stale = ledger.refresh.stale(90);
        int statusColor = ledger.refresh.pending() || stale ? GOLD : POSITIVE;
        String sync = ledger.refresh.pending() ? "Syncing…" : ledger.world == null ? "Stats unavailable"
            : stale ? "Stale" : "Synced";
        int statusX = right - 17 - font.width(sync);
        gui.fill(statusX - 5, y + 6, statusX, y + 11, statusColor);
        gui.text(font, sync, statusX + 3, y + 4, statusColor, false);
        if (mouseX >= statusX - 5 && mouseX < right - 12 && mouseY >= y && mouseY < y + 15) {
            String timestamp = ledger.refresh.last() == null ? "Use refresh to retry"
                : "Last reply " + TIME.format(ledger.refresh.last().atZone(ZoneId.systemDefault()));
            gui.setTooltipForNextFrame(Component.literal(timestamp), mouseX, mouseY);
        }
        if (!showingDetail() && !menuOpen && tab == 1) {
            String blocks = ledger.world == null ? "— blocks" : "%,d %s mined".formatted(totalMined, totalMined == 1 ? "block" : "blocks");
            String types = ledger.world == null ? "— types" : "%,d %s mined".formatted(totalTypes, totalTypes == 1 ? "type" : "types");
            smallItem(gui, stack("minecraft:iron_pickaxe"), page + 1, y + 2, 12);
            int textX = page + 16;
            gui.text(font, fit(blocks, statusX - textX - 9), textX, y + 4, INK, false);
            int typeX = textX + font.width(blocks) + 26;
            if (typeX + 22 < statusX) {
                smallItem(gui, stack("minecraft:book"), typeX - 15, y + 2, 12);
                gui.text(font, fit(types, statusX - typeX - 9), typeX, y + 4, POSITIVE, false);
            }
        } else if (!showingDetail() && !menuOpen && tab == 3) {
            smallItem(gui, stack("minecraft:iron_sword"), page + 1, y + 2, 12);
            gui.text(font, "Kills", page + 16, y + 4, POSITIVE, false);
            skull(gui, page + 48, y + 3);
            gui.text(font, "Killed by", page + 62, y + 4, DANGER, false);
        } else {
            gui.text(font, fit(caption, statusX - page - 9), page + 2, y + 4, MUTED, false);
        }
    }

    private void frame(GuiGraphicsExtractor gui) {
        int w = right - left, h = bottom - top;
        gui.fill(left + 2, top + 5, right + 3, bottom + 4, 0xA0080B0E);
        gui.fill(left + 7, top, right - 7, bottom, SPRUCE);
        gui.fill(left, top + 7, right, bottom - 7, SPRUCE);
        gui.fill(left + 4, top + 4, right - 4, bottom - 4, Theme.current().surface);
        gui.fill(left + 8, top + 3, right - 8, top + 5, BEVEL);
        gui.fill(left + 3, top + 8, left + 5, bottom - 8, BEVEL);
        gui.fill(left + 7, bottom - 6, right - 7, bottom - 4, 0xFF3A424D);
        gui.fill(right - 6, top + 7, right - 4, bottom - 7, 0xFF3A424D);
        gui.fill(left + 8, top + 7, right - 8, bottom - 7, 0xFF1C2129);
        for (int x = left + 29; x < right - 29; x += 9) {
            if ((x / 9 & 1) == 0) gui.fill(x, top + 4, x + 4, top + 7, 0xFF3E4651);
            else gui.fill(x, bottom - 7, x + 5, bottom - 5, 0xFF444D58);
        }
        for (int x : new int[]{left + 7, right - 11}) for (int y : new int[]{top + 11, bottom - 14}) {
            gui.fill(x, y, x + 4, y + 4, SPRUCE);
            gui.fill(x + 1, y + 1, x + 3, y + 3, GOLD);
        }
        for (int side = 0; side < 2; side++) {
            int x = side == 0 ? left + 2 : right - 18;
            int vertical = side == 0 ? x : x + 11;
            for (int end = 0; end < 2; end++) {
                int y = end == 0 ? top + 2 : bottom - 7;
                int legY = end == 0 ? y + 3 : y - 10;
                gui.fill(x, y, x + 16, y + 5, Theme.current().metal);
                gui.fill(vertical, legY, vertical + 5, legY + 12, Theme.current().metal);
                gui.fill(x + 2, y, x + 14, y + 1, 0xFFF1AE76);
                gui.fill(x + 3, y + 4, x + 15, y + 5, 0xFF8D4E32);
                gui.fill(side == 0 ? x + 16 : x - 7, y, side == 0 ? x + 23 : x, y + 5, EMERALD);
                gui.fill(side == 0 ? x + 16 : x - 7, y, side == 0 ? x + 23 : x, y + 1, PATINA);
            }
        }
        if (Theme.current() == Theme.FREEZE) {
            for (int x : new int[]{left + 20, right - 24}) {
                gui.fill(x, top + 5, x + 4, top + 10, 0xFF86D8F4);
                gui.fill(x + 1, top + 10, x + 3, top + 14, 0xFF4298BD);
                gui.fill(x + 1, top + 14, x + 2, top + 16, 0xFFE5F8FF);
            }
        }
        int center = left + w / 2;
        for (int y : new int[]{top + 3, top + h - 7}) {
            gui.fill(center - 18, y, center + 18, y + 4, COPPER);
            gui.fill(center - 11, y, center + 11, y + 4, EMERALD);
            gui.fill(center - 8, y, center + 8, y + 1, PATINA);
        }
    }

    private static void bevel(GuiGraphicsExtractor gui, int x, int y, int w, int h, int face, int edge) {
        if (w < 3 || h < 3) return;
        gui.fill(x + 1, y + 2, x + w, y + h, SPRUCE);
        gui.fill(x, y + 2, x + w - 1, y + h - 2, edge);
        gui.fill(x + 2, y, x + w - 3, y + h - 1, edge);
        gui.fill(x + 2, y + 2, x + w - 3, y + h - 2, face);
        gui.fill(x + 4, y + h - 3, x + w - 3, y + h - 2, 0x40202020);
    }

    private static void skull(GuiGraphicsExtractor gui, int x, int y) {
        gui.fill(x + 1, y, x + 7, y + 6, INK);
        gui.fill(x, y + 1, x + 8, y + 5, INK);
        gui.fill(x + 2, y + 5, x + 6, y + 8, INK);
        gui.fill(x + 1, y + 2, x + 3, y + 4, SPRUCE);
        gui.fill(x + 5, y + 2, x + 7, y + 4, SPRUCE);
        gui.fill(x + 3, y + 6, x + 4, y + 8, SPRUCE);
    }

    private static void smallItem(GuiGraphicsExtractor gui, ItemStack icon, int x, int y, int size) {
        var pose = gui.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(size / 16f);
        gui.item(icon, 0, 0);
        pose.popMatrix();
    }

    private void extractTrend(GuiGraphicsExtractor gui) {
        int x = page, y = body - 40, w = pageWidth - 4;
        gui.fill(x, y, x + w, y + 36, 0xFFE4CA97);
        gui.outline(x, y, w, 36, 0xFFC7A879);
        LocalDate end = trend.getLast().day();
        LocalDate start = trend.getFirst().day();
        int days = Math.max(1, (int) java.time.temporal.ChronoUnit.DAYS.between(start, end) + 1);
        long maximum = Math.max(1, trend.stream().mapToLong(Sample::count).max().orElse(1));
        for (Sample sample : trend) {
            int day = (int) java.time.temporal.ChronoUnit.DAYS.between(start, sample.day());
            int column = x + 4 + day * (w - 8) / days;
            int bar = Math.max(1, (int) (27.0 * sample.count() / maximum));
            int barWidth = Math.max(1, Math.min(8, (w - 8) / days - 1));
            gui.fill(column, y + 31 - bar, column + barWidth, y + 31, EMERALD);
        }
    }
    private String fit(String string, int pixels) {
        if (pixels <= 0) return "";
        return font.width(string) <= pixels ? string : font.plainSubstrByWidth(string, Math.max(0, pixels - font.width("…"))) + "…";
    }

    private final class PrintedButton extends Button {
        private final String label;
        private final ItemStack icon;
        private final String summary;
        private final boolean selected;
        private boolean card, muted;
        private float progress = -1;
        private String portrait, deaths, diagnostic;

        PrintedButton(int x, int y, int w, int h, String narration, String label, ItemStack icon,
                      String summary, boolean selected, Runnable action) {
            super(x, y, w, h, Component.literal(narration), button -> { if (action != null) action.run(); }, DEFAULT_NARRATION);
            this.label = label;
            this.icon = icon;
            this.summary = summary;
            this.selected = selected;
        }

        @Override protected void extractContents(GuiGraphicsExtractor gui) {
            int x = getX(), y = getY(), w = getWidth(), h = getHeight();
            boolean tabButton = y < top;
            int edge = selected ? tabButton ? Theme.current().metal : Theme.current().highlight : (isHovered() || isFocused()) ? BEVEL : 0xFF3D4753;
            int face = selected ? Theme.current().selected : card ? Theme.current().slot : Theme.current().surface;
            bevel(gui, x, y, w, h, face, edge);
            if (tabButton && selected) gui.fill(x + w / 2 - 5, y + h - 1, x + w / 2 + 5, y + h + 3, COPPER);
            if (isFocused() || card && isHovered()) corners(gui, x, y, w, h);
            int size = tabButton ? 20 : deaths != null ? 24 : card && h >= 34 ? 27 : card ? 22 : 16;
            int ix = tabButton ? x + (w - size) / 2 : x + 5;
            int iy = y + (h - size) / 2;
            int tx = x + 5;
            if (portrait != null) {
                if (portrait.equals("block")) Portraits.silhouette(gui, portrait, ix, iy, size);
                else portraits.draw(gui, portrait, ix, iy, size);
                tx = ix + size + 5;
            } else if (!icon.isEmpty()) {
                smallItem(gui, icon, ix, iy, size);
                tx = ix + size + 5;
            }
            if (tabButton) return;
            int space = x + w - tx - 4;
            if (summary.isEmpty()) {
                if (label.equals("×") || label.equals("↻")) glyph(gui, x + w / 2, y + h / 2, label.equals("×"));
                else gui.text(font, fit(label, space), tx, y + (h - font.lineHeight) / 2, INK, false);
            } else {
                int ty = y + (h - 20) / 2;
                if (card && h >= 32 && font.width(label) > space && space > 18) {
                    String first = font.plainSubstrByWidth(label, space);
                    int wordEnd = label.length() > first.length() && !Character.isWhitespace(label.charAt(first.length()))
                        ? first.lastIndexOf(' ') : first.length();
                    if (wordEnd > 0) first = first.substring(0, wordEnd);
                    ty = y + (h - 28) / 2;
                    gui.text(font, first, tx, ty, INK, true);
                    gui.text(font, fit(label.substring(first.length()).stripLeading(), space), tx, ty + 9, INK, true);
                    ty += 9;
                } else gui.text(font, fit(label, space), tx, ty, INK, true);
                if (deaths != null) {
                    int half = space / 2;
                    smallItem(gui, stack("minecraft:iron_sword"), tx, ty + 10, 10);
                    gui.text(font, compactCount(summary, half - 10), tx + 10, ty + 11, POSITIVE, false);
                    skull(gui, tx + half + 1, ty + 11);
                    gui.text(font, compactCount(deaths, space - half - 10), tx + half + 10, ty + 11, DANGER, false);
                } else gui.text(font, fit(summary, space), tx, ty + 11, muted ? MUTED : POSITIVE, false);
            }
            if (progress >= 0) {
                int end = x + w - 6, start = tx;
                gui.fill(start, y + h - 5, end, y + h - 3, SPRUCE);
                gui.fill(start, y + h - 5, start + (int) ((end - start) * progress), y + h - 3, POSITIVE);
            }
            if (card && isHovered() && minecraft.options.advancedItemTooltips && diagnostic != null)
                gui.setTooltipForNextFrame(Component.literal(diagnostic), gui.mouseX(), gui.mouseY());
        }

        private void glyph(GuiGraphicsExtractor gui, int x, int y, boolean cross) {
            if (cross) {
                for (int i = -2; i <= 2; i++) {
                    gui.fill(x + i, y + i, x + i + 1, y + i + 1, MUTED);
                    gui.fill(x + i, y - i, x + i + 1, y - i + 1, MUTED);
                }
            } else {
                gui.fill(x - 3, y - 4, x + 2, y - 3, INK);
                gui.fill(x - 4, y - 3, x - 3, y, INK);
                gui.fill(x + 2, y - 3, x + 4, y - 1, INK);
                gui.fill(x + 1, y - 2, x + 5, y - 1, INK);
                gui.fill(x - 1, y + 3, x + 4, y + 4, INK);
                gui.fill(x + 4, y, x + 5, y + 3, INK);
                gui.fill(x - 4, y + 1, x - 1, y + 2, INK);
                gui.fill(x - 4, y + 2, x - 2, y + 3, INK);
            }
        }

        private String compactCount(String value, int pixels) {
            if (font.width(value) <= pixels) return value;
            try {
                long number = Long.parseLong(value.replaceAll("[^0-9]", ""));
                return fit(number >= 1_000_000 ? (number / 1_000_000) + "m" : number >= 1000 ? (number / 1000) + "k" : value, pixels);
            } catch (NumberFormatException invalid) {
                return fit(value, pixels);
            }
        }

        private void corners(GuiGraphicsExtractor gui, int x, int y, int w, int h) {
            for (int dx : new int[]{1, w - 5}) for (int dy : new int[]{1, h - 3})
                gui.fill(x + dx, y + dy, x + dx + 4, y + dy + 1, GOLD);
            for (int dx : new int[]{1, w - 2}) for (int dy : new int[]{1, h - 5})
                gui.fill(x + dx, y + dy, x + dx + 1, y + dy + 4, GOLD);
        }
    }
}









