package com.mintmachine.magic.gametest;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mintmachine.magic.MagicBalance;
import com.mintmachine.magic.soil.SoilRules.Outcome;
import com.mintmachine.magic.soil.SoilRules;
import com.mintmachine.magic.soil.SpawningSoil;
import com.mintmachine.magic.soil.SpawningSoilBlock;
import com.mojang.authlib.GameProfile;

import io.netty.channel.embedded.EmbeddedChannel;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.BeforeBatch;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Hexed and Charmed Soil in a real server (plains biome), and the pack's two Witchery rituals that make them.
 * Batches: "night" (a new moon night), "day" (noon) and "alone" (no players at all).
 */
@GameTestHolder(MagicBalance.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SoilGameTests {
    private SoilGameTests() {}

    /**
     * The soil sits in the middle of the 15x15 platform, on its stone floor. A test's coordinates start at its
     * structure block, one below the structure, so the floor is y 1 and the space above it starts at y 2.
     */
    private static final BlockPos SOIL = new BlockPos(7, 2, 7);

    @BeforeBatch(batch = "night")
    public static void newMoonNight(ServerLevel level) {
        level.setDayTime(4 * 24000L + 18000L); // moon phase 4 (new), 18000 (midnight)
    }

    @BeforeBatch(batch = "day")
    public static void noon(ServerLevel level) {
        level.setDayTime(6000L);
    }

    @BeforeBatch(batch = "alone")
    public static void nobodyAround(ServerLevel level) {
        for (ServerPlayer p : new ArrayList<>(level.getServer().getPlayerList().getPlayers())) {
            level.getServer().getPlayerList().remove(p);
        }
    }

    // ---- helpers

    private static SpawningSoilBlock hexed() {
        return SpawningSoil.HEXED_SOIL.get();
    }

    private static SpawningSoilBlock charmed() {
        return SpawningSoil.CHARMED_SOIL.get();
    }

    private static Block block(String id) {
        return BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id));
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    /** A survival player standing in the test, as a real one would. */
    private static ServerPlayer player(GameTestHelper helper, BlockPos relative) {
        ServerLevel level = helper.getLevel();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(
                new GameProfile(UUID.randomUUID(), "mmm-soil-test"), false);
        ServerPlayer player = new ServerPlayer(level.getServer(), level, cookie.gameProfile(),
                cookie.clientInformation()) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, player, cookie);
        player.setGameMode(GameType.SURVIVAL);
        BlockPos at = helper.absolutePos(relative);
        player.teleportTo(level, at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        return player;
    }

    private static void leave(GameTestHelper helper, ServerPlayer player) {
        helper.getLevel().getServer().getPlayerList().remove(player);
    }

    /** A closed stone room around the soil: 5x5 inside, 4 high, so even an Enderman or a Spider fits. */
    private static void darkRoom(GameTestHelper helper) {
        for (int x = 4; x <= 10; x++) {
            for (int z = 4; z <= 10; z++) {
                for (int y = 2; y <= 7; y++) {
                    boolean wall = x == 4 || x == 10 || z == 4 || z == 10 || y == 7;
                    helper.setBlock(new BlockPos(x, y, z), wall ? Blocks.STONE : Blocks.AIR);
                }
            }
        }
    }

    /** One try with the doMobSpawning rule on (a game test server keeps it off, so nothing spawns by itself). */
    private static Outcome trySpawn(GameTestHelper helper, SpawningSoilBlock block) {
        ServerLevel level = helper.getLevel();
        GameRules.BooleanValue rule = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        boolean was = rule.get();
        rule.set(true, level.getServer());
        try {
            return block.trySpawn(level, helper.absolutePos(SOIL), level.random, SoilRules.DEFAULTS);
        } finally {
            rule.set(was, level.getServer());
        }
    }

    /** Tries until something spawns (picks are random; a few may not fit), at most 20 times. */
    private static Outcome spawnSomething(GameTestHelper helper, SpawningSoilBlock block) {
        Outcome last = Outcome.UNLUCKY;
        for (int i = 0; i < 20 && last != Outcome.SPAWNED; i++) {
            last = trySpawn(helper, block);
            if (last != Outcome.SPAWNED && last != Outcome.CANCELLED && last != Outcome.NOTHING_FITS) {
                break;
            }
        }
        return last;
    }

    private static List<Mob> mobsOnTop(GameTestHelper helper, MobCategory category) {
        BlockPos top = helper.absolutePos(SOIL.above());
        return helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(top).inflate(2.0, 1.0, 2.0),
                m -> m.getType().getCategory() == category);
    }

    private static void clearMobs(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(helper.absolutePos(BlockPos.ZERO))
                .expandTowards(15, 10, 15)).forEach(Mob::discard);
    }

    // ---- the soils

    @GameTest(template = "platform", batch = "night", timeoutTicks = 100)
    public static void hexedSpawnsAMonsterInTheDark(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(SOIL, hexed());
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(10, () -> {
            int light = helper.getLevel().getMaxLocalRawBrightness(helper.absolutePos(SOIL.above()));
            helper.assertTrue(light < 10, "the room should be dark, light " + light);
            Outcome o = spawnSomething(helper, hexed());
            List<Mob> mobs = mobsOnTop(helper, MobCategory.MONSTER);
            String names = mobs.stream().map(m -> EntityType.getKey(m.getType()).toString()).toList().toString();
            clearMobs(helper);
            leave(helper, player);
            helper.assertTrue(o == Outcome.SPAWNED, "expected a spawn, got " + o);
            helper.assertTrue(!mobs.isEmpty(), "no monster on the soil");
            MagicBalance.LOG.info("[soil test] Hexed Soil in the dark spawned {}", names);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "night", timeoutTicks = 100)
    public static void brightLightStopsHexed(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(SOIL, hexed());
        helper.setBlock(new BlockPos(5, 2, 7), Blocks.GLOWSTONE);
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(10, () -> {
            int light = helper.getLevel().getMaxLocalRawBrightness(helper.absolutePos(SOIL.above()));
            Outcome o = trySpawn(helper, hexed());
            clearMobs(helper);
            leave(helper, player);
            helper.assertTrue(light >= 10, "the glowstone should light the spot, light " + light);
            helper.assertTrue(o == Outcome.TOO_BRIGHT, "expected TOO_BRIGHT, got " + o);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "night", timeoutTicks = 100)
    public static void aCrowdStopsHexed(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(SOIL, hexed());
        for (int i = 0; i < SoilRules.DEFAULTS.hexedCap(); i++) {
            Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5 + i % 4, 2, i < 4 ? 5 : 9));
            z.setPersistenceRequired();
        }
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(10, () -> {
            Outcome crowded = trySpawn(helper, hexed());
            helper.getLevel().getEntitiesOfClass(Zombie.class, new AABB(helper.absolutePos(BlockPos.ZERO))
                    .expandTowards(15, 10, 15)).stream().findFirst().ifPresent(Zombie::discard);
            Outcome roomForOne = spawnSomething(helper, hexed());
            clearMobs(helper);
            leave(helper, player);
            helper.assertTrue(crowded == Outcome.CROWDED, "expected CROWDED with 8 zombies, got " + crowded);
            helper.assertTrue(roomForOne == Outcome.SPAWNED, "expected a spawn with 7 zombies, got " + roomForOne);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "night")
    public static void theMobSpawningRuleOffStopsIt(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(SOIL, hexed());
        ServerLevel level = helper.getLevel();
        helper.assertTrue(!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING),
                "a game test server keeps doMobSpawning off");
        Outcome o = hexed().trySpawn(level, helper.absolutePos(SOIL), level.random, SoilRules.DEFAULTS);
        helper.assertTrue(o == Outcome.OFF, "expected OFF, got " + o);
        helper.succeed();
    }

    @GameTest(template = "platform", batch = "night")
    public static void hexedPicksOnlyHostileMobs(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        for (EntityType<?> type : List.of(EntityType.ZOMBIE, EntityType.CREEPER, EntityType.ENDERMAN)) {
            helper.assertTrue(SpawningSoilBlock.hostile(level, type), type + " should be hostile");
        }
        for (EntityType<?> type : List.of(EntityType.COW, EntityType.OCELOT, EntityType.ZOMBIE_HORSE)) {
            helper.assertTrue(!SpawningSoilBlock.hostile(level, type), type + " shouldn't be hostile");
        }
        helper.succeed();
    }

    @GameTest(template = "platform", batch = "night")
    public static void bossesAreNeverPicked(GameTestHelper helper) {
        helper.assertTrue(EntityType.WITHER.is(SpawningSoil.NEVER), "the Wither should be in spawning_soil_never");
        helper.assertTrue(EntityType.ENDER_DRAGON.is(SpawningSoil.NEVER), "the dragon should be in it");
        helper.assertTrue(EntityType.WARDEN.is(SpawningSoil.NEVER), "the Warden should be in it");
        helper.assertTrue(!EntityType.ZOMBIE.is(SpawningSoil.NEVER), "zombies should not be in it");
        BlockPos top = helper.absolutePos(SOIL.above());
        helper.setBlock(SOIL, hexed());
        helper.assertTrue(!SpawningSoilBlock.fits(helper.getLevel(), top, EntityType.WITHER), "a Wither fits");
        helper.assertTrue(SpawningSoilBlock.fits(helper.getLevel(), top, EntityType.ZOMBIE), "a zombie doesn't fit");
        helper.assertTrue(!SpawningSoilBlock.fits(helper.getLevel(), top, EntityType.DROWNED),
                "a Drowned (spawns in water) fits");
        helper.succeed();
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 100)
    public static void charmedSpawnsAnAnimalInDaylight(GameTestHelper helper) {
        helper.setBlock(SOIL, charmed());
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(5, () -> {
            int light = helper.getLevel().getMaxLocalRawBrightness(helper.absolutePos(SOIL.above()));
            Outcome o = spawnSomething(helper, charmed());
            List<Mob> mobs = mobsOnTop(helper, MobCategory.CREATURE);
            String names = mobs.stream().map(m -> EntityType.getKey(m.getType()).toString()).toList().toString();
            clearMobs(helper);
            leave(helper, player);
            helper.assertTrue(light >= 10, "noon should be bright, light " + light);
            helper.assertTrue(o == Outcome.SPAWNED, "expected a spawn, got " + o);
            helper.assertTrue(!mobs.isEmpty(), "no animal on the soil");
            MagicBalance.LOG.info("[soil test] Charmed Soil at noon spawned {}", names);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 60)
    public static void hexedBurnsUnderTheDaytimeSky(GameTestHelper helper) {
        helper.setBlock(SOIL, hexed());
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(SOIL);
            helper.assertTrue(level.isDay() && level.canSeeSky(pos.above()), "should be under the noon sky");
            level.getBlockState(pos).randomTick(level, pos, level.random);
            helper.assertBlockPresent(Blocks.DIRT, SOIL);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 60)
    public static void roofedHexedAndCharmedDontBurnByDay(GameTestHelper helper) {
        helper.setBlock(SOIL, hexed());
        helper.setBlock(SOIL.above(3), Blocks.STONE);
        BlockPos other = new BlockPos(11, 2, 11);
        helper.setBlock(other, charmed());
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            for (BlockPos rel : List.of(SOIL, other)) {
                BlockPos pos = helper.absolutePos(rel);
                level.getBlockState(pos).randomTick(level, pos, level.random);
            }
            helper.assertBlockPresent(hexed(), SOIL);
            helper.assertBlockPresent(charmed(), other);
            clearMobs(helper);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "alone", timeoutTicks = 60)
    public static void noPlayerNoSpawn(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(SOIL, hexed());
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(helper.getLevel().players().isEmpty(), "no player should be in the level");
            Outcome o = trySpawn(helper, hexed());
            helper.assertTrue(o == Outcome.NO_PLAYER, "expected NO_PLAYER, got " + o);
            helper.succeed();
        });
    }

    // ---- the rituals (Witchery)

    private static final String[] RING = {"___MMMMM___", "__M_____M__", "_M_______M_", "M_________M", "M_________M",
            "M____G____M", "M_________M", "M_________M", "_M_______M_", "__M_____M__", "___MMMMM___"};

    /** The 11-wide ring of {@code chalk} around Golden Chalk on the soil's spot. */
    private static void circle(GameTestHelper helper, String chalk) {
        Block ring = block(chalk);
        for (int z = 0; z < RING.length; z++) {
            for (int x = 0; x < RING[z].length(); x++) {
                char c = RING[z].charAt(x);
                BlockPos at = SOIL.offset(x - 5, 0, z - 5);
                if (c == 'M') {
                    helper.setBlock(at, ring);
                } else if (c == 'G') {
                    helper.setBlock(at, block("witchery:golden_ritual_chalk"));
                }
            }
        }
    }

    private static void drop(GameTestHelper helper, String id, int count, BlockPos at) {
        Vec3 v = Vec3.atBottomCenterOf(helper.absolutePos(at));
        ItemEntity e = new ItemEntity(helper.getLevel(), v.x, v.y + 0.1, v.z, new ItemStack(item(id), count));
        e.setDeltaMovement(Vec3.ZERO);
        e.setUnlimitedLifetime();
        helper.getLevel().addFreshEntity(e);
    }

    private static int itemsNear(GameTestHelper helper, Item item) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class,
                new AABB(helper.absolutePos(SOIL)).inflate(4.0, 2.0, 4.0), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
    }

    private static RecipeHolder<?> recipe(GameTestHelper helper, String id) {
        return helper.getLevel().getRecipeManager().byKey(ResourceLocation.parse(id)).orElse(null);
    }

    private static Object call(Object o, String getter) {
        try {
            return o.getClass().getMethod(getter).invoke(o);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(getter + " on " + o.getClass().getName(), e);
        }
    }

    @GameTest(template = "platform", batch = "day")
    public static void thePacksRitesLoadAsWritten(GameTestHelper helper) {
        for (String name : List.of("hexed_soil", "charmed_soil")) {
            RecipeHolder<?> real = recipe(helper, "mintmachine:witchery/" + name);
            helper.assertTrue(real != null, "the pack's ritual mintmachine:witchery/" + name + " didn't load");
            helper.assertTrue("witchery:ritual".equals(BuiltInRegistries.RECIPE_TYPE.getKey(real.value().getType())
                    .toString()), name + " isn't a witchery:ritual");
            Object power = call(real.value(), "getAltarPower");
            helper.assertTrue(Integer.valueOf(4000).equals(power), name + " altar power " + power);
            List<?> events = (List<?>) call(real.value(), "getRitualEvents");
            helper.assertTrue(events.size() >= 3, name + " has " + events.size() + " events");
            helper.assertTrue(recipe(helper, "mintmachine:witchery_test/" + name) != null, "no test copy of " + name);
        }
        helper.succeed();
    }

    @GameTest(template = "platform", batch = "night", timeoutTicks = 1200)
    public static void theHexedRiteMakesNineBlocks(GameTestHelper helper) {
        circle(helper, "witchery:infernal_chalk");
        drop(helper, "minecraft:dirt", 9, SOIL.offset(-2, 0, 0));
        drop(helper, "minecraft:rotten_flesh", 1, SOIL.offset(2, 0, 0));
        drop(helper, "minecraft:bone", 1, SOIL.offset(0, 0, 2));
        drop(helper, "witchery:foul_fume", 1, SOIL.offset(0, 0, -2));
        drop(helper, "minecraft:stick", 1, SOIL.offset(2, 0, 2));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SOIL.offset(-2, 0, 2));
        zombie.setPersistenceRequired();
        ServerPlayer player = player(helper, SOIL.offset(0, 0, -6));
        helper.runAfterDelay(5, () -> helper.useBlock(SOIL, player));
        helper.succeedWhen(() -> {
            int made = itemsNear(helper, SpawningSoil.HEXED_SOIL_ITEM.get());
            helper.assertTrue(made == 9, "Hexed Soil made so far: " + made);
            helper.assertTrue(!zombie.isAlive(), "the zombie should have been sacrificed");
            helper.assertTrue(itemsNear(helper, item("minecraft:dirt")) == 0, "the dirt should be used up");
            helper.assertTrue(itemsNear(helper, item("witchery:foul_fume")) == 0, "the Foul Fume should be used up");
            leave(helper, player);
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 1200)
    public static void theCharmedRiteMakesNineBlocks(GameTestHelper helper) {
        circle(helper, "witchery:otherwhere_chalk");
        drop(helper, "minecraft:dirt", 9, SOIL.offset(-2, 0, 0));
        drop(helper, "minecraft:short_grass", 1, SOIL.offset(2, 0, 0));
        drop(helper, "minecraft:wheat_seeds", 1, SOIL.offset(0, 0, 2));
        drop(helper, "minecraft:bone_meal", 1, SOIL.offset(0, 0, -2));
        drop(helper, "witchery:mutandis", 1, SOIL.offset(-2, 0, 2));
        drop(helper, "minecraft:stick", 1, SOIL.offset(2, 0, 2));
        ServerPlayer player = player(helper, SOIL.offset(0, 0, -6));
        helper.runAfterDelay(5, () -> helper.useBlock(SOIL, player));
        helper.succeedWhen(() -> {
            int made = itemsNear(helper, SpawningSoil.CHARMED_SOIL_ITEM.get());
            helper.assertTrue(made == 9, "Charmed Soil made so far: " + made);
            helper.assertTrue(itemsNear(helper, item("minecraft:dirt")) == 0, "the dirt should be used up");
            helper.assertTrue(itemsNear(helper, item("witchery:mutandis")) == 0, "the Mutandis should be used up");
            leave(helper, player);
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 200)
    public static void theHexedRiteRefusesDaylight(GameTestHelper helper) {
        circle(helper, "witchery:infernal_chalk");
        drop(helper, "minecraft:dirt", 9, SOIL.offset(-2, 0, 0));
        drop(helper, "minecraft:rotten_flesh", 1, SOIL.offset(2, 0, 0));
        drop(helper, "minecraft:bone", 1, SOIL.offset(0, 0, 2));
        drop(helper, "witchery:foul_fume", 1, SOIL.offset(0, 0, -2));
        drop(helper, "minecraft:stick", 1, SOIL.offset(2, 0, 2));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, SOIL.offset(-2, 0, 2));
        zombie.setPersistenceRequired();
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // no burning at noon
        ServerPlayer player = player(helper, SOIL.offset(0, 0, -6));
        helper.runAfterDelay(5, () -> helper.useBlock(SOIL, player));
        helper.runAfterDelay(150, () -> {
            int made = itemsNear(helper, SpawningSoil.HEXED_SOIL_ITEM.get());
            int dirt = itemsNear(helper, item("minecraft:dirt"));
            BlockState centre = helper.getBlockState(SOIL);
            zombie.discard();
            leave(helper, player);
            helper.assertTrue(made == 0, "the rite ran at noon and made " + made);
            helper.assertTrue(dirt == 9, "the offerings should stay, dirt left " + dirt);
            helper.assertTrue(centre.is(block("witchery:golden_ritual_chalk")), "the Golden Chalk is gone");
            helper.succeed();
        });
    }

    // ---- teleporting and the Blackout Glasses (owner, 12-29)

    private static boolean teleport(EnderMan enderman) {
        try {
            Method m = EnderMan.class.getDeclaredMethod("teleport");
            m.setAccessible(true);
            return (boolean) m.invoke(enderman);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    @GameTest(template = "platform", batch = "night", timeoutTicks = 60)
    public static void endermenOnTheSoilCantTeleport(GameTestHelper helper) {
        BlockPos other = new BlockPos(12, 2, 12);
        helper.setBlock(SOIL, hexed());
        helper.setBlock(other.below(), charmed());
        EnderMan onHexed = helper.spawnWithNoFreeWill(EntityType.ENDERMAN, SOIL.above());
        EnderMan onCharmed = helper.spawnWithNoFreeWill(EntityType.ENDERMAN, other);
        EnderMan onStone = helper.spawnWithNoFreeWill(EntityType.ENDERMAN, new BlockPos(2, 2, 2));
        ServerPlayer player = player(helper, new BlockPos(7, 4, 2));
        helper.runAfterDelay(5, () -> {
            Vec3 hexedAt = onHexed.position();
            Vec3 charmedAt = onCharmed.position();
            boolean hexedMoved = false;
            boolean charmedMoved = false;
            boolean stoneMoved = false;
            for (int i = 0; i < 32; i++) {
                hexedMoved |= teleport(onHexed);
                charmedMoved |= teleport(onCharmed);
                stoneMoved |= !stoneMoved && teleport(onStone);
            }
            boolean eventCancelled = EventHooks.onEnderTeleport(onHexed, hexedAt.x + 5, hexedAt.y, hexedAt.z)
                    .isCanceled();
            BlockPos under = helper.absolutePos(SOIL);
            player.teleportTo(helper.getLevel(), under.getX() + 0.5, under.getY() + 1, under.getZ() + 0.5, 0, 0);
            boolean playerPinned = SpawningSoil.pinned(player);
            double drift = onHexed.position().distanceTo(hexedAt)
                    + onCharmed.position().distanceTo(charmedAt);
            onHexed.discard();
            onCharmed.discard();
            onStone.discard();
            leave(helper, player);
            helper.assertTrue(
                    !hexedMoved && !charmedMoved && drift < 0.01,
                    "an enderman on the soil teleported (drift " + drift + ")");
            helper.assertTrue(eventCancelled, "the teleport event on the soil wasn't cancelled");
            helper.assertTrue(stoneMoved, "an enderman on stone never teleported in 32 tries");
            helper.assertTrue(!playerPinned, "a player on the soil counts as pinned");
            helper.succeed();
        });
    }

    /** A stone room around the soil with a roof of {@code roof}, under the noon sky. */
    private static void roofedRoom(GameTestHelper helper, Block roof) {
        for (int x = 4; x <= 10; x++) {
            for (int z = 4; z <= 10; z++) {
                for (int y = 2; y <= 6; y++) {
                    boolean wall = x == 4 || x == 10 || z == 4 || z == 10;
                    helper.setBlock(new BlockPos(x, y, z), y == 6 ? roof : wall ? Blocks.STONE : Blocks.AIR);
                }
            }
        }
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 60)
    public static void blackoutGlassKeepsTheLightOut(GameTestHelper helper) {
        roofedRoom(helper, SpawningSoil.BLACKOUT_GLASS.get());
        helper.setBlock(new BlockPos(4, 3, 7), SpawningSoil.BLACKOUT_GLASS.get()); // a window...
        helper.setBlock(new BlockPos(3, 3, 7), Blocks.GLOWSTONE); // ...with glowstone right outside it
        helper.setBlock(SOIL, hexed());
        helper.runAfterDelay(10, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(SOIL);
            int atSoil = level.getMaxLocalRawBrightness(pos.above());
            int byWindow = level.getMaxLocalRawBrightness(helper.absolutePos(new BlockPos(5, 3, 7)));
            boolean seesSky = level.canSeeSky(pos.above());
            level.getBlockState(pos).randomTick(level, pos, level.random);
            helper.assertTrue(level.isDay(), "should be noon");
            helper.assertTrue(atSoil < 10, "light at the soil under Blackout Glass " + atSoil);
            helper.assertTrue(byWindow < 10, "light inside the window next to glowstone " + byWindow);
            helper.assertTrue(!seesSky, "the soil sees the sky through Blackout Glass");
            helper.assertBlockPresent(hexed(), SOIL);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 60)
    public static void plainGlassLetsTheSunBurnIt(GameTestHelper helper) {
        roofedRoom(helper, Blocks.GLASS);
        helper.setBlock(SOIL, hexed());
        helper.runAfterDelay(10, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(SOIL);
            level.getBlockState(pos).randomTick(level, pos, level.random);
            helper.assertBlockPresent(Blocks.DIRT, SOIL);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 60)
    public static void reinforcedGlassSurvivesBlastsAndMobs(GameTestHelper helper) {
        BlockPos reinforced = new BlockPos(6, 2, 7);
        BlockPos plain = new BlockPos(8, 2, 7);
        helper.setBlock(reinforced, SpawningSoil.REINFORCED_BLACKOUT_GLASS.get());
        helper.setBlock(plain, SpawningSoil.BLACKOUT_GLASS.get());
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(reinforced);
        BlockState state = level.getBlockState(at);
        WitherBoss wither = EntityType.WITHER.create(level);
        Zombie zombie = EntityType.ZOMBIE.create(level);
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        boolean witherMay = state.canEntityDestroy(level, at, wither);
        boolean zombieMay = state.canEntityDestroy(level, at, zombie);
        boolean playerMay = state.canEntityDestroy(level, at, player);
        boolean witherTag = WitherBoss.canDestroy(state);
        Vec3 blast = Vec3.atCenterOf(helper.absolutePos(new BlockPos(7, 2, 7)));
        level.explode(null, blast.x, blast.y, blast.z, 6.0F, Level.ExplosionInteraction.TNT);
        leave(helper, player);
        if (wither != null) {
            wither.discard();
        }
        if (zombie != null) {
            zombie.discard();
        }
        helper.assertTrue(!witherMay && !zombieMay, "a mob may break Reinforced Blackout Glass");
        helper.assertTrue(playerMay, "a player may not break Reinforced Blackout Glass");
        helper.assertTrue(!witherTag, "Reinforced Blackout Glass isn't wither-immune");
        helper.assertBlockPresent(SpawningSoil.REINFORCED_BLACKOUT_GLASS.get(), reinforced);
        helper.assertBlockNotPresent(SpawningSoil.BLACKOUT_GLASS.get(), plain);
        helper.succeed();
    }

    @GameTest(template = "platform", batch = "day")
    public static void blocksDropThemselvesAndTheRecipesLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos at = helper.absolutePos(SOIL);
        for (Block b : List.of(hexed(), charmed(), SpawningSoil.BLACKOUT_GLASS.get(),
                SpawningSoil.REINFORCED_BLACKOUT_GLASS.get())) {
            List<ItemStack> drops = Block.getDrops(b.defaultBlockState(), level, at, null);
            helper.assertTrue(drops.size() == 1 && drops.get(0).is(b.asItem()) && drops.get(0).getCount() == 1,
                    BuiltInRegistries.BLOCK.getKey(b) + " drops " + drops);
        }
        RecipeHolder<?> glass = recipe(helper, "mintmachine_magic:blackout_glass");
        helper.assertTrue(glass != null, "no Blackout Glass recipe (the test pack gives c:ingots/lead copper)");
        ItemStack made = glass.value().getResultItem(level.registryAccess());
        helper.assertTrue(made.is(SpawningSoil.BLACKOUT_GLASS_ITEM.get()) && made.getCount() == 8,
                "Blackout Glass recipe makes " + made);
        RecipeHolder<?> reinforced = recipe(helper, "mintmachine_magic:reinforced_blackout_glass");
        if (ModList.get().isLoaded("create")) {
            helper.assertTrue(reinforced != null, "no Reinforced Blackout Glass recipe with Create loaded");
            ItemStack four = reinforced.value().getResultItem(level.registryAccess());
            helper.assertTrue(four.is(SpawningSoil.REINFORCED_BLACKOUT_GLASS_ITEM.get()) && four.getCount() == 4,
                    "Reinforced Blackout Glass recipe makes " + four);
        } else {
            helper.assertTrue(reinforced == null, "the Reinforced recipe loaded without Create");
        }
        helper.succeed();
    }
}
