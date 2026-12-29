package dev.raze.client.mc;

import dev.raze.client.RazeClient;
import dev.raze.client.core.AdaptiveQuality;
import dev.raze.client.core.CpsCounter;
import dev.raze.client.core.FrameStats;
import dev.raze.client.core.ParticleBudget;
import dev.raze.client.core.Presets;
import dev.raze.client.core.Module;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.particle.ParticleEffect;
import net.minecraft.particle.ParticleType;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.particle.SimpleParticleType;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import org.lwjgl.glfw.GLFW;

public final class Features {
    public static final CpsCounter LEFT = new CpsCounter(), RIGHT = new CpsCounter();
    public static final FrameStats FRAMES = new FrameStats();
    public static final AdaptiveQuality QUALITY = new AdaptiveQuality();
    private static final ParticleBudget BUDGET = new ParticleBudget();
    private static int ticks, entitiesCounting;
    static int entitiesDrawn;
    static LivingEntity target;
    static long lastAttack;
    static int combo;
    static double reach, speed;
    private static double lastX, lastZ;

    private static final Set<String> heldKeys = new HashSet<>();
    private static boolean leftDown, rightDown, addedNightVision;
    private static double clickBudget;

    /** Chamado a cada quadro, para não perder cliques rápidos. */
    static void pollMouse(MinecraftClient mc) {
        long window = mc.getWindow().getHandle(), now = System.currentTimeMillis();
        boolean l = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean r = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        if (mc.currentScreen == null) {
            if (l && !leftDown) LEFT.click(now);
            if (r && !rightDown) RIGHT.click(now);
        }
        leftDown = l;
        rightDown = r;
    }

    /** Início de um novo quadro. */
    static void frame() {
        FRAMES.frame(System.nanoTime());
        entitiesDrawn = entitiesCounting;
        entitiesCounting = 0;
    }

    public static boolean allowParticle(ParticleEffect effect) {
        if (!RazeClient.on("particlecontrol") && !RazeClient.on("smartfps")) return true;
        ParticleType<?> type = effect.getType();
        if (type == ParticleTypes.TOTEM_OF_UNDYING) return true;
        ParticleBudget.Kind kind = type == ParticleTypes.EXPLOSION ? ParticleBudget.Kind.EXPLOSION
            : type == ParticleTypes.EXPLOSION_EMITTER ? ParticleBudget.Kind.EXPLOSION_EMITTER
            : type == ParticleTypes.SMOKE || type == ParticleTypes.LARGE_SMOKE || type == ParticleTypes.POOF ? ParticleBudget.Kind.SMOKE
            : ParticleBudget.Kind.NORMAL;
        boolean manual = RazeClient.on("particlecontrol");
        double density = (manual ? RazeClient.value("particlecontrol", "Densidade") / 100 : 1) * QUALITY.quality();
        return BUDGET.allow(kind, density,
            manual ? (int) RazeClient.value("particlecontrol", "Max por tick") : Integer.MAX_VALUE,
            manual ? (int) RazeClient.value("particlecontrol", "Explosoes") : 0,
            manual && RazeClient.value("particlecontrol", "Ocultar fumaca") != 0);
    }

    /** Só decoração é cortada; jogadores, cristais e itens nunca. */
    public static boolean allowEntity(Entity entity, double x, double y, double z) {
        if (!RazeClient.on("entityculling")) return true;
        EntityType<?> type = entity.getType();
        int group = type == EntityType.EXPERIENCE_ORB ? 0 : type == EntityType.ARMOR_STAND ? 1
            : type == EntityType.ITEM_FRAME || type == EntityType.GLOW_ITEM_FRAME ? 2 : type == EntityType.PAINTING ? 3 : -1;
        if (group < 0) return true;
        double max = RazeClient.value("entityculling", Presets.CULLED[group]) * QUALITY.quality();
        return entity.squaredDistanceTo(x, y, z) <= max * max;
    }

    public static void countEntity() { entitiesCounting++; }

    public static void tick(MinecraftClient mc) {
        BUDGET.tick();
        if (!RazeClient.on("smartfps") || mc.player == null) QUALITY.reset();
        else if (++ticks % 20 == 0 && mc.currentScreen == null && mc.isWindowFocused()) {
            // o limitador de FPS do jogo não pode ser confundido com queda de desempenho
            QUALITY.update(mc.getCurrentFps(), Math.min(RazeClient.value("smartfps", "Alvo FPS"), mc.options.getMaxFps().getValue() - 5));
        }
        if (mc.player == null) { target = null; combo = 0; addedNightVision = false; return; }
        keybinds(mc);
        speed = Math.min(999, Math.hypot(mc.player.getX() - lastX, mc.player.getZ() - lastZ) * 20);
        lastX = mc.player.getX();
        lastZ = mc.player.getZ();
        if (RazeClient.on("clearweather") && mc.world != null) {
            mc.world.setRainGradient(0);
            mc.world.setThunderGradient(0);
        }

        if (RazeClient.on("togglesprint") && mc.currentScreen == null) mc.options.sprintKey.setPressed(true);

        if (RazeClient.on("fullbright")) {
            if (!mc.player.hasStatusEffect(StatusEffects.NIGHT_VISION)) {
                mc.player.addStatusEffect(new StatusEffectInstance(StatusEffects.NIGHT_VISION, -1, 0, false, false, false));
                addedNightVision = true;
            }
        } else if (addedNightVision) {
            mc.player.removeStatusEffect(StatusEffects.NIGHT_VISION);
            addedNightVision = false;
        }

        // Só enquanto o botão físico de ataque está pressionado e sem tela aberta.
        if (RazeClient.on("autoclicker") && mc.currentScreen == null && mc.options.attackKey.isPressed()) {
            clickBudget += RazeClient.value("autoclicker", "CPS") / 20.0;
            while (clickBudget >= 1) {
                clickBudget--;
                KeyBinding.onKeyPressed(InputUtil.fromTranslationKey(mc.options.attackKey.getBoundKeyTranslationKey()));
                LEFT.click(System.currentTimeMillis());
            }
        } else clickBudget = 0;

        if (mc.player.hurtTime > 0) combo = 0;
        if (target != null) {
            long age = System.currentTimeMillis() - lastAttack;
            if (target.isDead() && age < 5000) {
                if (RazeClient.on("killeffect") && target instanceof PlayerEntity) killEffect(mc, target);
                target = null;
            } else if (target.isRemoved() || age > 10000) target = null;
        }
    }

    private static void keybinds(MinecraftClient mc) {
        for (Module m : RazeClient.MODULES.all) {
            if (m.key < 0) continue;
            boolean down = InputUtil.isKeyPressed(mc.getWindow(), m.key);
            if (down && heldKeys.add(m.id) && mc.currentScreen == null) { m.enabled = !m.enabled; RazeClient.save(); }
            if (!down) heldKeys.remove(m.id);
        }
    }

    public static void attack(PlayerEntity player, Entity entity) {
        if (!(entity instanceof LivingEntity living)) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (player != mc.player || mc.world == null) return;
        long now = System.currentTimeMillis();
        combo = living == target && now - lastAttack < 3000 ? combo + 1 : 1;
        target = living;
        lastAttack = now;
        reach = player.distanceTo(living);

        if (RazeClient.on("hitparticles")) {
            SimpleParticleType type = switch ((int) RazeClient.value("hitparticles", "Tipo")) {
                case 1 -> ParticleTypes.ENCHANTED_HIT;
                case 2 -> ParticleTypes.HEART;
                default -> ParticleTypes.CRIT;
            };
            burst(mc, living, type, (int) RazeClient.value("hitparticles", "Quantidade"), 0.3);
        }
        if (RazeClient.on("hitsound")) sound(mc, living, SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, (float) RazeClient.value("hitsound", "Tom"));
    }

    private static void burst(MinecraftClient mc, Entity at, SimpleParticleType type, int count, double speed) {
        for (int i = 0; i < count; i++) {
            mc.world.addParticleClient(type, at.getX(), at.getY() + at.getHeight() / 2, at.getZ(),
                (Math.random() - 0.5) * speed, Math.random() * speed, (Math.random() - 0.5) * speed);
        }
    }
    private static void sound(MinecraftClient mc, Entity at, SoundEvent event, float pitch) {
        mc.world.playSoundClient(at.getX(), at.getY(), at.getZ(), event, SoundCategory.PLAYERS, 0.6f, pitch, false);
    }

    private static void killEffect(MinecraftClient mc, Entity at) {
        switch ((int) RazeClient.value("killeffect", "Efeito")) {
            case 0 -> { // coluna de luz com trovão
                for (double h = 0; h < 8; h += 0.15) mc.world.addParticleClient(ParticleTypes.END_ROD,
                    at.getX() + (Math.random() - 0.5) * 0.4, at.getY() + h, at.getZ() + (Math.random() - 0.5) * 0.4, 0, 0, 0);
                sound(mc, at, SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 1.2f);
            }
            case 1 -> burst(mc, at, ParticleTypes.SOUL, 40, 0.2);
            case 2 -> burst(mc, at, ParticleTypes.EXPLOSION, 6, 0.5);
            default -> burst(mc, at, ParticleTypes.HEART, 25, 1.0);
        }
    }
}
