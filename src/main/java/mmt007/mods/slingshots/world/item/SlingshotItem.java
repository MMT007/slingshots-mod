package mmt007.mods.slingshots.world.item;

import mmt007.mods.slingshots.world.entity.SlingProjectile;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.*;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.function.Predicate;

public class SlingshotItem extends ProjectileWeaponItem {
    public static final float MAX_DRAW_DURATION = 20;
    private static final int DEFAULT_RANGE = 10;

    public SlingshotItem(Properties properties) { super(properties); }

    @Override
    public boolean releaseUsing(
        @NonNull ItemStack slingshot,
        @NonNull Level level,
        @NonNull LivingEntity user,
        int remaining_time
    ) {
        if (!(user instanceof Player player))
            return false;

        var ammunition = getProjectile(player);
        if (ammunition.isEmpty())
            return false;

        var used_time = this.getUseDuration(slingshot, user) - remaining_time;
        var power = getPowerForTime(used_time);
        if (power < 0.01) return false;

        List<ItemStack> all_ammo = draw(slingshot, ammunition, player);
        if (level instanceof ServerLevel serverLevel && !all_ammo.isEmpty())
            this.shoot(serverLevel, player, player.getUsedItemHand(),
                slingshot, all_ammo, power * 2.0F, 1.0F,
                power == 1.0F, null
            );


        var pitch = 1.0F / (level.getRandom().nextFloat() * 0.4F + 1.2F) + power * 0.5F;
        level.playSound(
            null,
            player.getX(),
            player.getY(),
            player.getZ(),
            SoundEvents.ARROW_SHOOT,
            SoundSource.PLAYERS,
            1.0F, pitch
        );

        player.awardStat(Stats.ITEM_USED.get(this));

        return true;
    }

    private static float getPowerForTime(int time) {
        var draw_time = time / MAX_DRAW_DURATION;
        return (float) Math.min(Math.pow((draw_time * draw_time + draw_time + draw_time) / 3f, 2), 1f);
    }

    public int getUseDuration(@NonNull ItemStack itemStack, @NonNull LivingEntity livingEntity) {
        return 72000;
    }
    protected @NonNull Projectile createProjectile(
        @NonNull Level level,
        @NonNull LivingEntity user,
        @NonNull ItemStack slingshot,
        @NonNull ItemStack ammo, boolean is_max_power
    ) {
        var infinity = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.INFINITY);

        var shouldDropFromEntity = user instanceof Player player && !player.hasInfiniteMaterials();
        var noInfinity = EnchantmentHelper.getItemEnchantmentLevel(infinity, slingshot) == 0;
        return new SlingProjectile(level, user, slingshot, ammo, shouldDropFromEntity && noInfinity);
    }

    public @NonNull InteractionResult use(@NonNull Level level, Player player, @NonNull InteractionHand interactionHand) {
        ItemStack slingshot = player.getItemInHand(interactionHand);
        boolean has_ammo = !player.getProjectile(slingshot).isEmpty();

        if (!player.hasInfiniteMaterials() && !has_ammo)
            return InteractionResult.FAIL;

        player.startUsingItem(interactionHand);
        return InteractionResult.CONSUME;
    }

    public @NonNull Predicate<ItemStack> getAllSupportedProjectiles() {return itemStack -> itemStack.is(SItemTags.SLINGSHOT_AMMUNITION);}
    public int getDefaultProjectileRange() {return DEFAULT_RANGE;}
    protected void shootProjectile(
        @NonNull LivingEntity user,
        @NonNull Projectile projectile,
        int i, float force, float inaccuracy, float h,
        @Nullable LivingEntity livingEntity2
    ) {
        projectile.shootFromRotation(user, user.getXRot(), user.getYRot() + h, 0.0F, force, inaccuracy);
    }

    public ItemStack getProjectile(Player player){
        var predicate = this.getAllSupportedProjectiles();
        var ammo = ProjectileWeaponItem.getHeldProjectile(player, predicate);

        if (!ammo.isEmpty())
            return ammo;

        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            var item = player.getInventory().getItem(i);
            if (predicate.test(item))
                return item;
        }

        return player.hasInfiniteMaterials() ? new ItemStack(Items.COBBLESTONE) : ItemStack.EMPTY;
    }
}
