package dev.raze.client.mc;

import dev.raze.client.RazeClient;
import dev.raze.client.core.Config;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

public final class ProfilesScreen extends Screen {
    private interface Action { void run(Config c, String name) throws Exception; }
    private TextFieldWidget name;
    private String message = "Temas ficam em config/razeclient/themes";

    ProfilesScreen() { super(Text.literal("Perfis Raze")); }

    @Override
    protected void init() {
        String previous = name == null ? RazeClient.CONFIG.profile() : name.getText();
        name = new TextFieldWidget(textRenderer, width / 2 - 100, 30, 200, 18, Text.literal("Nome"));
        name.setMaxLength(24);
        name.setText(previous);
        addDrawableChild(name);
        button("Criar / duplicar", 0, (c, n) -> c.saveAs(n));
        button("Carregar", 1, (c, n) -> {
            if (!c.profiles().contains(n)) throw new IllegalArgumentException("Perfil não encontrado");
            c.save();
            c.load(n);
        });
        button("Excluir", 2, (c, n) -> c.delete(n));
        button("Exportar tema", 3, (c, n) -> c.exportTheme(n));
        button("Importar tema", 4, (c, n) -> c.importTheme(n));
        try {
            int i = 0;
            for (String p : RazeClient.CONFIG.profiles()) {
                if (i == 6) break;
                addDrawableChild(ButtonWidget.builder(Text.literal(p), b -> name.setText(p))
                    .dimensions(width / 2 + 5, 56 + i++ * 22, 95, 20).build());
            }
        } catch (java.io.IOException e) { message = e.getMessage(); }
    }

    private void button(String label, int index, Action action) {
        addDrawableChild(ButtonWidget.builder(Text.literal(label), b -> {
            try {
                action.run(RazeClient.CONFIG, name.getText().trim());
                RazeClient.save();
                message = "Feito: " + label;
                clearAndInit();
            } catch (Exception e) { message = String.valueOf(e.getMessage()); }
        }).dimensions(width / 2 - 100, 56 + index * 22, 100, 20).build());
    }

    @Override
    public void render(DrawContext g, int mouseX, int mouseY, float delta) {
        super.render(g, mouseX, mouseY, delta);
        g.drawCenteredTextWithShadow(textRenderer, "Perfil atual: " + RazeClient.CONFIG.profile(), width / 2, 14, 0xFFFFFFFF);
        g.drawCenteredTextWithShadow(textRenderer, message, width / 2, height - 20, 0xFFCCCCCC);
    }
    @Override
    public void close() { client.setScreen(new ClickGui()); }
}
