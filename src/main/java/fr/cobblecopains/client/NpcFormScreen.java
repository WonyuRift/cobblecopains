package fr.cobblecopains.client;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import fr.cobblecopains.npc.NpcLook;
import fr.cobblecopains.npc.NpcProfile;
import fr.cobblecopains.npc.NpcSkin;
import fr.cobblecopains.text.LocalizedText;
import fr.cobblecopains.workshop.WorkshopPayloads;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import static fr.cobblecopains.client.ClientWorkshop.text;

/** Créer ou modifier un PNJ. */
final class NpcFormScreen extends FormScreen {
    private static final int PREVIEW_WIDTH = 84;
    private static final int MIN_PERCENT = Math.round(NpcLook.MIN_SIZE * 100);
    private static final int MAX_PERCENT = Math.round(NpcLook.MAX_SIZE * 100);

    private static final class MemberRow {
        private SuggestBox.Pick species = new SuggestBox.Pick();
        private String level = "5";
    }

    /** Ce que porte le PNJ à un emplacement. */
    private static final class Worn {
        private final SuggestBox.Pick pick;
        /** L'objet de départ, qui peut être enchanté ou teint. */
        private final ItemStack original;

        private Worn(ItemStack item, List<Choice> items) {
            original = item;
            pick = item.isEmpty() ? new SuggestBox.Pick() : SuggestBox.Pick.of(BuiltInRegistries.ITEM.getKey(item.getItem()), items);
        }

        private ItemStack item() {
            return pick.toItem(original);
        }
    }

    private final Optional<ResourceLocation> id;
    private final List<Choice> species = Choice.species();
    private final List<Choice> creatures = Choice.creatures();
    private final List<Choice> items = Choice.items();
    private final Map<EquipmentSlot, Worn> equipment = new EnumMap<>(EquipmentSlot.class);
    private final List<MemberRow> team = new ArrayList<>();
    private final Draft greeting;
    private String name;
    private String playerName = "";
    private byte[] skin = NpcSkin.NONE;
    private boolean slim;
    private boolean skinChanged;
    /** Compte les skins demandés, pour ignorer une réponse arrivée après un autre choix. */
    private int skinRequests;
    private boolean choosingFile;
    /** Vide s'il ressemble à un joueur. */
    private Optional<NpcLook.Kind> kind;
    private SuggestBox.Pick creature = new SuggestBox.Pick();
    private SuggestBox.Pick pokemon = new SuggestBox.Pick();
    private PokemonForm form = PokemonForm.NORMAL;
    private boolean shiny;
    /** L'espèce dont le bouton montre les formes. */
    @Nullable
    private ResourceLocation formsOf;
    @Nullable
    private CycleButton<PokemonForm> formButton;
    private String size;
    @Nullable
    private NpcPreview preview;

    /** @param entry rien pour un nouveau PNJ */
    NpcFormScreen(Screen parent, @Nullable WorkshopPayloads.NpcEntry entry) {
        super(entry == null ? text("new_npc") : text("edit", entry.name()), parent, List.of(text("tab.general"), text("tab.look"), text("tab.equipment"), text("tab.team")));
        NpcProfile profile = entry != null ? entry.profile().orElseThrow()
                : new NpcProfile("", LocalizedText.EMPTY, List.of(), false, Map.of(), Optional.empty(), 1);
        id = Optional.ofNullable(entry).map(WorkshopPayloads.NpcEntry::id);
        name = profile.name();
        greeting = new Draft(profile.greeting());
        slim = profile.slim();
        size = Integer.toString(Math.round(profile.size() * 100));
        kind = profile.look().map(NpcLook::kind);
        profile.look().ifPresent(this::readLook);
        for (EquipmentSlot slot : NpcProfile.SLOTS) {
            equipment.put(slot, new Worn(profile.equipment().getOrDefault(slot, ItemStack.EMPTY), items));
        }
        for (int i = 0; i < NpcProfile.MAX_TEAM; i++) {
            MemberRow row = new MemberRow();
            if (i < profile.team().size()) {
                row.species = SuggestBox.Pick.of(profile.team().get(i).species(), species);
                row.level = Integer.toString(profile.team().get(i).level());
            }
            team.add(row);
        }
        if (entry != null && entry.hasSkin()) {
            PacketDistributor.sendToServer(new WorkshopPayloads.AskSkin(entry.id()));
        }
    }

    private void readLook(NpcLook look) {
        if (look.kind() == NpcLook.Kind.ENTITY) {
            creature = SuggestBox.Pick.of(look.id(), creatures);
            return;
        }
        pokemon = SuggestBox.Pick.of(look.id(), species);
        formsOf = look.id();
        shiny = look.aspects().contains(NpcLook.SHINY);
        Set<String> aspects = look.aspects().stream().filter(aspect -> !aspect.equals(NpcLook.SHINY)).collect(Collectors.toUnmodifiableSet());
        // Le fichier du PNJ peut demander un détail que le formulaire ne propose pas : il ne faut pas le perdre
        form = forms().stream().filter(known -> known.aspects().equals(aspects)).findFirst()
                .orElseGet(() -> new PokemonForm(Component.literal(String.join(", ", aspects)), aspects));
    }

    @Override
    protected void initTab(int tab) {
        formButton = null;
        addRenderableOnly((graphics, mouseX, mouseY, partialTick) -> {
            if (preview == null) {
                preview = new NpcPreview(skin, profile(List.of()));
            }
            preview.render(graphics, left, top, left + PREVIEW_WIDTH, top + 148, mouseX, mouseY);
        });
        int x = left + PREVIEW_WIDTH + 8;
        switch (tab) {
            case 0 -> initGeneral(x, right - x);
            case 1 -> initLook(x, right - x);
            case 2 -> initEquipment(x, right - x);
            default -> initTeam(x, right - x);
        }
    }

    private void initGeneral(int x, int width) {
        label(text("npc.name"), x, top);
        field(text("npc.name"), x, top + 10, width, NpcProfile.MAX_NAME_LENGTH, name, typed -> name = typed);

        label(text("npc.greeting"), x, top + 30);
        area(text("npc.greeting"), Component.translatable("cobblecopains.npc.greeting"), x, top + 40, width, 104, greeting);
    }

    private void initLook(int x, int width) {
        cycle(text("look"), (Optional<NpcLook.Kind> chosen) -> text("look." + chosen.map(NpcLook.Kind::getSerializedName).orElse("player")),
                List.of(Optional.empty(), Optional.of(NpcLook.Kind.ENTITY), Optional.of(NpcLook.Kind.POKEMON)), kind, x, top, width, chosen -> {
                    kind = chosen;
                    rebuildWidgets();
                });
        switch (kind.orElse(null)) {
            case null -> initSkin(x, width);
            case ENTITY -> {
                label(text("look.entity"), x, top + 26);
                browseBox(text("look.entity_hint"), x, top + 37, width, creatures, creature);
            }
            case POKEMON -> {
                label(text("look.pokemon"), x, top + 26);
                browseBox(text("look.pokemon_hint"), x, top + 37, width - 22, species, pokemon);
                shinyButton(x + width - 18, top + 36, shiny, chosen -> shiny = chosen);
                initForms();
            }
        }

        Component sizeLabel = text("look.size");
        int sizeX = x + font.width(sizeLabel) + 6;
        label(sizeLabel, x, top + 130);
        numberField(sizeLabel, sizeX, top + 126, 30, size, typed -> size = typed);
        addRenderableOnly((graphics, mouseX, mouseY, partialTick) -> {
            if (preview != null && percent() > 0) {
                String height = String.format(Locale.forLanguageTag(ClientWorkshop.language().replace('_', '-')), "%.1f", preview.height() * percent() / 100);
                graphics.drawString(font, text("look.height", height), sizeX + 36, top + 130, 0xA0A0A0);
            }
        });
    }

    /** Un champ de recherche, entre deux boutons pour passer toute la liste en revue. */
    private void browseBox(Component name, int x, int y, int width, List<Choice> choices, SuggestBox.Pick pick) {
        button(Component.literal("<"), x, y - 1, 18, () -> browse(choices, pick, -1));
        suggestBox(name, x + 21, y, width - 42, choices, pick);
        button(Component.literal(">"), x + width - 18, y - 1, 18, () -> browse(choices, pick, 1));
    }

    private void browse(List<Choice> choices, SuggestBox.Pick pick, int step) {
        int current = choices.stream().map(Choice::id).toList().indexOf(pick.id());
        pick.set(choices.get(Math.floorMod(current < 0 && step < 0 ? step : current + step, choices.size())));
        change();
        rebuildWidgets();
    }

    private List<PokemonForm> forms() {
        Species found = pokemon.id() == null ? null : PokemonSpecies.getByIdentifier(pokemon.id());
        return found == null ? List.of(PokemonForm.NORMAL) : PokemonForm.of(found);
    }

    private void initForms() {
        List<PokemonForm> forms = new ArrayList<>(forms());
        if (!forms.contains(form)) {
            forms.add(form);
        }
        int x = left + PREVIEW_WIDTH + 8;
        formButton = cycle(text("look.form"), PokemonForm::name, forms, form, x, top + 58, right - x, chosen -> form = chosen);
        formButton.active = forms.size() > 1;
    }

    @Override
    public void tick() {
        super.tick();
        if (!Objects.equals(formsOf, pokemon.id())) {
            formsOf = pokemon.id();
            form = PokemonForm.NORMAL;
            preview = null;
            // Seulement ce bouton : recréer tout le formulaire ferait sortir du champ où on écrit
            if (formButton != null) {
                removeWidget(formButton);
                initForms();
            }
        }
        if (preview != null) {
            preview.tick();
        }
    }

    private void initSkin(int x, int width) {
        label(text("skin"), x, top + 26);
        EditBox player = field(text("skin.player"), x, top + 37, width - 74, 16, playerName, typed -> playerName = typed);
        player.setHint(text("skin.player").copy().withStyle(ChatFormatting.DARK_GRAY));
        button(text("skin.search"), x + width - 70, top + 36, 70, this::searchPlayer);

        int half = (width - 4) / 2;
        Button file = button(text("skin.file"), x, top + 58, half, this::chooseFile);
        file.setTooltip(Tooltip.create(text("skin.file_tip")));
        CycleButton<Boolean> arms = CycleButton.booleanBuilder(text("skin.slim"), text("skin.wide"))
                .withInitialValue(slim).displayOnlyValue()
                .create(x + half + 4, top + 58, half, 18, text("skin.arms"), (button, value) -> {
                    slim = value;
                    skinChanged();
                });
        arms.active = skin.length > 0;
        addRenderableWidget(arms);
        button(text("skin.remove"), x, top + 80, half, () -> {
            skinRequests++;
            setSkin(NpcSkin.NONE, false);
        }).active = skin.length > 0;
    }

    private void initEquipment(int x, int width) {
        for (int i = 0; i < NpcProfile.SLOTS.size(); i++) {
            EquipmentSlot slot = NpcProfile.SLOTS.get(i);
            Worn worn = equipment.get(slot);
            int y = top + i * 20;
            itemIcon(worn::item, x, y);
            suggestBox(text("equipment." + slot.getName()), x + 20, y, width - 20, choices(slot), worn.pick);
        }
        button(text("equipment.copy"), x, top + 126, width, this::copyOwnEquipment).setTooltip(Tooltip.create(text("equipment.copy_tip")));
    }

    /** On peut tout tenir, et tout poser sur sa tête. Pour le reste, il faut un vêtement. */
    private List<Choice> choices(EquipmentSlot slot) {
        return slot.isArmor() && slot != EquipmentSlot.HEAD
                ? items.stream().filter(choice -> minecraft.player.getEquipmentSlotForItem(choice.icon()) == slot).toList() : items;
    }

    private void copyOwnEquipment() {
        for (EquipmentSlot slot : NpcProfile.SLOTS) {
            equipment.put(slot, new Worn(minecraft.player.getItemBySlot(slot).copyWithCount(1), items));
        }
        change();
        rebuildWidgets();
    }

    private void initTeam(int x, int width) {
        label(text("team"), x, top);
        label(text("team.level"), right - 36, top);
        for (int i = 0; i < team.size(); i++) {
            MemberRow row = team.get(i);
            int y = top + 12 + i * 20;
            suggestBox(text("team.pokemon"), x, y, width - 42, species, row.species);
            numberField(text("team.level"), right - 36, y, 36, row.level, typed -> row.level = typed);
        }
    }

    @Override
    protected void initSaveButtons(int y) {
        saveButton(text("save"), left, y, 86, () -> save(false));
        saveButton(text("save_and_place"), left + 90, y, 136, () -> save(true));
        cancelButton(right - 70, y, 70);
    }

    /** Le PNJ tel qu'il est rempli. Un objet mal écrit n'est pas encore une erreur : il manque, c'est tout. */
    private NpcProfile profile(List<NpcProfile.Member> members) {
        Map<EquipmentSlot, ItemStack> worn = new EnumMap<>(EquipmentSlot.class);
        equipment.forEach((slot, item) -> {
            if (!item.item().isEmpty()) {
                worn.put(slot, item.item());
            }
        });
        return new NpcProfile(name.strip(), greeting.toText(), members, slim, worn, look(), percent() / 100F);
    }

    private Optional<NpcLook> look() {
        return kind.flatMap(chosen -> switch (chosen) {
            case ENTITY -> Optional.ofNullable(creature.id()).map(NpcLook::entity);
            case POKEMON -> Optional.ofNullable(pokemon.id()).map(id -> NpcLook.pokemon(id, aspects()));
        });
    }

    private Set<String> aspects() {
        Set<String> aspects = new HashSet<>(form.aspects());
        if (shiny) {
            aspects.add(NpcLook.SHINY);
        }
        return aspects;
    }

    private int percent() {
        return size.isEmpty() ? 0 : Integer.parseInt(size);
    }

    @Override
    protected void change() {
        super.change();
        preview = null;
    }

    private void save(boolean place) {
        if (kind.isPresent() && look().isEmpty()) {
            SuggestBox.Pick pick = kind.get() == NpcLook.Kind.ENTITY ? creature : pokemon;
            refuse(pick.isEmpty() ? text("error.no_look") : text("error.unknown_look", pick.text()));
            return;
        }
        if (percent() < MIN_PERCENT || percent() > MAX_PERCENT) {
            refuse(text("error.size", MIN_PERCENT, MAX_PERCENT));
            return;
        }
        List<NpcProfile.Member> members = new ArrayList<>();
        for (MemberRow row : team) {
            if (row.species.isUnknown()) {
                refuse(text("error.unknown_species", row.species.text()));
                return;
            }
            if (!row.species.isEmpty()) {
                int level = row.level.isEmpty() ? 0 : Integer.parseInt(row.level);
                if (level < 1 || level > 100) {
                    refuse(text("error.level"));
                    return;
                }
                members.add(new NpcProfile.Member(row.species.id(), level));
            }
        }
        for (Worn worn : equipment.values()) {
            if (worn.pick.isUnknown()) {
                refuse(text("error.unknown_item", worn.pick.text()));
                return;
            }
        }
        WorkshopPayloads.SaveNpc payload = new WorkshopPayloads.SaveNpc(id, profile(members),
                skinChanged ? Optional.of(skin) : Optional.empty(), place);
        submit(() -> {
            if (place) {
                ClientWorkshop.saveAndPlace(payload);
            } else {
                PacketDistributor.sendToServer(payload);
            }
        });
    }

    /** Le skin actuel, envoyé par le serveur. */
    void receiveSkin(ResourceLocation npc, byte[] png) {
        if (id.isPresent() && id.get().equals(npc) && !skinChanged) {
            skin = png;
            preview = null;
            rebuildWidgets();
        }
    }

    private void setSkin(byte[] png, boolean slim) {
        skin = png;
        this.slim = slim;
        skinChanged();
        rebuildWidgets();
    }

    private void skinChanged() {
        skinChanged = true;
        change();
    }

    private void searchPlayer() {
        int request = ++skinRequests;
        String player = playerName.strip();
        inform(text("skin.searching", player));
        SkinImage.ofPlayer(player).whenCompleteAsync((found, problem) -> {
            if (request != skinRequests) {
                return;
            }
            if (problem == null) {
                setSkin(found.png(), found.slim());
                inform(text("skin.found", player));
            } else {
                Throwable cause = problem.getCause() != null ? problem.getCause() : problem;
                refuse(cause instanceof SkinImage.SkinException exception ? exception.reason() : text("skin.download"));
            }
        }, minecraft);
    }

    private void chooseFile() {
        if (choosingFile) {
            return;
        }
        choosingFile = true;
        // Le choix du fichier bloque tout : on le fait à part pour ne pas figer le jeu. macOS le refuse.
        if (Util.getPlatform() == Util.OS.OSX) {
            openFileWindow();
        } else {
            Util.ioPool().execute(this::openFileWindow);
        }
    }

    private void openFileWindow() {
        String chosen;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer filter = stack.pointers(stack.UTF8("*.png"));
            chosen = TinyFileDialogs.tinyfd_openFileDialog("Skin Minecraft (PNG)", null, filter, "PNG", false);
        }
        minecraft.execute(() -> {
            choosingFile = false;
            if (chosen != null) {
                readFile(Path.of(chosen));
            }
        });
    }

    @Override
    public void onFilesDrop(List<Path> files) {
        readFile(files.getFirst());
    }

    private void readFile(Path file) {
        try {
            SkinImage found = SkinImage.read(file);
            skinRequests++;
            setSkin(found.png(), found.slim());
            inform(text("skin.found", file.getFileName().toString()));
        } catch (SkinImage.SkinException exception) {
            refuse(exception.reason());
        }
    }
}
