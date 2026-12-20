package fr.cobblecopains.client;

import fr.cobblecopains.workshop.WorkshopPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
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

    /** Un PNJ ou une quête de la liste. */
    private record Element(ResourceLocation id, Component name, boolean editable) {
    }

    private final WorkshopPayloads.Open content;
    private LineList<Element> list;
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

    /** Choisit dans la liste ce qui vient d'être créé. */
    void selectNew(WorkshopScreen before) {
        List<ResourceLocation> known = before.shownIds();
        shownIds().stream().filter(id -> !known.contains(id)).findFirst().ifPresent(id -> lastSelected = id);
    }

    private List<ResourceLocation> shownIds() {
        return showQuests ? content.quests().stream().map(WorkshopPayloads.QuestEntry::id).toList()
                : content.npcs().stream().map(WorkshopPayloads.NpcEntry::id).toList();
    }

    @Override
    protected void init() {
        int barWidth = Math.min(width - 16, MAX_WIDTH);
        int left = (width - barWidth) / 2;
        int half = (barWidth - 4) / 2;
        button(text("npcs", content.npcs().size()), left, 20, half, () -> show(false)).active = showQuests;
        button(text("quests", content.quests().size()), left + half + 4, 20, half, () -> show(true)).active = !showQuests;

        list = addRenderableWidget(new LineList<>(minecraft, left, 42, barWidth, height - 42 - 48, this::onSelected, this::edit));
        if (showQuests) {
            content.quests().forEach(entry -> add(new Element(entry.id(), title(entry), entry.editable()),
                    entry.editable() ? text("given_by", npcName(entry.quest().npc())) : text("from_mod")));
        } else {
            content.npcs().forEach(entry -> add(new Element(entry.id(), entry.name(), entry.profile().isPresent()),
                    entry.profile().isPresent() ? text("quests_given", questsOf(entry.id())) : text("from_mod")));
        }

        int quarter = (barWidth - 12) / 4;
        int y = height - 22;
        button(text("new"), left, y, quarter, this::create);
        edit = button(text("modify"), left + quarter + 4, y, quarter, this::edit);
        use = button(text(showQuests ? "try" : "place"), left + (quarter + 4) * 2, y, quarter, this::use);
        use.setTooltip(Tooltip.create(text(showQuests ? "try_tip" : "place_tip")));
        delete = button(text("delete"), left + (quarter + 4) * 3, y, quarter, this::delete);
        onSelected(null);
        list.children().stream().filter(line -> line.key().id().equals(lastSelected)).findFirst().ifPresent(list::setSelected);
    }

    private void add(Element element, Component details) {
        list.add(element, element.name, element.editable ? 0xFFFFFF : 0xB0B0B0, details, LineList.GRAY, element.id.getPath());
    }

    private Button button(Component label, int x, int y, int width, Runnable action) {
        return addRenderableWidget(Button.builder(label, button -> action.run()).bounds(x, y, width, 18).build());
    }

    private void show(boolean quests) {
        showQuests = quests;
        message = null;
        rebuildWidgets();
    }

    private void onSelected(@Nullable Element element) {
        edit.active = element != null && element.editable;
        delete.active = element != null && element.editable;
        // Une quête du mod peut être essayée. Un PNJ du mod se place avec /spawnnpc.
        use.active = element != null && (element.editable || showQuests);
        if (element != null) {
            lastSelected = element.id;
        }
    }

    private void create() {
        minecraft.setScreen(showQuests ? questForm(null) : new NpcFormScreen(this, null));
    }

    private void edit() {
        Element selected = list.selectedKey();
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
        Element selected = list.selectedKey();
        if (selected != null && showQuests) {
            minecraft.setScreen(null);
            minecraft.player.connection.sendCommand("quetes start " + selected.id);
        } else if (selected != null) {
            ClientWorkshop.place(selected.id);
        }
    }

    private void delete() {
        Element selected = list.selectedKey();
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
}
