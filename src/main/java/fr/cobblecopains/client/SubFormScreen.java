package fr.cobblecopains.client;

import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Une partie d'un formulaire, sur son propre écran : une étape, un objectif, une réponse. Elle remplit directement le
 * brouillon du formulaire principal, qui est le seul à enregistrer.
 */
abstract class SubFormScreen extends FormScreen {
    protected static final int REMOVE_WIDTH = 18;
    protected static final int GAP = 4;

    protected SubFormScreen(Component title, FormScreen parent, List<Component> tabs) {
        super(title, parent, tabs);
    }

    @Override
    protected void change() {
        super.change();
        // Le formulaire principal doit demander avant de fermer
        ((FormScreen) parent()).change();
    }

    @Override
    protected void initSaveButtons(int y) {
        button(CommonComponents.GUI_DONE, left, y, 120, this::onClose);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent());
    }
}
