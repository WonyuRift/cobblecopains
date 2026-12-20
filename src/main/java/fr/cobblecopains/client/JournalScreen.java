package fr.cobblecopains.client;

import fr.cobblecopains.quest.Journal;
import fr.cobblecopains.quest.Quest;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Le journal : les quêtes en cours, celles qui sont terminées, et le groupe. Style neutre, en attendant le sondage.
 * Il ne fait qu'afficher ce que le serveur envoie ({@link Journal}) et lancer les commandes {@code /quetes} et {@code /groupe}.
 */
final class JournalScreen extends Screen {
    private static final int MAX_WIDTH = 420;
    private static final int TOP = 42;
    private static final int LINE_HEIGHT = 10;
    private static final int ICON_SIZE = 12;
    private static final int GRAY = LineList.GRAY;
    private static final int INVITED_SHOWN = 5;
    private static final int PADDING = 4;
    private static final int BACKGROUND = 0x90000000;

    private enum Tab {
        ACTIVE, FINISHED, GROUP
    }

    /** Une ligne des détails d'une quête. */
    private record DetailLine(FormattedCharSequence text, int color, ItemStack icon) {
    }

    /** Gardés d'une ouverture à l'autre. */
    private static Tab tab = Tab.ACTIVE;
    @Nullable
    private static ResourceLocation selected;

    private Journal shown = ClientJournal.get();
    private int left;
    private int right;
    @Nullable
    private LineList<ResourceLocation> list;
    private List<DetailLine> details = List.of();
    private int detailsLeft;
    private int detailsScroll;
    private String invitedName = "";
    private final List<Button> inviteButtons = new ArrayList<>();

    JournalScreen() {
        super(text("title"));
    }

    private static Component text(String key, Object... arguments) {
        return Component.translatable("cobblecopains.journal." + key, arguments);
    }

    /** Le serveur a envoyé du nouveau. */
    void refresh() {
        Journal received = ClientJournal.get();
        // Ne pas déranger un joueur qui écrit un nom
        boolean visible = tab != Tab.GROUP || !received.group().equals(shown.group());
        shown = received;
        if (visible) {
            double scroll = list == null ? 0 : list.getScrollAmount();
            int oldDetailsScroll = detailsScroll;
            rebuildWidgets();
            if (list != null) {
                list.setScrollAmount(scroll);
            }
            detailsScroll = oldDetailsScroll;
        }
    }

    @Override
    protected void init() {
        int formWidth = Math.min(width - 16, MAX_WIDTH);
        left = (width - formWidth) / 2;
        right = left + formWidth;
        list = null;
        details = List.of();
        int tabWidth = (formWidth - 8) / 3;
        tabButton(Tab.ACTIVE, text("active", shown.active().size()), left, tabWidth);
        tabButton(Tab.FINISHED, text("finished", shown.finished().size()), left + tabWidth + 4, tabWidth);
        tabButton(Tab.GROUP, text("group", shown.group().members().size()), left + (tabWidth + 4) * 2, tabWidth);

        button(CommonComponents.GUI_DONE, right - 70, height - 22, 70, this::onClose);
        switch (tab) {
            case ACTIVE -> initActive();
            case FINISHED -> initFinished();
            case GROUP -> initGroup();
        }
    }

    private Button button(Component label, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(label, button -> action.run()).bounds(x, y, width, 18).build());
    }

    private void tabButton(Tab target, Component label, int x, int width) {
        button(label, x, 20, width, () -> {
            tab = target;
            detailsScroll = 0;
            rebuildWidgets();
        }).active = tab != target;
    }

    private void initActive() {
        int listWidth = (right - left) * 2 / 5;
        detailsLeft = left + listWidth + PADDING * 2;
        list = list(listWidth);
        for (Journal.Entry entry : shown.active()) {
            Component status = entry.ready() ? entry.see().<Component>map(npc -> Component.translatable("cobblecopains.quest.see", npc)).orElse(entry.giver())
                    : text("given_by", entry.giver());
            boolean tracked = shown.tracked().filter(entry.id()::equals).isPresent();
            list.add(entry.id(), entry.title(), tracked ? QuestHud.TITLE_COLOR : 0xFFFFFF, status, entry.ready() ? QuestHud.DONE_COLOR : GRAY, "");
        }
        Journal.Entry entry = shown.active().stream().filter(found -> found.id().equals(selected)).findFirst()
                .or(ClientJournal::tracked).orElse(shown.active().isEmpty() ? null : shown.active().getFirst());
        if (entry == null) {
            return;
        }
        list.select(entry.id());
        details = describe(entry);

        boolean tracked = shown.tracked().filter(entry.id()::equals).isPresent();
        int y = height - 22;
        button(text(tracked ? "untrack" : "track"), left, y, 92, () -> command(tracked ? "quetes untrack" : "quetes track " + entry.id()));
        button(text("abandon"), left + 96, y, 80, () -> minecraft.setScreen(new ConfirmScreen(confirmed -> {
            minecraft.setScreen(this);
            if (confirmed) {
                command("quetes abandon " + entry.id());
            }
        }, text("confirm_abandon", entry.title()), text("confirm_abandon_details", entry.giver()))));
    }

    private LineList<ResourceLocation> list(int listWidth) {
        return addRenderableWidget(new LineList<>(minecraft, left, TOP, listWidth, bottom() - TOP, quest -> {
            if (tab == Tab.ACTIVE && !quest.equals(selected)) {
                selected = quest;
                detailsScroll = 0;
                refresh();
            }
        }, () -> {
        }));
    }

    private List<DetailLine> describe(Journal.Entry entry) {
        List<DetailLine> lines = new ArrayList<>();
        add(lines, entry.title(), QuestHud.TITLE_COLOR);
        add(lines, text("given_by", entry.giver()), GRAY);
        if (entry.shared()) {
            add(lines, text("shared"), GRAY);
        }
        add(lines, Component.empty(), GRAY);
        add(lines, entry.story(), QuestHud.TEXT_COLOR);
        add(lines, Component.empty(), GRAY);
        for (Journal.Line objective : entry.lines()) {
            add(lines, Component.literal(objective.isDone() ? "✔ " : "- ").append(QuestHud.describe(objective)),
                    objective.isDone() ? QuestHud.DONE_COLOR : 0xFFFFFF);
        }
        entry.see().filter(npc -> entry.ready()).ifPresent(npc ->
                add(lines, Component.translatable("cobblecopains.quest.see", npc), QuestHud.DONE_COLOR));
        if (!entry.rewards().isEmpty()) {
            add(lines, Component.empty(), GRAY);
            add(lines, text("rewards"), GRAY);
            for (Journal.Reward reward : entry.rewards()) {
                for (FormattedCharSequence part : font.split(reward.text(), detailsWidth() - ICON_SIZE - 2)) {
                    lines.add(new DetailLine(part, QuestHud.TEXT_COLOR, reward.icon()));
                }
            }
        }
        return lines;
    }

    private void add(List<DetailLine> lines, Component text, int color) {
        List<FormattedCharSequence> parts = font.split(text, detailsWidth());
        if (parts.isEmpty()) {
            lines.add(new DetailLine(FormattedCharSequence.EMPTY, color, ItemStack.EMPTY));
        }
        parts.forEach(part -> lines.add(new DetailLine(part, color, ItemStack.EMPTY)));
    }

    private int detailsWidth() {
        return right - detailsLeft - 6;
    }

    private int bottom() {
        return height - 28;
    }

    private void initFinished() {
        list = list(right - left);
        shown.finished().forEach(quest -> list.add(quest.id(), quest.title(), 0xFFFFFF, quest.again().orElse(Component.empty()), GRAY, ""));
    }

    private void initGroup() {
        // Dessiné avant les champs et les boutons
        addRenderableOnly((graphics, mouseX, mouseY, partialTick) -> graphics.fill(left - PADDING, TOP, right + PADDING, bottom(), BACKGROUND));
        Journal.Group group = shown.group();
        int y = TOP + PADDING + 12;
        if (group.invitation().isPresent()) {
            button(text("accept"), left, y, 80, () -> command("groupe accept"));
            button(text("decline"), left + 84, y, 80, () -> command("groupe decline"));
            y += 34;
        }
        for (Journal.Member member : group.members()) {
            if (group.leader() && member != group.members().getFirst()) {
                button(Component.literal("X"), left + 130, y + 10, 14, () -> command("groupe kick " + member.name())).setHeight(12);
            }
            y += 13;
        }
        if (!group.members().isEmpty()) {
            button(text("leave"), left, y + 14, 144, () -> command("groupe leave"));
        }

        inviteButtons.clear();
        if (group.members().isEmpty() || group.leader() && group.members().size() < Quest.MAX_GROUP) {
            int x = inviteLeft();
            EditBox name = addRenderableWidget(new EditBox(font, x, TOP + PADDING + 12, right - x, 16, text("invite")));
            name.setHint(text("invite_hint").copy().withStyle(ChatFormatting.DARK_GRAY));
            name.setMaxLength(16);
            name.setValue(invitedName);
            name.setResponder(typed -> {
                invitedName = typed;
                showInvited();
            });
            for (int i = 0; i < INVITED_SHOWN; i++) {
                int index = i;
                inviteButtons.add(button(Component.empty(), x, TOP + PADDING + 32 + i * 20, right - x, () -> command("groupe invite " + invited().get(index))));
            }
            showInvited();
        }
    }

    private int inviteLeft() {
        return left + (right - left) / 2 + 4;
    }

    private void showInvited() {
        List<String> invited = invited();
        for (int i = 0; i < inviteButtons.size(); i++) {
            inviteButtons.get(i).visible = i < invited.size();
            inviteButtons.get(i).setMessage(i < invited.size() ? Component.literal(invited.get(i)) : Component.empty());
        }
    }

    /** Les joueurs connectés qui ne sont pas dans le groupe. */
    private List<String> invited() {
        String typed = invitedName.strip().toLowerCase(Locale.ROOT);
        return minecraft.player.connection.getOnlinePlayers().stream().map(PlayerInfo::getProfile)
                .filter(profile -> !profile.getId().equals(minecraft.player.getUUID())).map(profile -> profile.getName())
                .filter(name -> name.toLowerCase(Locale.ROOT).contains(typed))
                .filter(name -> shown.group().members().stream().noneMatch(member -> member.name().equals(name)))
                .sorted(String.CASE_INSENSITIVE_ORDER).limit(INVITED_SHOWN).toList();
    }

    private void command(String command) {
        minecraft.player.connection.sendCommand(command);
    }

    @Override
    protected void setInitialFocus() {
        // Pas de champ choisi d'avance : la touche du journal doit pouvoir le fermer
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (!(getFocused() instanceof EditBox) && CobblecopainsClient.JOURNAL_KEY.matches(keyCode, scanCode)) {
            onClose();
            return true;
        }
        return super.keyPressed(keyCode, scanCode, modifiers);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (tab == Tab.ACTIVE && mouseX >= detailsLeft) {
            detailsScroll = Mth.clamp(detailsScroll - (int) (scrollY * 2 * LINE_HEIGHT), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    private int maxScroll() {
        return Math.max(details.size() * LINE_HEIGHT + PADDING * 2 - (bottom() - TOP), 0);
    }

    @Override
    public boolean isPauseScreen() {
        // En pause, le serveur du jeu solo ne répondrait pas
        return false;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.render(graphics, mouseX, mouseY, partialTick);
        graphics.drawCenteredString(font, title, width / 2, 7, 0xFFFFFF);
        switch (tab) {
            case ACTIVE -> renderDetails(graphics);
            case FINISHED -> {
                if (shown.finished().isEmpty()) {
                    graphics.drawCenteredString(font, text("nothing_finished"), width / 2, height / 2 - 10, GRAY);
                }
            }
            case GROUP -> renderGroup(graphics);
        }
    }

    private void renderDetails(GuiGraphics graphics) {
        if (details.isEmpty()) {
            graphics.drawCenteredString(font, text("nothing"), width / 2, height / 2 - 10, GRAY);
            return;
        }
        int scroll = Math.min(detailsScroll, maxScroll());
        graphics.fill(detailsLeft - PADDING, TOP, right, bottom(), BACKGROUND);
        graphics.enableScissor(detailsLeft, TOP, right, bottom());
        for (int i = 0; i < details.size(); i++) {
            DetailLine line = details.get(i);
            int y = TOP + PADDING + i * LINE_HEIGHT - scroll;
            int x = detailsLeft;
            if (!line.icon().isEmpty()) {
                SuggestBox.renderIcon(graphics, line.icon(), x - 1, y - 2);
                x += ICON_SIZE + 2;
            }
            graphics.drawString(font, line.text(), x, y, line.color());
        }
        graphics.disableScissor();
        if (maxScroll() > 0) {
            int track = bottom() - TOP;
            int thumb = Math.max(track * track / (track + maxScroll()), 12);
            int y = TOP + (track - thumb) * scroll / maxScroll();
            graphics.fill(right - 2, TOP, right, bottom(), 0x40FFFFFF);
            graphics.fill(right - 2, y, right, y + thumb, 0xA0FFFFFF);
        }
        ClientJournal.find(list.selectedKey()).flatMap(ClientJournal::timeLeft).ifPresent(time -> {
            Component full = text("time_left", time);
            int x = left + 184;
            // Dans une petite fenêtre, il n'y a de la place que pour le temps
            boolean fits = x + font.width(full) < right - 74;
            graphics.drawString(font, fits ? full : time, x, height - 17, QuestHud.TITLE_COLOR);
        });
    }

    private void renderGroup(GuiGraphics graphics) {
        Journal.Group group = shown.group();
        int y = TOP + PADDING;
        if (group.invitation().isPresent()) {
            graphics.drawString(font, text("invited_by", group.invitation().get()), left, y, QuestHud.TITLE_COLOR);
            y += 34;
        }
        graphics.drawString(font, text(group.members().isEmpty() ? "alone" : "members"), left, y, GRAY);
        y += 24;
        for (Journal.Member member : group.members()) {
            Component name = member == group.members().getFirst() ? text("leader", member.name()) : Component.literal(member.name());
            graphics.drawString(font, member.online() ? name : text("offline", name), left, y, member.online() ? 0xFFFFFF : GRAY);
            y += 13;
        }
        if (!inviteButtons.isEmpty()) {
            graphics.drawString(font, text("invite"), inviteLeft(), TOP + PADDING, GRAY);
            if (invited().isEmpty()) {
                graphics.drawString(font, text("nobody"), inviteLeft(), TOP + PADDING + 36, GRAY);
            }
        }
    }
}
