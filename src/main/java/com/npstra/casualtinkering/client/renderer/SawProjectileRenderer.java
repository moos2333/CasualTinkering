package com.npstra.casualtinkering.client.renderer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.npstra.casualtinkering.entity.SawProjectile;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

import java.util.HashMap;
import java.util.Map;

public class SawProjectileRenderer extends EntityRenderer<SawProjectile> {
    private static final Item SAW_BLADE = ForgeRegistries.ITEMS.getValue(ResourceLocation.tryBuild("casualtinkering", "saw_blade"));
    private static final ItemStack FALLBACK = new ItemStack(Items.IRON_INGOT);

    private final ItemRenderer itemRenderer;
    private final Map<String, ItemStack> blades = new HashMap<>();

    public SawProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.itemRenderer = context.getItemRenderer();
    }

    private ItemStack getBlade(String material) {
        return this.blades.computeIfAbsent(material, key -> {
            MaterialVariantId variant = MaterialVariantId.tryParse(key);
            if (variant == null || !(SAW_BLADE instanceof IMaterialItem part)) return FALLBACK;
            return part.withMaterial(variant);
        });
    }

    @Override
    public void render(SawProjectile entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int light) {
        poseStack.pushPose();
        poseStack.scale(0.9f, 0.9f, 0.9f);
        float pitch = Mth.lerp(partialTicks, entity.xRotO, entity.getXRot());
        poseStack.mulPose(Axis.YP.rotationDegrees(yaw));
        poseStack.mulPose(Axis.XP.rotationDegrees(pitch));
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0f));
        poseStack.mulPose(Axis.ZP.rotationDegrees((entity.tickCount + partialTicks) * 40.0f));
        poseStack.translate(0.0f, -0.125f, 0.0f);
        this.itemRenderer.renderStatic(getBlade(entity.getMaterial()), ItemDisplayContext.GROUND, light, OverlayTexture.NO_OVERLAY, poseStack, buffer, entity.level(), entity.getId());
        poseStack.popPose();
        super.render(entity, yaw, partialTicks, poseStack, buffer, light);
    }

    @Override
    public ResourceLocation getTextureLocation(SawProjectile entity) {
        return InventoryMenu.BLOCK_ATLAS;
    }
}
