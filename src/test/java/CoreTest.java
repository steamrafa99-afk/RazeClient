import dev.raze.client.core.*;
import dev.raze.client.core.Module;
import java.nio.file.*;

/** Teste sem Minecraft: java -ea CoreTest (precisa apenas do Gson). */
public class CoreTest {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("raze");
        Config c = new Config(dir, new Modules());
        c.start();
        Module fps = c.modules.get("fps");
        fps.enabled = true; fps.x = 50;
        c.modules.get("autoclicker").setting("CPS").set(99);
        c.look.theme = 6;
        c.save();

        Config again = new Config(dir, new Modules());
        again.start();
        check(again.modules.get("fps").enabled && again.modules.get("fps").x == 50, "persistência");
        check(again.modules.get("autoclicker").setting("CPS").get() == 15, "limite de CPS");
        check(again.look.theme == 6, "tema");

        again.saveAs("PvP");
        again.modules.get("fps").enabled = false;
        again.save();
        again.load("Default");
        check(again.modules.get("fps").enabled, "perfis independentes");
        check(again.profiles().equals(java.util.List.of("Default", "PvP")), "lista");
        again.delete("PvP");
        check(again.profiles().size() == 1, "excluir");
        fails(() -> again.load("../x"), "nome malicioso");

        again.exportTheme("meu");
        again.look.theme = 0;
        again.importTheme("meu");
        check(again.look.theme == 6, "importar tema");
        Files.writeString(again.themesDir().resolve("ruim.raze-theme"), "{}");
        fails(() -> again.importTheme("ruim"), "tema inválido");

        Files.writeString(dir.resolve("profiles/Default.json"), "lixo");
        again.load("Default");
        check(!again.modules.get("fps").enabled, "arquivo corrompido");

        CpsCounter cps = new CpsCounter();
        cps.click(0); cps.click(500);
        check(cps.get(999) == 2 && cps.get(1000) == 1 && cps.get(2000) == 0, "cps");
        Modules m = new Modules();
        check(Presets.current(m).equals("Desligado"), "padrão sem otimização");
        for (Presets.Preset p : Presets.ALL) { Presets.apply(p, m); check(Presets.current(m).equals(p.name()), "preset " + p.name()); }
        m.get("particlecontrol").setting("Densidade").set(70);
        check(Presets.current(m).equals("Custom"), "custom");

        ParticleBudget b = new ParticleBudget();
        int made = 0;
        for (int i = 0; i < 100; i++) if (b.allow(ParticleBudget.Kind.NORMAL, 0.3, 1000, 0, false)) made++;
        check(made >= 29 && made <= 31, "densidade " + made);
        b.tick();
        made = 0;
        for (int i = 0; i < 100; i++) if (b.allow(ParticleBudget.Kind.NORMAL, 1, 40, 0, false)) made++;
        check(made == 40, "limite por tick");
        b.tick();
        check(!b.allow(ParticleBudget.Kind.EXPLOSION, 1, 40, 2, false) && !b.allow(ParticleBudget.Kind.SMOKE, 1, 40, 0, true), "ocultar");

        AdaptiveQuality q = new AdaptiveQuality();
        for (int i = 0; i < 30; i++) q.update(50, 120);
        check(Math.abs(q.quality() - 0.2) < 1e-9, "piso");
        q.update(200, 120); q.update(200, 120);
        check(Math.abs(q.quality() - 0.2) < 1e-9, "só sobe após estabilizar");
        for (int i = 0; i < 40; i++) q.update(200, 120);
        check(q.quality() == 1, "recupera");

        FrameStats f = new FrameStats();
        long t = 1;
        f.frame(t);
        for (int i = 0; i < 1000; i++) f.frame(t += i % 100 == 0 ? 50_000_000L : 5_000_000L);
        f.compute();
        check(Math.abs(f.low1 - 20) < 0.5 && f.averageFps > 180 && f.stutters == 10, "frame stats " + f.low1 + " " + f.stutters);
        Themes.Look look = new Themes.Look();
        look.blur = 99; look.spacing = 0; look.animationSpeed = -1; look.sanitize();
        check(look.blur == 10 && look.spacing == 2 && look.animationSpeed == 0, "limites visuais");
        Config favorites = new Config(Files.createTempDirectory("fav"), new Modules());
        favorites.start();
        favorites.modules.get("totemcounter").favorite = true;
        favorites.save();
        Config reloaded = new Config(favorites.themesDir().getParent(), new Modules());
        reloaded.start();
        check(reloaded.modules.get("totemcounter").favorite && !reloaded.modules.get("fps").favorite, "favoritos");
        System.out.println("CoreTest OK");
    }
    interface Action { void run() throws Exception; }
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    static void fails(Action a, String what) {
        try { a.run(); } catch (Exception e) { return; }
        throw new AssertionError(what);
    }
}
