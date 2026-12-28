package dev.raze.client;

import dev.raze.client.core.Config;
import dev.raze.client.core.Modules;
import dev.raze.client.mc.ClickGui;
import dev.raze.client.mc.Features;
import dev.raze.client.mc.Hud;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Identifier;
import org.lwjgl.glfw.GLFW;

public final class RazeClient implements ClientModInitializer {
    public static final Modules MODULES = new Modules();
    public static final Config CONFIG = new Config(FabricLoader.getInstance().getConfigDir().resolve("razeclient"), MODULES);

    @Override
    public void onInitializeClient() {
        CONFIG.start();
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.razeclient.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, KeyBinding.Category.create(Identifier.of("razeclient", "main"))));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (menu.wasPressed()) if (client.currentScreen == null) client.setScreen(new ClickGui());
            Features.tick(client);
        });
        HudElementRegistry.addLast(Identifier.of("razeclient", "hud"), (context, tickCounter) -> Hud.render(context));
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient()) Features.attack(player, entity);
            return ActionResult.PASS;
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> save());
    }

    public static boolean on(String id) { return MODULES.get(id).enabled; }
    public static double value(String id, String setting) { return MODULES.get(id).setting(setting).get(); }
    public static void save() {
        try { CONFIG.save(); }
        catch (java.io.IOException e) { System.err.println("[RazeClient] não foi possível salvar: " + e.getMessage()); }
    }
}
