package mmt007.mods.slingshots.world.entity;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundGameEventPacket;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.Unit;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ItemSupplier;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileDeflection;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.*;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.*;

public class SlingProjectile extends Projectile implements ItemSupplier {
    private static final EntityDataAccessor<ItemStack> ITEM = SynchedEntityData.defineId(SlingProjectile.class, EntityDataSerializers.ITEM_STACK);
    private static final EntityDataAccessor<Byte> ID_FLAGS = SynchedEntityData.defineId(SlingProjectile.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> IN_GROUND = SynchedEntityData.defineId(SlingProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final int FLAG_NO_PHYSICS = 0b00000010;
    private static final double BOUNCE_FACTOR = 0.6d;
    private static final float WATER_FRICTION = 0.6f;
    private static final float AIR_FRICTION = 0.95f;
    private final SoundEvent soundEvent = getDefaultHitGroundSoundEvent();

    public AbstractArrow.Pickup pickup = AbstractArrow.Pickup.DISALLOWED;
    private ItemStack slingshot = null;
    private boolean shouldDrop = false;

    private BlockState lastBlockState;
    private int life;

    public SlingProjectile(EntityType<SlingProjectile> entityType, Level level){
        super(entityType, level);
    }

    public SlingProjectile(
        Level level, LivingEntity user,
        @Nullable ItemStack slingshot,
        ItemStack item, boolean shouldDrop
    ) {
        super(SEntityTypes.SLINGSHOT_PROJECTILE, level);
        this.shouldDrop = shouldDrop;
        this.applyComponentsFromItemStack(item);
        this.setItem(item);

        Unit unit = item.remove(DataComponents.INTANGIBLE_PROJECTILE);
        if (unit != null) this.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;

        this.setOwner(user);
        this.setPos(user.getX(), user.getEyeY() - 0.1F, user.getZ());

        if (slingshot != null && level instanceof ServerLevel) {
            if (slingshot.isEmpty())
                throw new IllegalArgumentException("Invalid weapon firing an arrow");

            this.slingshot = slingshot.copy();
        }
    }

    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(ITEM, getDefaultPickupItem());
        builder.define(ID_FLAGS, (byte)0);
        builder.define(IN_GROUND, false);
    }

    @Override
    protected void addAdditionalSaveData(@NonNull ValueOutput valueOutput) {
        super.addAdditionalSaveData(valueOutput);
        if (!this.getItem().isEmpty())
            valueOutput.store("item", ItemStack.CODEC, this.getItem());
    }

    @Override
    protected void readAdditionalSaveData(@NonNull ValueInput valueInput) {
        super.readAdditionalSaveData(valueInput);

        var item = valueInput.read("item", ItemStack.CODEC);
        item.ifPresent(this::setItem);
    }

    //-------------------------------------------------------------------------------------------

    public void tick() {
        var has_physics = !this.isNoPhysics();
        var velocity = this.getDeltaMovement();
        var block_position = this.blockPosition();
        var in_block = this.level().getBlockState(block_position);

        if (!in_block.isAir() && has_physics) {
            VoxelShape voxelShape = in_block.getCollisionShape(this.level(), block_position);

            if (!voxelShape.isEmpty()) {
                Vec3 vec32 = this.position();

                for (AABB aABB : voxelShape.toAabbs()) {
                    if (aABB.move(block_position).contains(vec32)) {
                        this.setDeltaMovement(Vec3.ZERO);
                        this.setInGround(true);
                        break;
                    }
                }
            }
        }

        if (this.isInWaterOrRain()) this.clearFire();

        if (this.isInGround() && has_physics) {
            if (!this.level().isClientSide()) {
                if (this.lastBlockState != in_block && this.shouldFall()) this.startFalling();
                else this.tickDespawn();
            }

            if (this.isAlive()) this.applyEffectsFromBlocks();
            if (!this.level().isClientSide())
                this.setSharedFlagOnFire(this.getRemainingFireTicks() > 0);


        } else {
            var position = this.position();

            if (this.isInWater()) {
                this.applyInertia(WATER_FRICTION);
                this.addBubbleParticles(position);
            }

            float xRot = (float)(Mth.atan2(velocity.y, velocity.horizontalDistance()) * 180.0F / (float)Math.PI);
            float yRot;

            if (!has_physics) yRot = (float)(Mth.atan2(-velocity.x, -velocity.z) * 180.0F / (float)Math.PI);
            else              yRot = (float)(Mth.atan2(velocity.x, velocity.z) * 180.0F / (float)Math.PI);

            this.setXRot(lerpRotation(this.getXRot(), xRot));
            this.setYRot(lerpRotation(this.getYRot(), yRot));
            this.checkLeftOwner();

            if (has_physics) {
                BlockHitResult blockHitResult = this.level()
                    .clipIncludingBorder(new ClipContext(position, position.add(velocity), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));

                this.stepMoveAndHit(blockHitResult);

            } else {
                this.setPos(position.add(velocity));
                this.applyEffectsFromBlocks();
            }

            if (!this.isInWater()) this.applyInertia(AIR_FRICTION);

            if (has_physics && !this.isInGround())
                this.applyGravity();
        }
    }

    private void reflectOnBlockHit(@NonNull BlockHitResult hit_result) {
        var velocity = this.getDeltaMovement();
        var face = hit_result.getDirection();

        double x = velocity.x, y = velocity.y, z = velocity.z;
        switch (face.getAxis()) {
            case X -> x = -x;
            case Y -> y = -y;
            case Z -> z = -z;
        }

        this.setDeltaMovement(x * BOUNCE_FACTOR, y * BOUNCE_FACTOR, z * BOUNCE_FACTOR);
        this.setPos(
            hit_result.getLocation().add(
                face.getStepX() * 0.01,
                face.getStepY() * 0.01,
                face.getStepZ() * 0.01
            )
        );
    }

    private void stepMoveAndHit(BlockHitResult blockHitResult) {
        while (this.isAlive()) {
            var pos = this.position();

            var hit_entities = new ArrayList<>(this.findHitEntities(pos, blockHitResult.getLocation())){{
                sort(Comparator.comparingDouble(
                        entityHitResultX -> pos.distanceToSqr(entityHitResultX.getEntity().position())
                ));
            }};

            var entityHitResult = hit_entities.isEmpty() ? null : hit_entities.getFirst();
            var hit_location = (Objects.requireNonNullElse(entityHitResult, blockHitResult)).getLocation();

            this.setPos(hit_location);
            this.applyEffectsFromBlocks(pos, hit_location);

            if (this.portalProcess != null && this.portalProcess.isInsidePortalThisTick())
                this.handlePortal();

            if (hit_entities.isEmpty()) {
                if (this.isAlive() && blockHitResult.getType() == HitResult.Type.BLOCK) {
                    this.onHitBlock(blockHitResult);
                    this.needsSync = true;
                }

                break;

            } else if (this.isAlive() && !this.noPhysics) {
                ProjectileDeflection projectileDeflection = this.hitTargetsOrDeflectSelf(hit_entities);
                this.needsSync = true;

                if (projectileDeflection == ProjectileDeflection.NONE)
                    continue;

                break;
            }
        }
    }

    protected void onHitEntity(@NonNull EntityHitResult entityHitResult) {
        super.onHitEntity(entityHitResult);

        if (!(level() instanceof ServerLevel serverLevel))
            return;

        var attacked = entityHitResult.getEntity();
        var speed = (float) this.getDeltaMovement().length();
        var damage = this.getBaseDamage();
        var user = this.getOwner();
        var damageSource = this.damageSources().explosion(this, user != null ? user : this);

        if (this.slingshot != null)
            damage = EnchantmentHelper.modifyDamage(serverLevel, this.slingshot, attacked, damageSource, (float) damage);


        var finalDamage = Mth.ceil(Mth.clamp(speed * damage, 0.0, 2.147483647E9));

        if (user instanceof LivingEntity livingEntity)
            livingEntity.setLastHurtMob(attacked);

        var hitEnderman = attacked.getType() == EntityType.ENDERMAN;
        int remainingFireTicks = attacked.getRemainingFireTicks();
        if (this.isOnFire() && !hitEnderman) attacked.igniteForSeconds(5.0F);

        if (attacked.hurtServer(serverLevel, damageSource, finalDamage)) {
            if (hitEnderman) return;

            if (attacked instanceof LivingEntity attacked_living) {
                this.doKnockback(attacked_living, damageSource);

                EnchantmentHelper.doPostAttackEffectsWithItemSource(
                    serverLevel, attacked_living, damageSource, this.getWeaponItem()
                );

                if (attacked_living instanceof Player && user instanceof ServerPlayer userPlayer && !this.isSilent() && attacked_living != userPlayer)
                    userPlayer.connection.send(new ClientboundGameEventPacket(
                        ClientboundGameEventPacket.PLAY_ARROW_HIT_SOUND, 0.0F
                    ));

            }

            this.playSound(this.soundEvent, 1.0F, 1.2F / (this.random.nextFloat() * 0.2F + 0.9F));
            this.discard();
        }

        else {
            attacked.setRemainingFireTicks(remainingFireTicks);

            this.deflect(ProjectileDeflection.REVERSE, attacked, this.owner, false);
            this.setDeltaMovement(this.getDeltaMovement().scale(0.2));
        }
    }

    private void doKnockback(LivingEntity livingEntity, DamageSource damageSource) {
        if (!(this.level() instanceof ServerLevel serverLevel)) return;
        if (this.slingshot == null) return;

        var knockback = EnchantmentHelper.modifyKnockback(
            serverLevel, this.slingshot, livingEntity, damageSource, 0.0F
        );

        if (knockback > 0.0) {
            var knockback_resistance = Math.max(0.0, 1.0 - livingEntity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE));
            var direction = this.getDeltaMovement().multiply(1.0, 0.0, 1.0).normalize().scale(knockback * 0.6 * knockback_resistance);

            if (direction.lengthSqr() > 0.0) livingEntity.push(direction.x, 0.1, direction.z);
        }
    }

    @Override
    protected void onHitBlock(BlockHitResult blockHitResult) {
        this.lastBlockState = this.level().getBlockState(blockHitResult.getBlockPos());
        super.onHitBlock(blockHitResult);

        var slingshot = this.getWeaponItem();
        if (this.level() instanceof ServerLevel serverLevel && slingshot != null)
            this.hitBlockEnchantmentEffects(serverLevel, blockHitResult, slingshot);

        this.reflectOnBlockHit(blockHitResult);
        this.playSound(
            this.getHitGroundSoundEvent(this.lastBlockState),
            (float) this.getDeltaMovement().length(),
            1.2F / (this.random.nextFloat() * 0.2F + 0.9F)
        )
        ;
        if (this.getDeltaMovement().lengthSqr() < 0.01)
            this.setInGround(true);
    }

    protected void hitBlockEnchantmentEffects(ServerLevel serverLevel, BlockHitResult blockHitResult, ItemStack itemStack) {
        var position = blockHitResult.getBlockPos().clampLocationWithin(blockHitResult.getLocation());
        EnchantmentHelper.onHitBlock(
            serverLevel,
            itemStack,
            this.getOwner() instanceof LivingEntity livingEntity ? livingEntity : null,
            this,
            null,
            position,
            serverLevel.getBlockState(blockHitResult.getBlockPos()),
            item -> this.slingshot = null
        );
    }

    //-------------------------------------------------------------------------------------------

    private void addBubbleParticles(Vec3 pos) {
        Vec3 velocity = this.getDeltaMovement();

        for (int i = 0; i < 4; i++) {
            var f = 0.25f;
            this.level().addParticle(
                ParticleTypes.BUBBLE,
                pos.x - velocity.x * f, pos.y - velocity.y * f, pos.z - velocity.z * f,
                velocity.x, velocity.y, velocity.z
            );
        }
    }

    //TODO: Damage Per Material
    private double getBaseDamage(){return 4;}

    private ProjectileDeflection hitTargetsOrDeflectSelf(Collection<EntityHitResult> collection) {
        for (EntityHitResult entityHitResult : collection) {
            ProjectileDeflection projectileDeflection = this.hitTargetOrDeflectSelf(entityHitResult);
            if (!this.isAlive() || projectileDeflection != ProjectileDeflection.NONE) {
                return projectileDeflection;
            }
        }

        return ProjectileDeflection.NONE;
    }

    private boolean shouldFall() { return this.isInGround() && this.level().noCollision(new AABB(this.position(), this.position()).inflate(0.06)); }
    private void startFalling() {
        this.setInGround(false);

        var velocity = this.getDeltaMovement();
        this.setDeltaMovement(velocity.multiply(this.random.nextFloat() * 0.2F, this.random.nextFloat() * 0.2F, this.random.nextFloat() * 0.2F));
        this.life = 0;
    }

    private void applyInertia(float inertia) {
        var velocity = this.getDeltaMovement();
        this.setDeltaMovement(velocity.scale(inertia));
    }

    private Collection<EntityHitResult> findHitEntities(Vec3 pos, Vec3 blockHitPos) {
        return ProjectileUtil.getManyEntityHitResult(
            this.level(), this, pos, blockHitPos,
            this.getBoundingBox().expandTowards(this.getDeltaMovement()).inflate(1.0),
            this::canHitEntity, false
        );
    }

    public void setNoPhysics(boolean noPhysics) {
        this.noPhysics = noPhysics;
        this.setFlag(FLAG_NO_PHYSICS, noPhysics);
    }

    private SoundEvent getHitGroundSoundEvent(BlockState block) {
        return block.getSoundType().getPlaceSound();
    }

    private void despawn(){
        if (level() instanceof ServerLevel serverLevel && shouldDrop){
            serverLevel.playSound(null, blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 1,1);
            serverLevel.addFreshEntity(new ItemEntity(
                serverLevel, this.getX(), this.getY(), this.getZ(),
                getItem()
            ));
        }

        this.discard();
    }

    //-------------------------------------------------------------------------------------------

    public void onItemBreak(Item item) {this.slingshot = null;}
    private static SoundEvent getDefaultHitGroundSoundEvent() {return SoundEvents.STONE_PLACE;}
    public boolean isNoPhysics() {return !this.level().isClientSide() ? this.noPhysics : hasFlag(FLAG_NO_PHYSICS);}
    protected double getDefaultGravity() {return 0.05F;}

    private static @NonNull ItemStack getDefaultPickupItem(){return new ItemStack(Items.COBBLESTONE,1);}
    public void setItem(ItemStack item){this.entityData.set(ITEM,item);}
    public @NonNull ItemStack getItem(){return this.entityData.get(ITEM);}

    private void setInGround(boolean inGround) {this.entityData.set(IN_GROUND, inGround);}
    private boolean isInGround() {return this.entityData.get(IN_GROUND);}

    private void tickDespawn() {if (++this.life >= 100) this.despawn();}

    private boolean hasFlag(int flag){return (this.entityData.get(ID_FLAGS) & 0b00000010) != 0;}
    private void setFlag(int flag, boolean state) {
        byte data = this.entityData.get(ID_FLAGS);
        if (state) this.entityData.set(ID_FLAGS, (byte) (data | flag));
        else this.entityData.set(ID_FLAGS, (byte) (data & ~flag));
    }
}
