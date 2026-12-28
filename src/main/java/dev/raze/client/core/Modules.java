package dev.raze.client.core;

import dev.raze.client.core.Module.Category;
import java.util.ArrayList;
import java.util.List;

public final class Modules {
    public final List<Module> all = new ArrayList<>();

    public Modules() {
        add("autoclicker", "AutoClicker", Category.COMBAT, "Clica enquanto você segura o ataque. Muitos servidores proíbem.")
            .with(Setting.number("CPS", 8, 1, 15, 1));
        add("hitparticles", "Hit Particles", Category.COMBAT, "Partículas ao atacar.")
            .with(Setting.mode("Tipo", "Critico", "Encantado", "Coracao"), Setting.number("Quantidade", 8, 1, 30, 1));
        add("hitsound", "Hit Sound", Category.COMBAT, "Som ao atacar.").with(Setting.number("Tom", 1.0, 0.5, 2.0, 0.1));
        add("killeffect", "Kill Effect", Category.COMBAT, "Efeito quando um jogador que você atacou morre.")
            .with(Setting.mode("Efeito", "Raio", "Almas", "Explosao", "Coracoes"));

        add("fullbright", "Fullbright", Category.VISUALS, "Visão noturna apenas no seu cliente.");
        add("zoom", "Zoom", Category.VISUALS, "Segure C para aproximar.").with(Setting.number("Fator", 4, 2, 10, 0.5));
        add("lowfire", "Low Fire", Category.VISUALS, "Abaixa o fogo na tela.").with(Setting.number("Altura", 0.3, 0.1, 0.6, 0.05));
        add("viewmodel", "ViewModel", Category.VISUALS, "Posição, escala e rotação dos itens na mão.").with(
            Setting.number("X", 0, -1, 1, 0.05), Setting.number("Y", 0, -1, 1, 0.05), Setting.number("Z", 0, -1, 1, 0.05),
            Setting.number("Escala", 1, 0.3, 2, 0.05), Setting.number("Rotacao", 0, -45, 45, 5),
            Setting.bool("Mao principal", true), Setting.bool("Mao secundaria", true));
        add("rescale", "Raze Rescale", Category.VISUALS, "Estica a imagem para outra proporção.")
            .with(Setting.mode("Proporcao", "4:3", "5:4", "16:9", "16:10", "Custom"), Setting.number("Custom", 1.33, 1, 2.4, 0.01));

        hud("fps", "FPS", "Quadros por segundo.", 4, 4);
        hud("cps", "CPS", "Cliques por segundo.", 4, 16);
        hud("ping", "Ping", "Latência com o servidor.", 4, 28);
        hud("coords", "Coordinates", "Sua posição.", 4, 40);
        hud("clock", "Clock", "Hora do computador.", 4, 52);
        hud("memory", "Memory", "Memória usada pelo jogo.", 4, 64);
        hud("keystrokes", "Keystrokes", "Teclas W A S D e botões do mouse.", 4, 80);
        hud("armor", "Armor HUD", "Armadura e durabilidade.", 4, 145);
        hud("potions", "Potion Effects", "Efeitos ativos.", 90, 4);
        hud("combo", "Combo Counter", "Ataques seguidos sem levar dano.", 90, 80);
        hud("target", "Target HUD", "Vida e distância do último alvo.", 90, 100);

        add("togglesprint", "Toggle Sprint", Category.UTILITY, "Mantém a corrida ativada.");
    }

    private Module add(String id, String name, Category c, String description) {
        Module m = new Module(id, name, c, description, false, 0, 0);
        all.add(m);
        return m;
    }
    private void hud(String id, String name, String description, double x, double y) {
        all.add(new Module(id, name, Category.HUD, description, true, x, y));
    }
    public Module get(String id) {
        for (Module m : all) if (m.id.equals(id)) return m;
        throw new IllegalArgumentException(id);
    }
}
