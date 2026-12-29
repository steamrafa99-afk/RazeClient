# Só no CI, depois do build: abre a ClickGUI na tela inicial para o teste.
p = 'src/main/java/dev/raze/client/RazeClient.java'
s = open(p).read()
hook = """int[] ticks = { 0 };
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getOverlay() != null) return;
            if (++ticks[0] == 60) {
                for (String id : new String[] { "fps", "cps", "fullbright", "togglesprint" }) MODULES.get(id).enabled = true;
                client.setScreen(new ClickGui());
            }
            if (ticks[0] == 140 && client.currentScreen instanceof ClickGui) {
                net.minecraft.client.util.ScreenshotRecorder.saveScreenshot(client.runDirectory, client.getFramebuffer(), t -> {});
                System.out.println("RAZE_GUI_OPEN");
            }
        });
        CONFIG.start();"""
assert 'CONFIG.start();' in s
open(p, 'w').write(s.replace('CONFIG.start();', hook, 1))
g = 'src/main/java/dev/raze/client/mc/ClickGui.java'
s = open(g).read()
s = s.replace('private Module expanded, binding;', 'private Module expanded = RazeClient.MODULES.get("autoclicker"), binding;')
open(g, 'w').write(s)
