package com.moos2333.casualtinkering.tools;

import com.moos2333.casualtinkering.config.ModConfig;
import com.moos2333.casualtinkering.util.ParticlelessToolAttack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.SoundEvents;
import net.minecraft.inventory.EntityEquipmentSlot;
import net.minecraft.item.EnumAction;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.*;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import slimeknights.tconstruct.library.materials.HandleMaterialStats;
import slimeknights.tconstruct.library.materials.HeadMaterialStats;
import slimeknights.tconstruct.library.materials.Material;
import slimeknights.tconstruct.library.materials.MaterialTypes;
import slimeknights.tconstruct.library.tinkering.Category;
import slimeknights.tconstruct.library.tinkering.PartMaterialType;
import slimeknights.tconstruct.library.tools.SwordCore;
import slimeknights.tconstruct.library.tools.ToolNBT;
import slimeknights.tconstruct.library.traits.ITrait;
import slimeknights.tconstruct.library.utils.EntityUtil;
import slimeknights.tconstruct.library.utils.TagUtil;
import slimeknights.tconstruct.library.utils.TinkerUtil;
import slimeknights.tconstruct.library.utils.ToolHelper;
import slimeknights.tconstruct.tools.TinkerTools;
import com.moos2333.casualtinkering.entity.EntityMagicLance;
import com.moos2333.casualtinkering.entity.EntityMagicSword;

import java.util.List;
import java.util.Random;

public class MagicDevice extends SwordCore {
    public static final float DURABILITY_MODIFIER = 1.0F;
    private static final float MAGIC_DAMAGE_RATIO = 0.1F;

    public MagicDevice() {
        super(PartMaterialType.handle(TinkerTools.toolRod),
                PartMaterialType.head(TinkerTools.swordBlade),
                PartMaterialType.head(TinkerTools.panHead));
        addCategory(Category.WEAPON);
        setRegistryName("casualtinkering", "magicdevice");
        setTranslationKey("casualtinkering.magicdevice");
    }

    @Override
    public EntityEquipmentSlot getEquipmentSlot(ItemStack stack) {
        return EntityEquipmentSlot.CHEST;
    }

    private boolean hasMagicLance(ItemStack stack) {
        return TinkerUtil.hasModifier(TagUtil.getTagSafe(stack), "magic_lance");
    }

    @Override
    public boolean onLeftClickEntity(ItemStack stack, EntityPlayer player, Entity entity) {
        if (ModConfig.particlelessAttack) {
            return ParticlelessToolAttack.attackEntity(stack, this, player, entity);
        }
        return super.onLeftClickEntity(stack, player, entity);
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (hand == EnumHand.OFF_HAND) {
            return new ActionResult<>(EnumActionResult.FAIL, player.getHeldItem(hand));
        }
        ItemStack stack = player.getHeldItem(hand);
        if (ToolHelper.isBroken(stack)) {
            return new ActionResult<>(EnumActionResult.FAIL, stack);
        }
        player.setActiveHand(hand);
        return new ActionResult<>(EnumActionResult.SUCCESS, stack);
    }

    @Override
    public void onPlayerStoppedUsing(ItemStack stack, World world, EntityLivingBase player, int timeLeft) {
        if (world.isRemote) return;
        if (ToolHelper.isBroken(stack)) return;
        int useTime = getMaxItemUseDuration(stack) - timeLeft;
        if (useTime < 30) return;
        float range = 8.0F;
        Vec3d eye = new Vec3d(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        Vec3d look = player.getLook(1.0F);
        RayTraceResult mop = EntityUtil.raytraceEntity(player, eye, look, range, true);
        if (mop == null || mop.typeOfHit != RayTraceResult.Type.ENTITY) return;
        Entity target = mop.entityHit;
        if (target == player) return;
        if (!(target instanceof EntityLivingBase)) return;
        String bladeMaterialId = extractBladeMaterial(stack);

        if (!hasMagicLance(stack)) {
            float totalDamage = ToolHelper.getActualAttack(stack);
            float magicDamage = totalDamage * 0.35F;
            boolean fromPlayer = world.rand.nextBoolean();
            for (int i = 0; i < 3; i++) {
                spawnMagicSword(world, player, (EntityLivingBase) target, magicDamage, bladeMaterialId, fromPlayer);
            }
        } else {
            float baseDamage = ToolHelper.getActualAttack(stack);
            float finalDamage = baseDamage;
            List<ITrait> traits = TinkerUtil.getTraitsOrdered(stack);
            for (ITrait trait : traits) {
                finalDamage = trait.damage(stack, player, (EntityLivingBase) target, baseDamage, finalDamage, false);
            }
            EntityMagicLance lance = new EntityMagicLance(world, player, (EntityLivingBase) target, finalDamage,
                    target.posX, target.posY + 3.0, target.posZ, bladeMaterialId);
            world.spawnEntity(lance);
        }

        if (player instanceof EntityPlayer && !((EntityPlayer) player).isCreative()) {
            ToolHelper.damageTool(stack, 1, player);
        }
        world.playSound(null, player.getPosition(), SoundEvents.ENTITY_PLAYER_ATTACK_STRONG, SoundCategory.PLAYERS, 1.0F, 1.0F);
    }

    @Override
    public int getMaxItemUseDuration(ItemStack stack) {
        return 72000;
    }

    @Override
    public EnumAction getItemUseAction(ItemStack stack) {
        return EnumAction.BOW;
    }

    @Override
    public float damagePotential() {
        return 1.0F;
    }

    @Override
    public double attackSpeed() {
        return 1.8D;
    }

    @Override
    public float knockback() {
        return 0.33F;
    }

    @Override
    public int[] getRepairParts() {
        return new int[]{1, 2};
    }

    @Override
    public float getRepairModifierForPart(int index) {
        return index == 1 || index == 2 ? 0.5F : 1.0F;
    }

    @Override
    public boolean dealDamage(ItemStack stack, EntityLivingBase player, Entity entity, float damage) {
        boolean hit;
        if (player instanceof EntityPlayer) {
            hit = dealMagicDamage(DamageSource.causePlayerDamage((EntityPlayer) player), entity, damage);
            if (hit && !player.world.isRemote && entity instanceof EntityLivingBase) {
                EntityPlayer thePlayer = (EntityPlayer) player;
                if (thePlayer.getCooledAttackStrength(0.0F) == 1.0F) {
                    float totalDamage = ToolHelper.getActualAttack(stack);
                    float magicDamage = totalDamage * 0.5F;
                    String bladeMaterialId = extractBladeMaterial(stack);
                    spawnMagicSword(player.world, player, (EntityLivingBase) entity, magicDamage, bladeMaterialId, false);
                }
            }
        } else {
            hit = dealMagicDamage(DamageSource.causeMobDamage(player), entity, damage);
        }
        return hit;
    }

    private boolean dealMagicDamage(DamageSource source, Entity target, float damage) {
        float normalDamage = damage * (1.0F - MAGIC_DAMAGE_RATIO);
        float magicDamage = damage * MAGIC_DAMAGE_RATIO;
        boolean hit = target.attackEntityFrom(source, normalDamage);
        if (hit && target instanceof EntityLivingBase) {
            EntityLivingBase targetLiving = (EntityLivingBase) target;
            int hurtResistantTime = targetLiving.hurtResistantTime;
            float lastDamage = targetLiving.lastDamage;
            targetLiving.hurtResistantTime = 0;
            targetLiving.lastDamage = 0;
            targetLiving.attackEntityFrom(source.setDamageBypassesArmor().setMagicDamage(), magicDamage);
            targetLiving.hurtResistantTime = Math.max(hurtResistantTime, targetLiving.hurtResistantTime);
            targetLiving.lastDamage = Math.max(lastDamage, targetLiving.lastDamage);
        }
        return hit;
    }

    @Override
    public ToolNBT buildTagData(List<Material> materials) {
        HandleMaterialStats handle = materials.get(0).getStatsOrUnknown(MaterialTypes.HANDLE);
        HeadMaterialStats blade = materials.get(1).getStatsOrUnknown(MaterialTypes.HEAD);
        HeadMaterialStats disk = materials.get(2).getStatsOrUnknown(MaterialTypes.HEAD);
        ToolNBT data = new ToolNBT();
        data.head(blade, disk);
        data.handle(handle);
        data.attack = 1.5F + blade.attack * 0.25F + disk.attack * 0.6F;
        data.durability *= DURABILITY_MODIFIER;
        return data;
    }

    public String extractBladeMaterial(ItemStack stack) {
        String bladeMaterialId = "manyullyn";
        NBTTagCompound root = TagUtil.getTagSafe(stack);
        NBTTagList materialsTagList = TagUtil.getBaseMaterialsTagList(root);
        if (materialsTagList.tagCount() > 1) {
            bladeMaterialId = materialsTagList.getStringTagAt(1);
        }
        return bladeMaterialId;
    }

    public static void spawnMagicSword(World world, EntityLivingBase shooter, EntityLivingBase target,
                                       float damage, String materialId, boolean direct) {
        Random rand = world.rand;
        double angle = rand.nextDouble() * 2 * Math.PI;
        double radius = 2.0;
        double offsetX = radius * Math.cos(angle);
        double offsetZ = radius * Math.sin(angle);
        double x, z;
        if (direct) {
            x = shooter.posX + offsetX * 0.75;
            z = shooter.posZ + offsetZ * 0.75;
        } else {
            x = target.posX + offsetX;
            z = target.posZ + offsetZ;
        }
        double y = target.posY + 1.5;
        EntityMagicSword sword = new EntityMagicSword(world, shooter, target, damage, x, y, z, materialId, direct);
        world.spawnEntity(sword);
    }

    @Mod.EventBusSubscriber
    public static class CoopHandler {
        private static final int COOP_COOLDOWN_TICKS = 10;
        private static final float BASE_ATTACK_SPEED = 1.8F;

        @SubscribeEvent
        public static void onLivingHurt(LivingHurtEvent event) {
            if (event.getEntity().world.isRemote) return;
            if (event.getSource().getDamageType().equals("magic_sword")) return;
            if (!(event.getSource().getTrueSource() instanceof EntityPlayer)) return;
            EntityPlayer player = (EntityPlayer) event.getSource().getTrueSource();

            ItemStack deviceStack = player.getHeldItemOffhand();
            if (!(deviceStack.getItem() instanceof MagicDevice)) {
                deviceStack = player.getItemStackFromSlot(EntityEquipmentSlot.CHEST);
                if (!(deviceStack.getItem() instanceof MagicDevice)) {
                    return;
                }
            }
            if (ToolHelper.isBroken(deviceStack)) return;
            if (player.getCooldownTracker().hasCooldown(deviceStack.getItem())) return;

            ItemStack mainhand = player.getHeldItemMainhand();
            if (mainhand.isEmpty()) return;
            boolean isSword = mainhand.getItem() instanceof ItemSword || mainhand.getItem() instanceof SwordCore;
            if (!isSword) return;

            float actualSpeed = ToolHelper.getActualAttackSpeed(deviceStack);
            float ratio = MathHelper.clamp((actualSpeed - BASE_ATTACK_SPEED) / BASE_ATTACK_SPEED, 0.0F, 1.0F);
            int cooldownTicks = (int) (COOP_COOLDOWN_TICKS * (1.0F - 0.5F * ratio));
            player.getCooldownTracker().setCooldown(deviceStack.getItem(), cooldownTicks);

            if (!player.isCreative()) {
                ToolHelper.damageTool(deviceStack, 1, player);
            }

            MagicDevice device = (MagicDevice) deviceStack.getItem();
            float totalDamage = ToolHelper.getActualAttack(deviceStack);
            float mainDamage = event.getAmount();
            float magicDamage = totalDamage * 0.33F + mainDamage * 0.1F;
            String bladeMaterialId = device.extractBladeMaterial(deviceStack);
            spawnMagicSword(player.world, player, event.getEntityLiving(), magicDamage, bladeMaterialId, false);
        }
    }
}