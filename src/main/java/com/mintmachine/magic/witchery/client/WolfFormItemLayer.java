package com.mintmachine.magic.witchery.client;

import com.mintmachine.magic.MagicBalance;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.WolfModel;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * A player in Witchery's wolf form carries their main-hand item in the wolf's mouth (owner, 12-30, with a picture of a
 * wolf biting a sword at the grip, the blade out to its left, as ostoboru's 1.7.10 addon "Render Held Item While a
 * Wolf" drew it; none of that addon's code was used). Tools and the like ({@link #HELD_BY_GRIP}) are held that way,
 * facing forward; anything else is carried flat under the jaw, the way a fox carries things.
 */
public class WolfFormItemLayer extends RenderLayer<Wolf, WolfModel<Wolf>> {
    /** Tools and the like, bitten at the grip. */
    public static final TagKey<Item> HELD_BY_GRIP =
            TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(MagicBalance.MOD_ID, "held_by_grip"));

    /** The bite, from the wolf's head pivot in model units: the muzzle's middle, its lower part, toward the front. */
    static final float BITE_X = 1.0F / 16.0F;
    static final float BITE_Y = 2.0F / 16.0F;
    static final float BITE_Z = -3.5F / 16.0F;
    /** A bitten tool's size: a sword about two and a half heads long, as in the picture. */
    static final float TOOL_SCALE = 0.625F;
    /** How far a tool turns from its picture's diagonal, so the blade runs out level to the side, a little raised. */
    static final float TOOL_ROLL = 35.0F;
    /** Where a tool's grip is in its 16-pixel picture: left of and below the middle (a sword's handle, pixel 3.5, 12.5). */
    static final float GRIP = 4.5F / 16.0F;

    /**
     * A carried item, from the head pivot: under the muzzle's middle (the ground view adds two pixels back). As the
     * fox's numbers are for its muzzle.
     */
    static final float CARRY_X = 1.0F / 16.0F;
    static final float CARRY_Y = 3.2F / 16.0F;
    static final float CARRY_Z = -5.0F / 16.0F;

    private final ItemInHandRenderer items;

    public WolfFormItemLayer(RenderLayerParent<Wolf, WolfModel<Wolf>> parent, ItemInHandRenderer items) {
        super(parent);
        this.items = items;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, Wolf wolf, float limbSwing,
            float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        Player owner = FormOwners.wolfOwner(wolf);
        if (owner == null) {
            return;
        }
        ItemStack stack = owner.getMainHandItem();
        if (stack.isEmpty()) {
            return;
        }
        WolfModel<Wolf> model = getParentModel();
        poseStack.pushPose();
        model.head.translateAndRotate(poseStack);
        model.realHead.translateAndRotate(poseStack);
        if (stack.is(HELD_BY_GRIP)) {
            poseStack.translate(BITE_X, BITE_Y, BITE_Z);
            // Model space is upside down and mirrored: this stands the item up. The item frame view (FIXED) then
            // turns its face forward, so its right side, where the blade points, is the wolf's left.
            poseStack.mulPose(Axis.ZP.rotationDegrees(180.0F + TOOL_ROLL));
            poseStack.scale(TOOL_SCALE, TOOL_SCALE, TOOL_SCALE);
            poseStack.translate(-GRIP, GRIP, 0.0F);
            items.renderItem(owner, stack, ItemDisplayContext.FIXED, false, poseStack, buffer, packedLight);
        } else {
            poseStack.translate(CARRY_X, CARRY_Y, CARRY_Z);
            poseStack.mulPose(Axis.XP.rotationDegrees(90.0F));
            items.renderItem(owner, stack, ItemDisplayContext.GROUND, false, poseStack, buffer, packedLight);
        }
        poseStack.popPose();
    }
}
