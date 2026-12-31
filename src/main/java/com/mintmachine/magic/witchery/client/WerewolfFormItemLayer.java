package com.mintmachine.magic.witchery.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * A player in Witchery's werewolf form holds their items: the main hand in their main arm, the off hand in the other
 * (owner, 12-30: "Wolf and werewolf forms"). Witchery's werewolf model is a humanoid one whose arms each have a
 * forearm child (right_arm_2, left_arm_2); the item goes where the forearm ends, held the way a player holds it.
 */
public class WerewolfFormItemLayer<T extends LivingEntity, M extends HumanoidModel<T>> extends RenderLayer<T, M> {
    /** The hand, from a forearm's pivot in model units: its end (y) and middle (x), two pixels forward (z). */
    static final float HAND_X = 2.0F / 16.0F;
    static final float HAND_Y = 11.0F / 16.0F;
    static final float HAND_Z = -2.5F / 16.0F;

    private final ItemInHandRenderer items;

    public WerewolfFormItemLayer(RenderLayerParent<T, M> parent, ItemInHandRenderer items) {
        super(parent);
        this.items = items;
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight, T werewolf, float limbSwing,
            float limbSwingAmount, float partialTicks, float ageInTicks, float netHeadYaw, float headPitch) {
        Player owner = FormOwners.werewolfOwner(werewolf);
        if (owner == null) {
            return;
        }
        HumanoidArm main = owner.getMainArm();
        hold(poseStack, buffer, packedLight, owner, owner.getMainHandItem(), main);
        hold(poseStack, buffer, packedLight, owner, owner.getOffhandItem(), main.getOpposite());
    }

    private void hold(PoseStack poseStack, MultiBufferSource buffer, int packedLight, Player owner, ItemStack stack,
            HumanoidArm arm) {
        if (stack.isEmpty()) {
            return;
        }
        boolean left = arm == HumanoidArm.LEFT;
        ModelPart upper = left ? getParentModel().leftArm : getParentModel().rightArm;
        String forearm = left ? "left_arm_2" : "right_arm_2";
        poseStack.pushPose();
        upper.translateAndRotate(poseStack);
        if (upper.hasChild(forearm)) {
            upper.getChild(forearm).translateAndRotate(poseStack);
            poseStack.translate(left ? -HAND_X : HAND_X, HAND_Y, HAND_Z);
        } else { // a plain humanoid arm, as a player's
            poseStack.translate(left ? 1.0F / 16.0F : -1.0F / 16.0F, 10.0F / 16.0F, -2.0F / 16.0F);
        }
        poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0F));
        items.renderItem(owner, stack,
                left ? ItemDisplayContext.THIRD_PERSON_LEFT_HAND : ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, left,
                poseStack, buffer, packedLight);
        poseStack.popPose();
    }
}
