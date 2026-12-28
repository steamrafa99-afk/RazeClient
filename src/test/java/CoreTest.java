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
        System.out.println("CoreTest OK");
    }
    interface Action { void run() throws Exception; }
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }
    static void fails(Action a, String what) {
        try { a.run(); } catch (Exception e) { return; }
        throw new AssertionError(what);
    }
}
