package mmt007.mods.slingshots.world.item;

import mmt007.mods.slingshots.Slingshots;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

public class SItemTags {
    public static final TagKey<Item> SLINGSHOT_AMMUNITION = register("slingshot_ammunition");

    private static TagKey<Item> register(String key) {
        return TagKey.create(Registries.ITEM, Slingshots.id(key));
    }
}
