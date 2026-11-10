package dev.xpchurch.divinedailies.ui;

import dev.xpchurch.divinedailies.DivineDailiesPlugin;
import dev.xpchurch.divinedailies.model.Group;
import dev.xpchurch.divinedailies.model.PlayerData;
import dev.xpchurch.divinedailies.service.Session;
import dev.xpchurch.divinedailies.service.VerseService;
import net.kyori.adventure.inventory.Book;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.event.ClickEvent;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.entity.Player;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Verse of the day (spec §6.2). Java: a written book whose last page has clickable controls
 * (they run hidden /dailies verse subcommands, which reopen it). Bedrock with Floodgate: a form.
 */
public final class VerseView {
    /** Characters of verse text per book page; books show about 14 short lines. */
    private static final int PAGE_CHARS = 190;

    public enum Action { OPEN, PREVIOUS, NEXT, TODAY, SCRIPTURE }

    private final DivineDailiesPlugin plugin;

    public VerseView(DivineDailiesPlugin plugin) {
        this.plugin = plugin;
    }

    /** Opens the verse view at {@code daysBack} days before the player's open day. */
    public void open(Player player, int daysBack) {
        Session s = plugin.activity().session(player);
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        plugin.checklist().ensurePeriods(player, data);
        s.verseDaysBack = daysBack;
        s.verseOpenDay = plugin.checklist().openDay(data);
        show(player, data, s);
    }

    /** A control was used: move, mark SCRIPTURE, then show the view again. */
    public void act(Player player, Action action) {
        Session s = plugin.activity().session(player);
        PlayerData data = plugin.data().get(player);
        if (data == null) return;
        plugin.checklist().ensurePeriods(player, data);
        LocalDate openDay = plugin.checklist().openDay(data);
        // The open day moved while they were reading: keep showing the same date.
        if (s.verseOpenDay != null) s.verseDaysBack = VerseService.adjustDaysBack(s.verseDaysBack, s.verseOpenDay, openDay);
        s.verseOpenDay = openDay;
        VerseService.View view = plugin.verseData().view(openDay, s.verseDaysBack);
        switch (action) {
            case PREVIOUS -> { if (view.canGoBack()) s.verseDaysBack++; }
            case NEXT -> s.verseDaysBack = Math.max(0, s.verseDaysBack - 1);
            case TODAY -> s.verseDaysBack = 0;
            case SCRIPTURE -> {
                // Only today's verse can check SCRIPTURE off.
                if (view.isToday()) {
                    plugin.checklist().setHabit(player, data, Group.DAILY, "scripture", !data.isChecked(Group.DAILY, "scripture"));
                }
            }
            case OPEN -> s.verseDaysBack = 0;
        }
        show(player, data, s);
    }

    private void show(Player player, PlayerData data, Session s) {
        VerseService.View view = plugin.verseData().view(s.verseOpenDay, s.verseDaysBack);
        boolean scripture = data.isChecked(Group.DAILY, "scripture");
        if (plugin.bedrock().isBedrock(player)) {
            showForm(player, view, scripture, s);
        } else {
            player.openBook(book(view, scripture));
        }
    }

    // Java ------------------------------------------------------------------------------------

    private Book book(VerseService.View view, boolean scripture) {
        VerseService service = plugin.verseData();
        List<Component> pages = new ArrayList<>();
        List<String> chunks = chunk(view.text(), PAGE_CHARS);
        for (int i = 0; i < chunks.size(); i++) {
            TextComponent.Builder page = Component.text();
            if (i == 0) {
                page.append(Component.text(view.heading(), NamedTextColor.DARK_GREEN, TextDecoration.BOLD)).appendNewline();
                if (!view.reference().isEmpty()) {
                    page.append(Component.text(view.reference(), NamedTextColor.BLACK, TextDecoration.BOLD)).appendNewline();
                }
                page.appendNewline();
            }
            page.append(Component.text(chunks.get(i), NamedTextColor.BLACK));
            pages.add(page.build());
        }

        TextComponent.Builder last = Component.text();
        last.append(Component.text(service.source(), NamedTextColor.DARK_GRAY)).appendNewline();
        last.append(Component.text(service.linkLabel(), NamedTextColor.BLUE, TextDecoration.UNDERLINED)
                .clickEvent(ClickEvent.openUrl(service.link()))).appendNewline().appendNewline();
        if (view.isToday()) {
            String mark = scripture ? plugin.config().checkedMark() : plugin.config().uncheckedMark();
            last.append(control("[" + mark + "] Mark SCRIPTURE done for today", "scripture", true)).appendNewline().appendNewline();
        }
        last.append(control("< PREVIOUS", "prev", view.canGoBack())).appendNewline();
        last.append(control("TODAY", "today", !view.isToday())).appendNewline();
        last.append(control("NEXT >", "next", view.canGoForward()));
        pages.add(last.build());

        return Book.book(Component.text("Verse of the Day"), Component.text("Divine Dailies"), pages);
    }

    /** A clickable line, or a grey one when it can't be used right now. */
    private static Component control(String label, String subcommand, boolean enabled) {
        if (!enabled) return Component.text(label, NamedTextColor.GRAY);
        return Component.text(label, NamedTextColor.DARK_GREEN, TextDecoration.BOLD)
                .clickEvent(ClickEvent.runCommand("/dailies verse " + subcommand));
    }

    /** Splits text at spaces into pieces of at most {@code size} characters. */
    static List<String> chunk(String text, int size) {
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String word : text.split(" ")) {
            if (!current.isEmpty() && current.length() + 1 + word.length() > size) {
                chunks.add(current.toString());
                current.setLength(0);
            }
            if (!current.isEmpty()) current.append(' ');
            current.append(word);
        }
        if (!current.isEmpty() || chunks.isEmpty()) chunks.add(current.toString());
        return chunks;
    }

    // Bedrock -----------------------------------------------------------------------------------

    private void showForm(Player player, VerseService.View view, boolean scripture, Session s) {
        VerseService service = plugin.verseData();
        String content = (view.reference().isEmpty() ? "" : view.reference() + "\n\n") + view.text()
                + "\n\n" + service.source() + "\n" + service.linkLabel();
        List<String> buttons = new ArrayList<>();
        List<Action> actions = new ArrayList<>();
        if (view.isToday()) {
            buttons.add("[" + (scripture ? "X" : " ") + "] Mark SCRIPTURE done for today");
            actions.add(Action.SCRIPTURE);
        }
        if (view.canGoBack()) { buttons.add("< PREVIOUS"); actions.add(Action.PREVIOUS); }
        if (view.canGoForward()) { buttons.add("NEXT >"); actions.add(Action.NEXT); }
        if (!view.isToday()) { buttons.add("TODAY"); actions.add(Action.TODAY); }
        buttons.add("CLOSE");
        s.otherFormOpen = true;
        plugin.bedrock().showButtons(player, view.heading(), content, buttons,
                index -> {
                    s.otherFormOpen = false;
                    if (index >= 0 && index < actions.size()) act(player, actions.get(index));
                },
                () -> s.otherFormOpen = false);
    }
}
