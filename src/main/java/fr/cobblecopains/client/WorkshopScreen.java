package fr.cobblecopains.client;

import fr.cobblecopains.workshop.WorkshopPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Optional;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** L'accueil de l'atelier : la liste des PNJ et celle des quêtes. */
final class WorkshopScreen extends Screen {
    private static final int MAX_WIDTH = 420;
    /** Gardé d'une ouverture à l'autre. */
    private static boolean showQuests;
    @Nullable
    private static ResourceLocation lastSelected;

    private final WorkshopPayloads.Open content;
    private EntryList list;
    private Button edit;
    private Button use;
    private Button delete;
    @Nullable
    private Component message;

    WorkshopScreen(WorkshopPayloads.Open content) {
        super(text("title"));
        this.content = content;
        message = content.message().<Component>map(done -> done.copy().withStyle(ChatFormatting.GREEN)).orElse(null);
    }

    /** Le titre dans la langue du jeu, ou celui des fichiers de langue pour une quête du mod. */
    static Component title(WorkshopPayloads.QuestEntry entry) {
        return entry.quest().texts().<Component>map(texts -> Component.literal(texts.title().get(ClientWorkshop.language())))
                .orElseGet(() -> Component.translatable(Util.makeDescriptionId("quest", entry.id()) + ".title"));
    }

    Optional<Screen> npcForm(ResourceLocation npc) {
        return content.npcs().stream().filter(entry -> entry.id().equals(npc) && entry.profile().isPresent())
                .findFirst().map(entry -> new NpcFormScreen(this, entry));
    }

    @Override
    protected void init() {
        int barWidth = Math.min(width - 16, MAX_WIDTH);
        int left = (width - barWidth) / 2;
        int half = (barWidth - 4) / 2;
        button(text("npcs", content.npcs().size()), left, 20, half, () -> show(false)).active = showQuests;
        button(text("quests", content.quests().size()), left + half + 4, 20, half, () -> show(true)).active = !showQuests;

        list = new EntryList(minecraft, barWidth, height - 42 - 48, 42);
        list.setX(left);
        addRenderableWidget(list);
        if (showQuests) {
            content.quests().forEach(entry -> list.add(new Row(entry.id(), title(entry),
                    entry.editable() ? text("given_by", npcName(entry.quest().npc())) : text("from_mod"), entry.editable())));
        } else {
            content.npcs().forEach(entry -> list.add(new Row(entry.id(), entry.name(),
                    entry.profile().isPresent() ? text("quests_given", questsOf(entry.id())) : text("from_mod"),
                    entry.profile().isPresent())));
        }

        int quarter = (barWidth - 12) / 4;
        int y = height - 22;
        button(text("new"), left, y, quarter, this::create);
        edit = button(text("modify"), left + quarter + 4, y, quarter, this::edit);
        use = button(text(showQuests ? "try" : "place"), left + (quarter + 4) * 2, y, quarter, this::use);
        use.setTooltip(Tooltip.create(text(showQuests ? "try_tip" : "place_tip")));
        delete = button(text("delete"), left + (quarter + 4) * 3, y, quarter, this::delete);
        onSelected(null);
        list.children().stream().filter(row -> row.id.equals(lastSelected)).findFirst().ifPresent(list::setSelected);
    }

    private Button button(Component label, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(label, button -> action.run()).bounds(x, y, width, 18).build());
    }

    private void show(boolean quests) {
        showQuests = quests;
        message = null;
        rebuildWidgets();
    }

    private void onSelected(@Nullable Row row) {
        edit.active = row != null && row.editable;
        delete.active = row != null && row.editable;
        // Une quête du mod peut être essayée. Un PNJ du mod se place avec /spawnnpc.
        use.active = row != null && (row.editable || showQuests);
    }

    private void create() {
        minecraft.setScreen(showQuests ? questForm(null) : new NpcFormScreen(this, null));
    }

    private void edit() {
        Row selected = list.getSelected();
        if (selected == null || !selected.editable) {
            return;
        }
        if (showQuests) {
            content.quests().stream().filter(entry -> entry.id().equals(selected.id)).findFirst()
                    .ifPresent(entry -> minecraft.setScreen(questForm(entry)));
        } else {
            npcForm(selected.id).ifPresent(minecraft::setScreen);
        }
    }

    private void use() {
        Row selected = list.getSelected();
        if (selected != null && showQuests) {
            minecraft.setScreen(null);
            minecraft.player.connection.sendCommand("quetes start " + selected.id);
        } else if (selected != null) {
            ClientWorkshop.place(selected.id);
        }
    }

    private void delete() {
        Row selected = list.getSelected();
        if (selected == null) {
            return;
        }
        boolean npc = !showQuests;
        minecraft.setScreen(new ConfirmScreen(confirmed -> {
            minecraft.setScreen(this);
            if (confirmed) {
                PacketDistributor.sendToServer(new WorkshopPayloads.Delete(npc, selected.id));
            }
        }, text("confirm_delete", selected.name), text(npc ? "confirm_delete_npc" : "confirm_delete_quest")));
    }

    private QuestFormScreen questForm(@Nullable WorkshopPayloads.QuestEntry entry) {
        List<Choice> npcs = content.npcs().stream().map(npc -> Choice.of(npc.id(), npc.name().getString())).toList();
        List<Choice> quests = content.quests().stream().map(quest -> Choice.of(quest.id(), title(quest).getString())).toList();
        return new QuestFormScreen(this, entry, npcs, quests);
    }

    private Component npcName(ResourceLocation npc) {
        return content.npcs().stream().filter(entry -> entry.id().equals(npc)).map(WorkshopPayloads.NpcEntry::name)
                .findFirst().orElse(Component.literal(npc.toString()));
    }

    private long questsOf(ResourceLocation npc) {
        return content.quests().stream().filter(entry -> entry.quest().npc().equals(npc)).count();
    }

    void refuse(Component reason) {
        message = reason.copy().withStyle(ChatFormatting.RED);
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
        if (message != null) {
            List<FormattedCharSequence> lines = font.split(message, Math.min(width - 16, MAX_WIDTH));
            for (int i = 0; i < Math.min(lines.size(), 2); i++) {
                graphics.drawCenteredString(font, lines.get(i), width / 2, height - 44 + i * 10, 0xFFFFFF);
            }
        }
    }

    private final class EntryList extends ObjectSelectionList<Row> {
        private EntryList(Minecraft minecraft, int width, int height, int y) {
            super(minecraft, width, height, y, 26);
        }

        private void add(Row row) {
            addEntry(row);
        }

        @Override
        public void setSelected(@Nullable Row row) {
            super.setSelected(row);
            lastSelected = row != null ? row.id : null;
            onSelected(row);
        }

        @Override
        public int getRowWidth() {
            return width - 20;
        }

        @Override
        protected int getScrollbarPosition() {
            return getRight() - 6;
        }
    }

    private final class Row extends ObjectSelectionList.Entry<Row> {
        private final ResourceLocation id;
        private final Component name;
        private final Component details;
        private final boolean editable;
        private long lastClick;

        private Row(ResourceLocation id, Component name, Component details, boolean editable) {
            this.id = id;
            this.name = name;
            this.details = details;
            this.editable = editable;
        }

        @Override
        public Component getNarration() {
            return name;
        }

        @Override
        public void render(GuiGraphics graphics, int index, int top, int left, int width, int height, int mouseX, int mouseY,
                           boolean hovered, float partialTick) {
            graphics.drawString(font, name, left + 3, top + 2, editable ? 0xFFFFFF : 0xB0B0B0);
            graphics.drawString(font, details, left + 3, top + 12, 0x909090);
            String shortId = id.getPath();
            int idX = left + width - 8 - font.width(shortId);
            if (idX > left + 3 + font.width(name) + 6) {
                graphics.drawString(font, shortId, idX, top + 2, 0x707070);
            }
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (Util.getMillis() - lastClick < 250L) {
                edit();
            }
            lastClick = Util.getMillis();
            return true;
        }
    }
}
