package com.mintmachine.magic.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mintmachine.magic.MagicBalance;
import com.mintmachine.magic.dirt.DirtRules;
import com.mintmachine.magic.dirt.DirtRules.Outcome;
import com.mintmachine.magic.dirt.SpawningDirt;
import com.mintmachine.magic.dirt.SpawningDirtBlock;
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
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.registration.NetworkRegistry;

/**
 * Dreadful and Delightful Dirt in a real server (plains biome), and the pack's two Witchery rituals that make them.
 * Batches: "night" (a new moon night), "day" (noon) and "alone" (no players at all).
 */
@GameTestHolder(MagicBalance.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DirtGameTests {
    private DirtGameTests() {}

    /**
     * The dirt sits in the middle of the 15x15 platform, on its stone floor. A test's coordinates start at its structure
     * block, one below the structure, so the floor is y 1 and the space above it starts at y 2.
     */
    private static final BlockPos DIRT = new BlockPos(7, 2, 7);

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

    private static SpawningDirtBlock dreadful() {
        return SpawningDirt.DREADFUL_DIRT.get();
    }

    private static SpawningDirtBlock delightful() {
        return SpawningDirt.DELIGHTFUL_DIRT.get();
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
                new GameProfile(UUID.randomUUID(), "mmm-dirt-test"), false);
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

    /** A closed stone room around the dirt: 5x5 inside, 4 high, so even an Enderman or a Spider fits. */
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
    private static Outcome trySpawn(GameTestHelper helper, SpawningDirtBlock block) {
        ServerLevel level = helper.getLevel();
        GameRules.BooleanValue rule = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        boolean was = rule.get();
        rule.set(true, level.getServer());
        try {
            return block.trySpawn(level, helper.absolutePos(DIRT), level.random, DirtRules.DEFAULTS);
        } finally {
            rule.set(was, level.getServer());
        }
    }

    /** Tries until something spawns (picks are random; a few may not fit), at most 20 times. */
    private static Outcome spawnSomething(GameTestHelper helper, SpawningDirtBlock block) {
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
        BlockPos top = helper.absolutePos(DIRT.above());
        return helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(top).inflate(2.0, 1.0, 2.0),
                m -> m.getType().getCategory() == category);
    }

    private static void clearMobs(GameTestHelper helper) {
        helper.getLevel().getEntitiesOfClass(Mob.class, new AABB(helper.absolutePos(BlockPos.ZERO))
                .expandTowards(15, 10, 15)).forEach(Mob::discard);
    }

    // ---- the dirts

    @GameTest(template = "platform", batch = "night", timeoutTicks = 100)
    public static void dreadfulSpawnsAMonsterInTheDark(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(DIRT, dreadful());
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(10, () -> {
            int light = helper.getLevel().getMaxLocalRawBrightness(helper.absolutePos(DIRT.above()));
            helper.assertTrue(light < 10, "the room should be dark, light " + light);
            Outcome o = spawnSomething(helper, dreadful());
            List<Mob> mobs = mobsOnTop(helper, MobCategory.MONSTER);
            String names = mobs.stream().map(m -> EntityType.getKey(m.getType()).toString()).toList().toString();
            clearMobs(helper);
            leave(helper, player);
            helper.assertTrue(o == Outcome.SPAWNED, "expected a spawn, got " + o);
            helper.assertTrue(!mobs.isEmpty(), "no monster on the dirt");
            MagicBalance.LOG.info("[dirt test] Dreadful Dirt in the dark spawned {}", names);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "night", timeoutTicks = 100)
    public static void brightLightStopsDreadful(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(DIRT, dreadful());
        helper.setBlock(new BlockPos(5, 2, 7), Blocks.GLOWSTONE);
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(10, () -> {
            int light = helper.getLevel().getMaxLocalRawBrightness(helper.absolutePos(DIRT.above()));
            Outcome o = trySpawn(helper, dreadful());
            clearMobs(helper);
            leave(helper, player);
            helper.assertTrue(light >= 10, "the glowstone should light the spot, light " + light);
            helper.assertTrue(o == Outcome.TOO_BRIGHT, "expected TOO_BRIGHT, got " + o);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "night", timeoutTicks = 100)
    public static void aCrowdStopsDreadful(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(DIRT, dreadful());
        for (int i = 0; i < DirtRules.DEFAULTS.dreadfulCap(); i++) {
            Zombie z = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(5 + i % 4, 2, i < 4 ? 5 : 9));
            z.setPersistenceRequired();
        }
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(10, () -> {
            Outcome crowded = trySpawn(helper, dreadful());
            helper.getLevel().getEntitiesOfClass(Zombie.class, new AABB(helper.absolutePos(BlockPos.ZERO))
                    .expandTowards(15, 10, 15)).stream().findFirst().ifPresent(Zombie::discard);
            Outcome roomForOne = spawnSomething(helper, dreadful());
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
        helper.setBlock(DIRT, dreadful());
        ServerLevel level = helper.getLevel();
        helper.assertTrue(!level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING),
                "a game test server keeps doMobSpawning off");
        Outcome o = dreadful().trySpawn(level, helper.absolutePos(DIRT), level.random, DirtRules.DEFAULTS);
        helper.assertTrue(o == Outcome.OFF, "expected OFF, got " + o);
        helper.succeed();
    }

    @GameTest(template = "platform", batch = "night")
    public static void bossesAreNeverPicked(GameTestHelper helper) {
        helper.assertTrue(EntityType.WITHER.is(SpawningDirt.NEVER), "the Wither should be in spawning_dirt_never");
        helper.assertTrue(EntityType.ENDER_DRAGON.is(SpawningDirt.NEVER), "the dragon should be in it");
        helper.assertTrue(EntityType.WARDEN.is(SpawningDirt.NEVER), "the Warden should be in it");
        helper.assertTrue(!EntityType.ZOMBIE.is(SpawningDirt.NEVER), "zombies should not be in it");
        BlockPos top = helper.absolutePos(DIRT.above());
        helper.setBlock(DIRT, dreadful());
        helper.assertTrue(!SpawningDirtBlock.fits(helper.getLevel(), top, EntityType.WITHER), "a Wither fits");
        helper.assertTrue(SpawningDirtBlock.fits(helper.getLevel(), top, EntityType.ZOMBIE), "a zombie doesn't fit");
        helper.assertTrue(!SpawningDirtBlock.fits(helper.getLevel(), top, EntityType.DROWNED),
                "a Drowned (spawns in water) fits");
        helper.succeed();
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 100)
    public static void delightfulSpawnsAnAnimalInDaylight(GameTestHelper helper) {
        helper.setBlock(DIRT, delightful());
        ServerPlayer player = player(helper, new BlockPos(1, 2, 1));
        helper.runAfterDelay(5, () -> {
            int light = helper.getLevel().getMaxLocalRawBrightness(helper.absolutePos(DIRT.above()));
            Outcome o = spawnSomething(helper, delightful());
            List<Mob> mobs = mobsOnTop(helper, MobCategory.CREATURE);
            String names = mobs.stream().map(m -> EntityType.getKey(m.getType()).toString()).toList().toString();
            clearMobs(helper);
            leave(helper, player);
            helper.assertTrue(light >= 10, "noon should be bright, light " + light);
            helper.assertTrue(o == Outcome.SPAWNED, "expected a spawn, got " + o);
            helper.assertTrue(!mobs.isEmpty(), "no animal on the dirt");
            MagicBalance.LOG.info("[dirt test] Delightful Dirt at noon spawned {}", names);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 60)
    public static void dreadfulBurnsUnderTheDaytimeSky(GameTestHelper helper) {
        helper.setBlock(DIRT, dreadful());
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            BlockPos pos = helper.absolutePos(DIRT);
            helper.assertTrue(level.isDay() && level.canSeeSky(pos.above()), "should be under the noon sky");
            level.getBlockState(pos).randomTick(level, pos, level.random);
            helper.assertBlockPresent(Blocks.DIRT, DIRT);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 60)
    public static void roofedDreadfulAndDelightfulDontBurnByDay(GameTestHelper helper) {
        helper.setBlock(DIRT, dreadful());
        helper.setBlock(DIRT.above(3), Blocks.STONE);
        BlockPos other = new BlockPos(11, 2, 11);
        helper.setBlock(other, delightful());
        helper.runAfterDelay(5, () -> {
            ServerLevel level = helper.getLevel();
            for (BlockPos rel : List.of(DIRT, other)) {
                BlockPos pos = helper.absolutePos(rel);
                level.getBlockState(pos).randomTick(level, pos, level.random);
            }
            helper.assertBlockPresent(dreadful(), DIRT);
            helper.assertBlockPresent(delightful(), other);
            clearMobs(helper);
            helper.succeed();
        });
    }

    @GameTest(template = "platform", batch = "alone", timeoutTicks = 60)
    public static void noPlayerNoSpawn(GameTestHelper helper) {
        darkRoom(helper);
        helper.setBlock(DIRT, dreadful());
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(helper.getLevel().players().isEmpty(), "no player should be in the level");
            Outcome o = trySpawn(helper, dreadful());
            helper.assertTrue(o == Outcome.NO_PLAYER, "expected NO_PLAYER, got " + o);
            helper.succeed();
        });
    }

    // ---- the rituals (Witchery)

    private static final String[] RING = {"___MMMMM___", "__M_____M__", "_M_______M_", "M_________M", "M_________M",
            "M____G____M", "M_________M", "M_________M", "_M_______M_", "__M_____M__", "___MMMMM___"};

    /** The 11-wide ring of {@code chalk} around Golden Chalk on the dirt's spot. */
    private static void circle(GameTestHelper helper, String chalk) {
        Block ring = block(chalk);
        for (int z = 0; z < RING.length; z++) {
            for (int x = 0; x < RING[z].length(); x++) {
                char c = RING[z].charAt(x);
                BlockPos at = DIRT.offset(x - 5, 0, z - 5);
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
                new AABB(helper.absolutePos(DIRT)).inflate(4.0, 2.0, 4.0), e -> e.getItem().is(item))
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
        for (String name : List.of("dreadful_dirt", "delightful_dirt")) {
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
    public static void theDreadfulRiteMakesNineBlocks(GameTestHelper helper) {
        circle(helper, "witchery:infernal_chalk");
        drop(helper, "minecraft:dirt", 9, DIRT.offset(-2, 0, 0));
        drop(helper, "minecraft:rotten_flesh", 1, DIRT.offset(2, 0, 0));
        drop(helper, "minecraft:bone", 1, DIRT.offset(0, 0, 2));
        drop(helper, "witchery:foul_fume", 1, DIRT.offset(0, 0, -2));
        drop(helper, "minecraft:stick", 1, DIRT.offset(2, 0, 2));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, DIRT.offset(-2, 0, 2));
        zombie.setPersistenceRequired();
        ServerPlayer player = player(helper, DIRT.offset(0, 0, -6));
        helper.runAfterDelay(5, () -> helper.useBlock(DIRT, player));
        helper.succeedWhen(() -> {
            int made = itemsNear(helper, SpawningDirt.DREADFUL_DIRT_ITEM.get());
            helper.assertTrue(made == 9, "Dreadful Dirt made so far: " + made);
            helper.assertTrue(!zombie.isAlive(), "the zombie should have been sacrificed");
            helper.assertTrue(itemsNear(helper, item("minecraft:dirt")) == 0, "the dirt should be used up");
            helper.assertTrue(itemsNear(helper, item("witchery:foul_fume")) == 0, "the Foul Fume should be used up");
            leave(helper, player);
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 1200)
    public static void theDelightfulRiteMakesNineBlocks(GameTestHelper helper) {
        circle(helper, "witchery:otherwhere_chalk");
        drop(helper, "minecraft:dirt", 9, DIRT.offset(-2, 0, 0));
        drop(helper, "minecraft:short_grass", 1, DIRT.offset(2, 0, 0));
        drop(helper, "minecraft:wheat_seeds", 1, DIRT.offset(0, 0, 2));
        drop(helper, "minecraft:bone_meal", 1, DIRT.offset(0, 0, -2));
        drop(helper, "witchery:mutandis", 1, DIRT.offset(-2, 0, 2));
        drop(helper, "minecraft:stick", 1, DIRT.offset(2, 0, 2));
        ServerPlayer player = player(helper, DIRT.offset(0, 0, -6));
        helper.runAfterDelay(5, () -> helper.useBlock(DIRT, player));
        helper.succeedWhen(() -> {
            int made = itemsNear(helper, SpawningDirt.DELIGHTFUL_DIRT_ITEM.get());
            helper.assertTrue(made == 9, "Delightful Dirt made so far: " + made);
            helper.assertTrue(itemsNear(helper, item("minecraft:dirt")) == 0, "the dirt should be used up");
            helper.assertTrue(itemsNear(helper, item("witchery:mutandis")) == 0, "the Mutandis should be used up");
            leave(helper, player);
        });
    }

    @GameTest(template = "platform", batch = "day", timeoutTicks = 200)
    public static void theDreadfulRiteRefusesDaylight(GameTestHelper helper) {
        circle(helper, "witchery:infernal_chalk");
        drop(helper, "minecraft:dirt", 9, DIRT.offset(-2, 0, 0));
        drop(helper, "minecraft:rotten_flesh", 1, DIRT.offset(2, 0, 0));
        drop(helper, "minecraft:bone", 1, DIRT.offset(0, 0, 2));
        drop(helper, "witchery:foul_fume", 1, DIRT.offset(0, 0, -2));
        drop(helper, "minecraft:stick", 1, DIRT.offset(2, 0, 2));
        Zombie zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, DIRT.offset(-2, 0, 2));
        zombie.setPersistenceRequired();
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.LEATHER_HELMET)); // no burning at noon
        ServerPlayer player = player(helper, DIRT.offset(0, 0, -6));
        helper.runAfterDelay(5, () -> helper.useBlock(DIRT, player));
        helper.runAfterDelay(150, () -> {
            int made = itemsNear(helper, SpawningDirt.DREADFUL_DIRT_ITEM.get());
            int dirt = itemsNear(helper, item("minecraft:dirt"));
            BlockState centre = helper.getBlockState(DIRT);
            zombie.discard();
            leave(helper, player);
            helper.assertTrue(made == 0, "the rite ran at noon and made " + made);
            helper.assertTrue(dirt == 9, "the offerings should stay, dirt left " + dirt);
            helper.assertTrue(centre.is(block("witchery:golden_ritual_chalk")), "the Golden Chalk is gone");
            helper.succeed();
        });
    }
}
