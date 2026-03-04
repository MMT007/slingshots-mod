package mmt007.mods.slingshots.world.entity;

import mmt007.mods.slingshots.Slingshots;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

public class SEntityTypes {
    public static final EntityType<SlingProjectile> SLINGSHOT_PROJECTILE = register("slingshot_projectile", EntityType.Builder
        .<SlingProjectile>of(SlingProjectile::new, MobCategory.MISC)
            .noLootTable()
            .sized(0.5F, 0.5F)
            .eyeHeight(0.13F)
            .clientTrackingRange(4)
            .updateInterval(20)
    );

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder){
        var identifier =  Slingshots.id(name);
        var key = ResourceKey.create(Registries.ENTITY_TYPE, identifier);
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, identifier, builder.build(key));
    }
    public static void register(){}
}
