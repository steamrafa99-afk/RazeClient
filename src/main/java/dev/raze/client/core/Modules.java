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

        add("particlecontrol", "Particle Control", Category.PERFORMANCE, "Limita partículas. Totens sempre aparecem.").with(
            Setting.number("Densidade", 100, 10, 100, 10), Setting.number("Max por tick", 600, 50, 2000, 50),
            Setting.mode("Explosoes", "Todas", "Reduzidas", "Nenhuma"), Setting.bool("Ocultar fumaca", false));
        add("entityculling", "Entity Culling", Category.PERFORMANCE, "Não desenha decoração distante. Jogadores, cristais e itens ficam.").with(
            Setting.number("Orbes de XP", 128, 8, 128, 8), Setting.number("Suportes de armadura", 128, 8, 128, 8),
            Setting.number("Molduras", 128, 8, 128, 8), Setting.number("Quadros", 128, 8, 128, 8));
        add("smartfps", "Smart FPS", Category.PERFORMANCE, "Reduz efeitos quando o FPS cai abaixo do alvo.")
            .with(Setting.number("Alvo FPS", 120, 30, 360, 5));
        add("memoryalert", "Memory Alert", Category.PERFORMANCE, "Avisa quando a memória do jogo passa do limite.")
            .with(Setting.number("Limite %", 90, 60, 98, 2));
        hud("frametime", "Frame Time", "Tempo de quadro, 1% low e travadas.", 90, 140);

        add("togglesprint", "Toggle Sprint", Category.UTILITY, "Mantém a corrida ativada.");

        hud("serveraddress", "Server Address", "Endereço do servidor atual.", 90, 16);
        hud("watermark", "Watermark", "Nome do client e FPS.", 180, 4);
        hud("saturation", "Saturation", "Saturação da fome.", 90, 28);
        hud("speed", "Speed", "Sua velocidade horizontal em blocos por segundo.", 90, 40);
        hud("itemcount", "Item Count", "Quantos itens iguais ao da sua mão você tem.", 90, 52);
        hud("totemcounter", "Totem Counter", "Totens no inventário.", 90, 64);
        hud("reach", "Reach Display", "Distância do seu último golpe.", 180, 16);
        add("clearweather", "Clear Weather", Category.VISUALS, "Esconde chuva e trovoada só no seu cliente.");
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
