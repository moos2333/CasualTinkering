package com.npstra.casualtinkering.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public class SawProjectile extends Projectile {
    private static final EntityDataAccessor<String> MATERIAL = SynchedEntityData.defineId(SawProjectile.class, EntityDataSerializers.STRING);

    private static final int MAX_LIFE = 40;
    private static final int MAX_HITS = 4;
    private static final float DAMAGE_STEP = 0.25f;

    private ItemStack toolStack = ItemStack.EMPTY;
    private IToolStackView tool;
    private float baseDamage;
    private int hitCount;
    private InteractionHand hand = InteractionHand.MAIN_HAND;
    private final Set<UUID> hitTargets = new HashSet<>();

    public SawProjectile(EntityType<? extends SawProjectile> type, Level level) {
        super(type, level);
        this.setNoGravity(true);
    }

    public SawProjectile(Level level, Player shooter, ItemStack stack, IToolStackView tool, float damage, float velocity, String material, InteractionHand hand) {
        this(com.npstra.casualtinkering.init.ModEntities.SAW_PROJECTILE.get(), level);
        this.setOwner(shooter);
        this.toolStack = stack.copy();
        this.tool = tool;
        this.hand = hand;
        this.baseDamage = damage;
        this.entityData.set(MATERIAL, material == null ? "" : material);
        Vec3 eye = shooter.getEyePosition();
        this.setPos(eye.x, eye.y - 0.1, eye.z);
        this.shootFromRotation(shooter, shooter.getXRot(), shooter.getYRot(), 0.0f, velocity, 0.0f);
    }

    public String getMaterial() {
        return this.entityData.get(MATERIAL);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(MATERIAL, "");
    }

    @Override
    public void tick() {
        super.tick();
        if (this.tickCount > MAX_LIFE) {
            this.discard();
            return;
        }
        if (!this.level().isClientSide) {
            Entity owner = this.getOwner();
            HitResult hit = ProjectileUtil.getHitResultOnMoveVector(this, e -> e != owner && !(e instanceof Projectile));
            if (hit.getType() != HitResult.Type.MISS) {
                this.onHit(hit);
                if (this.isRemoved()) return;
            }
        }
        Vec3 motion = this.getDeltaMovement();
        this.setPos(this.getX() + motion.x, this.getY() + motion.y, this.getZ() + motion.z);
    }

    @Override
    protected void onHit(HitResult hit) {
        if (hit.getType() == HitResult.Type.ENTITY) {
            Entity target = ((EntityHitResult) hit).getEntity();
            if (target == this.getOwner() || !(target instanceof LivingEntity living)) return;
            if (!this.hitTargets.add(target.getUUID())) return;

            float damage = this.baseDamage * (1.0f - DAMAGE_STEP * this.hitCount);
            if (this.inheritTraits() && this.getOwner() instanceof Player player) {
                ItemStack original = player.getItemInHand(this.hand);
                try {
                    player.setItemInHand(this.hand, this.toolStack);
                    ToolAttackContext context = ToolAttackContext.attacker(player)
                            .target(living)
                            .hand(this.hand)
                            .baseDamage(damage)
                            .cooldown(1.0f)
                            .projectile(this)
                            .build();
                    ToolAttackUtil.performAttack(this.tool, context);
                } finally {
                    player.setItemInHand(this.hand, original);
                }
            } else {
                living.hurt(this.damageSources().thrown(this, this.getOwner()), damage);
            }

            this.hitCount++;
            if (this.hitCount >= MAX_HITS) this.discard();
        } else {
            this.discard();
        }
    }

    private boolean inheritTraits() {
        return this.tool != null && !this.toolStack.isEmpty();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (!this.toolStack.isEmpty()) tag.put("stack", this.toolStack.save(new CompoundTag()));
        tag.putFloat("damage", this.baseDamage);
        tag.putInt("hits", this.hitCount);
        tag.putInt("hand", this.hand == InteractionHand.MAIN_HAND ? 0 : 1);
        tag.putString("material", this.getMaterial());
        ListTag targets = new ListTag();
        for (UUID id : this.hitTargets) targets.add(StringTag.valueOf(id.toString()));
        tag.put("targets", targets);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("stack")) {
            this.toolStack = ItemStack.of(tag.getCompound("stack"));
            this.tool = ToolStack.from(this.toolStack);
        }
        if (tag.contains("damage")) this.baseDamage = tag.getFloat("damage");
        if (tag.contains("hits")) this.hitCount = tag.getInt("hits");
        if (tag.contains("hand")) this.hand = tag.getInt("hand") == 0 ? InteractionHand.MAIN_HAND : InteractionHand.OFF_HAND;
        if (tag.contains("material")) this.entityData.set(MATERIAL, tag.getString("material"));
        this.hitTargets.clear();
        if (tag.contains("targets", Tag.TAG_LIST)) {
            ListTag targets = tag.getList("targets", Tag.TAG_STRING);
            for (Tag t : targets) {
                UUID id = UUID.fromString(t.getAsString());
                this.hitTargets.add(id);
            }
        }
    }
}
