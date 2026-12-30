package com.mintmachine.magic.gates;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.aetherteam.aether.block.portal.AetherPortalShape;
import com.mintmachine.magic.MagicBalance;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/**
 * The Aether portal (owner, 12-16): a frame of the blocks in {@code aether:aether_portal_blocks} (the pack's Starmetal
 * Block), lit by right-clicking it with an item from {@code mintmachine_magic:aether_portal_lighters} (the Archmage
 * Spell Book, which isn't used up), by a player attuned to a constellation, while Source Jars within a few blocks hold
 * enough Source, which flows out of them into the portal. The Aether's own lighting with water is switched off in its
 * config ("Disables Aether Portal creation"), and its own lighting items tag stays empty. Settings in
 * config/mintmachine_magic/aether_portal.json (written on first use).
 */
public final class AetherGate {
    private AetherGate() {}

    static final TagKey<Item> LIGHTERS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(MagicBalance.MOD_ID, "aether_portal_lighters"));
    private static final String FILE = "aether_portal.json";
    private static GateRules.AetherSettings settings;

    static synchronized GateRules.AetherSettings settings() {
        if (settings == null) {
            List<String> problems = new ArrayList<>();
            settings = GateRules.aether(
                    PortalGates.readSettings(
                            FILE,
                            GateRules.toJson(GateRules.AETHER_DEFAULTS),
                            "Aether portal. Frame: the block tag aether:aether_portal_blocks. Lit by right-clicking"
                                + " the frame with an item from mintmachine_magic:aether_portal_lighters. source_cost:"
                                + " Source taken from Source Jars within jar_radius blocks (a full jar holds 10,000)."
                                + " advancement: needed to light the portal and to go into the Aether by any portal;"
                                + " advancement_hint finishes the message 'The Aether is closed to you until you ...'."
                                + " 0 turns a cost off. Restart after editing."),
                    problems);
            PortalGates.reportProblems(FILE, problems);
        }
        return settings;
    }

    static String describe() {
        GateRules.AetherSettings s = settings();
        return String.format("%,d Source within %d blocks, needs %s", s.sourceCost(), s.jarRadius(), s.advancement());
    }

    static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        ItemStack stack = event.getItemStack();
        Direction face = event.getFace();
        if (face == null || !stack.is(LIGHTERS)) {
            return;
        }
        Level level = event.getLevel();
        if (level.dimension() != Level.OVERWORLD && !PortalGates.AETHER.equals(level.dimension())) {
            return;
        }
        BlockPos inside = event.getPos().relative(face);
        Optional<AetherPortalShape> shape = AetherPortalShape.findEmptyAetherPortalShape(level, inside,
                Direction.Axis.X);
        if (shape.isEmpty()) {
            return;
        }
        // An empty frame: the item does nothing else here (no spell is cast), on either side
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (level.isClientSide()) {
            return;
        }
        Player player = event.getEntity();
        GateRules.AetherSettings s = settings();
        if (!player.isCreative() && player instanceof ServerPlayer sp && !PortalGates.hasAdvancement(sp,
                s.advancement())) {
            PortalGates.tell(player, Component.literal(GateRules.closed("The Aether", s.hint())));
            return;
        }
        int taken = 0;
        if (s.sourceCost() > 0 && PortalGates.loaded("ars_nouveau")) {
            try {
                if (!ArsSource.take(level, inside, s.jarRadius(), s.sourceCost())) {
                    PortalGates.tell(player, Component.literal(GateRules.shortOf(s.sourceCost(), "Source",
                            "Source Jars", s.jarRadius(), ArsSource.have(level, inside, s.jarRadius()))));
                    return;
                }
                taken = s.sourceCost();
            } catch (RuntimeException | LinkageError e) {
                // Never lock players out over a bug or an Ars Nouveau change; say so in the log instead
                MagicBalance.LOG.error("[Magic Balance] Aether portal Source check failed at {}; lighting it anyway",
                        inside, e);
            }
        }
        shape.get().createPortalBlocks();
        PortalGates.sound(level, inside, "aether", "block.aether_portal.trigger");
        player.swing(event.getHand(), true);
        MagicBalance.LOG.info("[Magic Balance] Aether portal lit at {} in {} by {} ({} Source taken)", inside,
                level.dimension().location(), player.getGameProfile().getName(), taken);
    }
}
