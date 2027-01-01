package com.mintmachine.magic.soil;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import com.mintmachine.magic.soil.SoilRules.Kind;
import com.mintmachine.magic.soil.SoilRules.Outcome;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.util.random.WeightedRandom;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;

/**
 * Hexed Soil (this biome's monsters) and Charmed Soil (its animals). On each random tick, and now and then a little
 * after one (settings), the block tries to spawn one mob on top: a player has to be near, fewer than the cap of that
 * kind of mob may be around, the mob has to be one that walks on the ground, fits on the spot and isn't in
 * {@code mintmachine_magic:spawning_soil_never} (bosses). The mob's own light and ground rules are skipped, as for Mob
 * Grinding Utils' blocks: Hexed Soil works up to light 9 (settings), Charmed Soil in any light. Hexed Soil under the
 * open sky by day burns back to plain dirt. Biomes list some peaceful mobs as monsters (Quark's Stonelings and
 * Toretoises); Hexed Soil leaves those out.
 * Nothing spawns while the {@code doMobSpawning} game rule is off, and Hexed Soil does nothing on Peaceful.
 */
public class SpawningSoilBlock extends Block {
    private static final int SOONEST_TRY = 200;
    private static final int LATEST_TRY = 600;
    /** Whether a kind of mob is marked as an enemy; only a mob itself can tell. */
    private static final Map<EntityType<?>, Boolean> ENEMIES = new ConcurrentHashMap<>();

    private final Kind kind;

    public SpawningSoilBlock(Kind kind, Properties properties) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    public MobCategory category() {
        return kind == Kind.HEXED ? MobCategory.MONSTER : MobCategory.CREATURE;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        attempt(level, pos, random);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        attempt(level, pos, random);
    }

    private void attempt(ServerLevel level, BlockPos pos, RandomSource random) {
        SoilRules.Settings s = SpawningSoil.settings();
        if (SoilRules.burns(kind, s, level.isDay(), level.canSeeSky(pos.above()))) {
            burn(level, pos);
            return;
        }
        trySpawn(level, pos, random, s);
        if (SoilRules.again(s, random.nextDouble())) {
            level.scheduleTick(pos, this, random.nextIntBetweenInclusive(SOONEST_TRY, LATEST_TRY));
        }
    }

    /** Turns into plain dirt with smoke and a hiss. */
    public static void burn(ServerLevel level, BlockPos pos) {
        level.setBlockAndUpdate(pos, Blocks.DIRT.defaultBlockState());
        level.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.6F, 0.8F);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 8, 0.3,
                0.1, 0.3, 0.01);
        level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 4, 0.3, 0.05,
                0.3, 0.01);
    }

    /** One try at spawning a mob on top; says why nothing came if nothing did. */
    public Outcome trySpawn(ServerLevel level, BlockPos pos, RandomSource random, SoilRules.Settings s) {
        BlockPos spot = pos.above();
        double cx = pos.getX() + 0.5;
        double cy = pos.getY() + 1.0;
        double cz = pos.getZ() + 0.5;
        MobCategory category = category();
        boolean spawningOn = level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING);
        boolean playerNear = s.playerRange() <= 0 || level.hasNearbyAlivePlayer(cx, cy, cz, s.playerRange());
        int light = level.getMaxLocalRawBrightness(spot);
        int nearby = level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(s.nearbyRadius()),
                m -> m.isAlive() && m.getType().getCategory() == category).size();
        SoilRules.Facts facts = new SoilRules.Facts(spawningOn, level.getDifficulty() == Difficulty.PEACEFUL,
                playerNear, light, nearby, random.nextDouble());
        Outcome outcome = SoilRules.check(kind, s, facts);
        if (outcome != Outcome.SPAWNED) {
            return outcome;
        }

        List<MobSpawnSettings.SpawnerData> fits = new ArrayList<>();
        for (MobSpawnSettings.SpawnerData data : level.getBiome(pos).value().getMobSettings().getMobs(category)
                .unwrap()) {
            if (fits(level, spot, data.type) && (kind == Kind.CHARMED || hostile(level, data.type))) {
                fits.add(data);
            }
        }
        Optional<MobSpawnSettings.SpawnerData> pick = WeightedRandom.getRandomItem(random, fits);
        if (pick.isEmpty()) {
            return Outcome.NOTHING_FITS;
        }
        Entity entity = pick.get().type.create(level);
        if (!(entity instanceof Mob mob)) {
            if (entity != null) {
                entity.discard();
            }
            return Outcome.NOTHING_FITS;
        }
        mob.moveTo(cx, cy, cz, random.nextFloat() * 360.0F, 0.0F);
        mob.yHeadRot = mob.getYRot();
        mob.yBodyRot = mob.getYRot();
        // Other mods may veto the spot (claims, spawn rules); left to us, only room to stand is checked
        MobSpawnEvent.PositionCheck check = new MobSpawnEvent.PositionCheck(mob, level, MobSpawnType.NATURAL, null);
        NeoForge.EVENT_BUS.post(check);
        boolean allowed = check.getResult() == MobSpawnEvent.PositionCheck.Result.DEFAULT
                ? mob.checkSpawnObstruction(level)
                : check.getResult() == MobSpawnEvent.PositionCheck.Result.SUCCEED;
        if (!allowed) {
            mob.discard();
            return Outcome.CANCELLED;
        }
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(spot), MobSpawnType.NATURAL, null);
        if (mob.isSpawnCancelled() || !level.tryAddFreshEntityWithPassengers(mob)) {
            mob.discard();
            return Outcome.CANCELLED;
        }
        ParticleOptions puff = kind == Kind.HEXED ? ParticleTypes.SMOKE : ParticleTypes.HAPPY_VILLAGER;
        level.sendParticles(puff, cx, cy + 0.2, cz, 6, 0.3, 0.3, 0.3, 0.02);
        return Outcome.SPAWNED;
    }

    /** A mob that walks on the ground, isn't kept off the soil by the pack, and has room on top. */
    public static boolean fits(ServerLevel level, BlockPos spot, EntityType<?> type) {
        if (type.is(SpawningSoil.NEVER) || !type.canSummon()
                || SpawnPlacements.getPlacementType(type) != SpawnPlacementTypes.ON_GROUND
                || !SpawnPlacementTypes.ON_GROUND.isSpawnPositionOk(level, spot, type)) {
            return false;
        }
        return level.noCollision(type.getSpawnAABB(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5));
    }

    /**
     * A mob for Hexed Soil: counted among the monsters (others wouldn't count toward the cap) and an enemy. Endermen
     * and zombified piglins are, though they leave players alone at first.
     */
    public static boolean hostile(ServerLevel level, EntityType<?> type) {
        if (type.getCategory() != MobCategory.MONSTER || type.is(SpawningSoil.HEXED_NEVER)) {
            return false;
        }
        return type.is(SpawningSoil.HEXED_ALSO) || ENEMIES.computeIfAbsent(type, t -> {
            Entity entity = t.create(level);
            if (entity != null) {
                entity.discard();
            }
            return entity instanceof Enemy;
        });
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(kind == Kind.HEXED ? 12 : 20) != 0 || !level.getBlockState(pos.above()).isAir()) {
            return;
        }
        double x = pos.getX() + random.nextDouble();
        double z = pos.getZ() + random.nextDouble();
        if (kind == Kind.HEXED) {
            level.addParticle(ParticleTypes.SMOKE, x, pos.getY() + 1.02, z, 0.0, 0.02, 0.0);
        } else {
            level.addParticle(ParticleTypes.HAPPY_VILLAGER, x, pos.getY() + 1.1, z, 0.0, 0.0, 0.0);
        }
    }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, List<Component> lines,
            TooltipFlag flag) {
        String key = getDescriptionId() + ".tooltip";
        lines.add(Component.translatable(key + ".1").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(key + ".2").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(key + ".3").withStyle(ChatFormatting.GRAY));
    }
}
