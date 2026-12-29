# Só no CI, depois do build: abre o menu e publica posições e estado para o teste com mouse.
def sub(p, a, b):
    s = open(p).read()
    assert a in s, a
    open(p, 'w').write(s.replace(a, b, 1))

sub('src/main/java/dev/raze/client/RazeClient.java', 'CONFIG.start();', """int[] ticks = { 0 };
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.getOverlay() != null) return;
            if (++ticks[0] == 60) {
                for (String id : new String[] { "cps", "fullbright", "togglesprint" }) MODULES.get(id).enabled = true;
                client.setScreen(new ClickGui());
            }
            if (ticks[0] < 90 || ticks[0] % 5 != 0) return;
            if (!(client.currentScreen instanceof ClickGui gui)) { System.out.println("RAZE_CLOSED"); return; }
            System.out.println("RAZE_STATE " + gui.state() + " fps=" + MODULES.get("fps").enabled + " fav=" + MODULES.get("fps").favorite
                + " mao=" + MODULES.get("viewmodel").setting("Mao principal").on() + " escala=" + MODULES.get("viewmodel").setting("Escala").display()
                + " tema=" + CONFIG.look.theme + " ");
            for (String id : new String[] { "tab:1", "tab:4", "card:fps", "fav:fps", "card:viewmodel", "row:viewmodel.Mao principal",
                    "row:viewmodel.Escala", "tool:palette", "row:theme", "opt:theme:1" }) {
                int[] at = gui.locate(id);
                if (at != null) System.out.println("RAZE_AT|" + id + "|" + at[0] + "|" + at[1] + "|");
            }
        });
        CONFIG.start();""")
sub('src/main/java/dev/raze/client/mc/ClickGui.java', '    // ---------- entrada ----------', """    public String state() { return "tab=" + tab + " sheet=" + sheetOpen + " busca=" + search + "."; }
    public int[] locate(String id) {
        double f = k * client.getWindow().getScaleFactor();
        for (Zone z : zones) if (z.id.equals(id)) return new int[] { (int) ((z.x + z.w / 2) * f), (int) ((z.y + z.h / 2) * f) };
        return null;
    }
    // ---------- entrada ----------""")
