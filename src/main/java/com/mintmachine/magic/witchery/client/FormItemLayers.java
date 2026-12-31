package com.mintmachine.magic.witchery.client;

import com.mintmachine.magic.MagicBalance;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.WolfRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Held items in Witchery's wolf and werewolf forms (client only; set up when Witchery is installed): a layer on the
 * wolf renderer and one on Witchery's werewolf renderer. Each draws only for the stand-in of a transformed player.
 */
public final class FormItemLayers {
    private FormItemLayers() {}

    static final ResourceLocation WEREWOLF = ResourceLocation.fromNamespaceAndPath("witchery", "werewolf");

    public static void register(IEventBus modBus) {
        modBus.addListener(EntityRenderersEvent.AddLayers.class, FormItemLayers::onAddLayers);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        ItemInHandRenderer items = event.getContext().getItemInHandRenderer();
        EntityRenderer<?> wolf = event.getRenderer(EntityType.WOLF);
        if (wolf instanceof WolfRenderer renderer) {
            renderer.addLayer(new WolfFormItemLayer(renderer, items));
        } else {
            MagicBalance.LOG.warn("[Magic Balance] The wolf renderer isn't vanilla's ({}); wolf form won't show held "
                    + "items", wolf == null ? "none" : wolf.getClass().getName());
        }
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(WEREWOLF).orElse(null);
        EntityRenderer<?> werewolf = type == null ? null : event.getRenderer(type);
        if (werewolf instanceof LivingEntityRenderer living && living.getModel() instanceof HumanoidModel) {
            living.addLayer(new WerewolfFormItemLayer<LivingEntity, HumanoidModel<LivingEntity>>(living, items));
        } else {
            MagicBalance.LOG.warn("[Magic Balance] No humanoid werewolf renderer from Witchery; werewolf form won't "
                    + "show held items");
        }
    }
}
