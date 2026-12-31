package com.mintmachine.magic;

import org.slf4j.Logger;

import com.mintmachine.magic.soil.SpawningSoil;
import com.mintmachine.magic.gates.PortalGates;
import com.mintmachine.magic.twilight.TwilightHooks;
import com.mintmachine.magic.witchery.client.FormItemLayers;
import com.mojang.logging.LogUtils;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Create: Mint &amp; Machine's own magic choices (ported from the pack's KubeJS scripts so a world loads faster):
 * <ul>
 * <li>{@link ForgeEssences}: Hephaestus Forge values for other schools' items
 * (config/mintmachine_magic/forge_essences.json), shown in their tooltips by {@link ForgeTooltips}.</li>
 * <li>Recipes (data in this jar): Forbidden &amp; Arcanus and Thaumaturge ores through Botania's Orechid, Create's
 * Crushing Wheels, Millstone and Mixer and Ars Nouveau's Crush; Enchanted's Quicklime from Hearth &amp; Timber's.</li>
 * <li>Recipe edit files for Pack Tweaks (data in this jar): no starmetal seeds; Enchanted's own Quicklime smelting
 * off.</li>
 * <li>{@link com.mintmachine.magic.twilight.TwilightPortal}: a Twilight Forest portal also takes a mix of flowers and a
 * Mana Pool's worth of mana (config/mintmachine_magic/twilight_portal.json).</li>
 * <li>{@link PortalGates}: the Aether portal (Starmetal frame, Archmage Spell Book, Source from nearby jars, an Astral
 * attunement) and the Undergarden portal (the Verdant Catalyst, mana from nearby pools), and
 * nobody walks into either dimension without that portal's advancement (config/mintmachine_magic/aether_portal.json,
 * undergarden_portal.json).</li>
 * <li>{@link SpawningSoil}: Hexed Soil and Charmed Soil, which spawn the biome's monsters or animals on top
 * (config/mintmachine_magic/spawning_soil.json); the pack makes them with Witchery rituals.</li>
 * <li>{@link FormItemLayers} (client): a player in Witchery's wolf form carries their item in the wolf's mouth, and
 * in werewolf form holds their items in its hands.</li>
 * </ul>
 * Pieces other packs could use live in their own mods (Botania &amp; Ars Nouveau Balance, Thaumaturge OPAC Compat).
 */
@Mod(MagicBalance.MOD_ID)
public final class MagicBalance {
    public static final String MOD_ID = "mintmachine_magic";
    public static final Logger LOG = LogUtils.getLogger();

    public MagicBalance(IEventBus modBus) {
        modBus.addListener(ForgeEssences::onModifyDefaultComponents);
        NeoForge.EVENT_BUS.addListener(ForgeTooltips::onTooltip);
        PortalGates.register();
        SpawningSoil.register(modBus);
        if (FMLEnvironment.dist.isClient() && ModList.get().isLoaded("witchery")) {
            FormItemLayers.register(modBus);
        }
        modBus.addListener(FMLCommonSetupEvent.class, e -> {
            String gates = PortalGates.summary();
            if (!gates.isEmpty()) {
                LOG.info("[Magic Balance] Portal rules in place: {}", gates);
            }
            if (!ModList.get().isLoaded("twilightforest") || !ModList.get().isLoaded("botania")) {
                return;
            }
            if (TwilightHooks.found() > 0) {
                LOG.info("[Magic Balance] Twilight Forest portal price in place (flowers and mana)");
            } else {
                LOG.error("[Magic Balance] Twilight Forest portal hook did not land (TFPortalBlock.tryToCreatePortal "
                        + "changed?): portals only need Twilight Forest's own rules");
            }
        });
    }
}
