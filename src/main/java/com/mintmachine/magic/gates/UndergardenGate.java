package com.mintmachine.magic.gates;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import com.mintmachine.magic.MagicBalance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import quek.undergarden.block.portal.UndergardenPortalShape;
import quek.undergarden.item.CatalystItem;

/**
 * The Undergarden portal (owner, 12-16): the Undergarden's own frame ({@code undergarden:portal_frame_blocks}, stone
 * and deepslate bricks), lit by right-clicking it with an item from {@code
 * mintmachine_magic:undergarden_portal_lighters} (the pack's Verdant Catalyst, kept), by a player who has the
 * advancement (the pack makes it "get a Verdant Catalyst", which only an Enchanted rite makes), while Mana Pools within
 * a few blocks hold enough mana, which is taken. The Undergarden's Catalyst and Crumbling Catalyst no longer light it
 * (their recipes are removed by the pack). Settings in config/mintmachine_magic/undergarden_portal.json (written on
 * first use).
 */
public final class UndergardenGate {
    private UndergardenGate() {}

    static final TagKey<Item> LIGHTERS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(MagicBalance.MOD_ID, "undergarden_portal_lighters"));
    /** The Undergarden's own lighters, which this replaces. */
    static final Set<ResourceLocation> OLD_LIGHTERS = Set.of(
            ResourceLocation.fromNamespaceAndPath("undergarden", "catalyst"),
            ResourceLocation.fromNamespaceAndPath("undergarden", "crumbling_catalyst"));
    private static final String FILE = "undergarden_portal.json";
    private static GateRules.UndergardenSettings settings;

    static synchronized GateRules.UndergardenSettings settings() {
        if (settings == null) {
            List<String> problems = new ArrayList<>();
            settings = GateRules.undergarden(
                    PortalGates.readSettings(
                            FILE,
                            GateRules.toJson(GateRules.UNDERGARDEN_DEFAULTS),
                            "Undergarden portal. Frame: the block tag undergarden:portal_frame_blocks. Lit by"
                                + " right-clicking the frame with an item from"
                                + " mintmachine_magic:undergarden_portal_lighters (used up if use_up_lighter)."
                                + " mana_cost: mana taken from Mana Pools within pool_radius blocks (a full pool holds"
                                + " 1,000,000). advancement: needed to light the portal and to go into the Undergarden"
                                + " by any portal; advancement_hint finishes the message 'The Undergarden is closed to"
                                + " you until you ...'. 0 turns a cost off. Restart after editing."),
                    problems);
            PortalGates.reportProblems(FILE, problems);
        }
        return settings;
    }

    static String describe() {
        GateRules.UndergardenSettings s = settings();
        return String.format("%,d mana within %d blocks, needs %s", s.manaCost(), s.poolRadius(), s.advancement());
    }

    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        Direction face = event.getFace();
        if (face == null || stack.isEmpty()) {
            return;
        }
        boolean lighter = stack.is(LIGHTERS);
        boolean old = OLD_LIGHTERS.contains(BuiltInRegistries.ITEM.getKey(stack.getItem()));
        if (!lighter && !old) {
            return;
        }
        Level level = event.getLevel();
        if (level.dimension() != Level.OVERWORLD && !PortalGates.UNDERGARDEN.equals(level.dimension())) {
            return;
        }
        BlockPos inside = event.getPos().relative(face);
        Optional<UndergardenPortalShape> shape = CatalystItem.findPortalShape(level, inside,
                s -> s.isValid() && s.getPortalBlocks() == 0, Direction.Axis.X);
        if (shape.isEmpty()) {
            return;
        }
        event.setCanceled(true);
        Player player = event.getEntity();
        if (old && !lighter) {
            event.setCancellationResult(InteractionResult.FAIL);
            if (!level.isClientSide()) {
                PortalGates.tell(player, Component.literal("This no longer opens the Undergarden: light the frame "
                        + "with ").append(lighterName()).append(" beside full Mana Pools."));
            }
            return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide()) {
            return;
        }
        GateRules.UndergardenSettings s = settings();
        if (!player.isCreative() && player instanceof ServerPlayer sp && !PortalGates.hasAdvancement(sp,
                s.advancement())) {
            PortalGates.tell(player, Component.literal(GateRules.closed("The Undergarden", s.hint())));
            return;
        }
        long taken = 0;
        if (s.manaCost() > 0 && PortalGates.loaded("botania")) {
            try {
                long have = BotaniaMana.take(level, inside, s.poolRadius(), s.manaCost());
                if (have >= 0) {
                    PortalGates.tell(player, Component.literal(GateRules.shortOf(s.manaCost(), "mana",
                            "Mana Pools", s.poolRadius(), have)));
                    return;
                }
                taken = s.manaCost();
            } catch (RuntimeException | LinkageError e) {
                // Never lock players out over a bug or a Botania change; say so in the log instead
                MagicBalance.LOG.error("[Magic Balance] Undergarden portal mana check failed at {}; lighting it anyway",
                        inside, e);
            }
        }
        shape.get().createPortalBlocks();
        PortalGates.sound(level, inside, "undergarden", "block.undergarden_portal.activate");
        if (s.useUpLighter() && !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        player.swing(event.getHand(), true);
        MagicBalance.LOG.info("[Magic Balance] Undergarden portal lit at {} in {} by {} ({} mana taken)", inside,
                level.dimension().location(), player.getGameProfile().getName(), taken);
    }

    /** The first lighter's name, as the player's client shows it. */
    private static Component lighterName() {
        return BuiltInRegistries.ITEM.getTag(LIGHTERS)
                .flatMap(set -> set.stream().findFirst())
                .map(h -> (Component) h.value().getDescription())
                .orElse(Component.literal("the portal's lighter"));
    }
}
