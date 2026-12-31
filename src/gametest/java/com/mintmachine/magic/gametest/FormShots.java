package com.mintmachine.magic.gametest;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

import com.mintmachine.magic.MagicBalance;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;

/**
 * Screenshots of Witchery's wolf and werewolf forms holding items, to check where FormItemLayers draws them. Only in
 * the formShots client run (-Dmintmachine.formShots=true, see build.gradle); never part of the mod's jar. Joins the
 * world the run opens, turns the player into each form with Witchery's own calls, gives them items, and shoots from a
 * few angles with a stand-in camera, into run/formshots/screenshots; then quits.
 */
@EventBusSubscriber(modid = MagicBalance.MOD_ID, value = Dist.CLIENT)
public final class FormShots {
    private FormShots() {}

    private static final boolean ON = Boolean.getBoolean("mintmachine.formShots");
    private static final String PKG = "dev.sterner.witchery.feature.transformation.";

    /** One step: at tick {@code at}, do {@code run}. */
    private record Step(int at, Runnable run) {}

    private static final List<Step> STEPS = new ArrayList<>();
    private static int tick = -1;
    private static int next;
    private static Vec3 feet = Vec3.ZERO;
    private static ArmorStand camera;
    private static Object form; // TransformationType for the client copy, set each tick
    private static boolean opened;
    private static boolean sneaking;
    private static final String WORLD = "formshots";

    @SubscribeEvent
    static void onTick(ClientTickEvent.Post event) {
        if (!ON) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.getSingleplayerServer() == null || mc.screen != null) {
            return;
        }
        if (tick < 0) {
            plan();
        }
        tick++;
        mc.options.hideGui = true;
        mc.getToasts().clear();
        hold(mc);
        while (next < STEPS.size() && STEPS.get(next).at() <= tick) {
            STEPS.get(next++).run().run();
        }
    }

    private static void plan() {
        tick = 0;
        at(1, FormShots::setUp);
        int t = 40;
        t = form(t, "WOLF", "setWolfForm", new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY);
        t = shots(t, "wolf_sword", 0.6, 1.6);
        sneak(t, true);
        t = shots(t, "wolf_sword_sitting", 0.6, 1.6);
        sneak(t, false);
        t = form(t, null, null, new ItemStack(Items.BONE), ItemStack.EMPTY);
        t = shots(t, "wolf_bone", 0.6, 1.6);
        t = form(t, null, null, new ItemStack(Items.APPLE), ItemStack.EMPTY);
        t = shots(t, "wolf_apple", 0.6, 1.6);
        t = form(t, null, null, new ItemStack(Items.OAK_LOG), ItemStack.EMPTY);
        t = shots(t, "wolf_log", 0.6, 1.6);
        t = form(t, "WEREWOLF", "setWereWolfForm", new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.TORCH));
        t = shots(t, "werewolf_sword_torch", 1.6, 4.0);
        t = form(t, null, null, new ItemStack(Items.BOW), new ItemStack(Items.SHIELD));
        t = shots(t, "werewolf_bow_shield", 1.6, 4.0);
        at(t + 10, () -> {
            MagicBalance.LOG.info("[FormShots] done");
            Minecraft.getInstance().stop();
        });
    }

    private static void sneak(int when, boolean on) {
        at(when, () -> sneaking = on);
    }

    private static void at(int when, Runnable run) {
        STEPS.add(new Step(when, run));
    }

    /** Turns the player into a form (if {@code type} is set) and gives them these items; returns the next free tick. */
    private static int form(int t, String type, String setter, ItemStack main, ItemStack off) {
        at(t, () -> server((server, player) -> {
            if (setter != null) {
                call(PKG + "TransformationHandler", setter, player);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, main.copy());
            player.setItemInHand(InteractionHand.OFF_HAND, off.copy());
        }));
        if (type != null) {
            at(t, () -> form = constant(PKG + "TransformationPlayerAttachment$TransformationType", type));
        }
        return t + 30;
    }

    /** Front, three-quarter and side shots at this eye height and distance; returns the next free tick. */
    private static int shots(int t, String name, double height, double distance) {
        double[][] views = {{0, 1}, {0.7, 0.7}, {1, 0}, {-0.7, 0.7}};
        String[] names = {"front", "threequarter", "side", "threequarter_left"};
        for (int i = 0; i < views.length; i++) {
            double dx = views[i][0];
            double dz = views[i][1];
            String file = name + "_" + names[i] + ".png";
            at(t, () -> look(new Vec3(dx * distance, height + 0.25, dz * distance), height * 0.55));
            at(t + 8, () -> {
                Minecraft mc = Minecraft.getInstance();
                Screenshot.grab(mc.gameDirectory, file, mc.getMainRenderTarget(), msg -> {});
            });
            t += 12;
        }
        return t;
    }

    private static void setUp() {
        Minecraft mc = Minecraft.getInstance();
        mc.options.setCameraType(CameraType.FIRST_PERSON);
        server((server, player) -> {
            ServerLevel level = player.serverLevel();
            level.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            level.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
            level.setDayTime(6000);
            level.setWeatherParameters(6000, 0, false, false);
            for (var e : level.getAllEntities()) {
                if (!(e instanceof Player) && e != null) {
                    e.discard();
                }
            }
            BlockPos top = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, BlockPos.ZERO);
            player.teleportTo(level, 0.5, top.getY(), 0.5, 0, 0);
        });
        feet = new Vec3(0.5, mc.player.getY(), 0.5);
    }

    /** Keeps the player still, facing south, and the client copy of the form set. */
    private static void hold(Minecraft mc) {
        var player = mc.player;
        if (tick > 2) {
            feet = new Vec3(0.5, player.getY(), 0.5);
        }
        player.setYRot(0);
        player.yRotO = 0;
        player.setXRot(0);
        player.xRotO = 0;
        player.setYHeadRot(0);
        player.yHeadRotO = 0;
        player.yBodyRot = 0;
        player.yBodyRotO = 0;
        player.input.shiftKeyDown = sneaking; // Witchery sits the wolf while its player sneaks
        if (form != null) {
            try {
                Class<?> data = Class.forName(PKG + "TransformationPlayerAttachment$Data");
                Constructor<?> make = data.getConstructor(form.getClass(), int.class, int.class);
                Class.forName(PKG + "TransformationPlayerAttachment").getMethod("setData", Player.class, data)
                        .invoke(null, player, make.newInstance(form, 0, 0));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        if (camera != null) {
            mc.setCameraEntity(camera);
        }
    }

    /** Puts the stand-in camera at {@code offset} from the player's feet, looking at the point this high above them. */
    private static void look(Vec3 offset, double at) {
        Minecraft mc = Minecraft.getInstance();
        if (camera == null) {
            camera = new ArmorStand(EntityType.ARMOR_STAND, mc.level);
            camera.setInvisible(true);
        }
        Vec3 eye = feet.add(offset);
        Vec3 d = feet.add(0, at, 0).subtract(eye);
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.sqrt(d.x * d.x + d.z * d.z)));
        camera.moveTo(eye.x, eye.y - camera.getEyeHeight(), eye.z, yaw, pitch);
        camera.setYHeadRot(yaw);
        camera.yHeadRotO = yaw;
        camera.xOld = camera.getX();
        camera.yOld = camera.getY();
        camera.zOld = camera.getZ();
        mc.setCameraEntity(camera);
    }

    private interface ServerJob {
        void run(MinecraftServer server, ServerPlayer player);
    }

    private static void server(ServerJob job) {
        Minecraft mc = Minecraft.getInstance();
        MinecraftServer server = mc.getSingleplayerServer();
        var id = mc.player.getUUID();
        server.execute(() -> {
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            if (player != null) {
                job.run(server, player);
            }
        });
    }

    private static void call(String cls, String method, Player player) {
        try {
            Method m = Class.forName(cls).getMethod(method, Player.class);
            m.invoke(null, player);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static Object constant(String cls, String name) {
        try {
            return Enum.valueOf((Class) Class.forName(cls), name);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }

    /** Makes and opens the run's flat world from the title screen. */
    @SubscribeEvent
    static void onScreen(ScreenEvent.Init.Post event) {
        if (!ON || opened || !(event.getScreen() instanceof TitleScreen screen)) {
            return;
        }
        opened = true;
        Minecraft mc = Minecraft.getInstance();
        // A fresh world each run: reopening one asks about Witchery's experimental settings
        if (mc.getLevelSource().levelExists(WORLD)) {
            try (var old = mc.getLevelSource().createAccess(WORLD)) {
                old.deleteLevel();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true,
                new GameRules(), WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(0L, false, false),
                access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions(),
                screen);
    }
}
