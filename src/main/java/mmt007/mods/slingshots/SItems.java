package mmt007.mods.slingshots;

import mmt007.mods.slingshots.world.item.SlingshotItem;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;
import net.minecraft.world.item.component.Tool;

import java.util.List;
import java.util.function.Function;

public class SItems {
    public static final SlingshotItem SLINGSHOT = register("slingshot", SlingshotItem::new,
        new Item.Properties()
            .durability(174)
            .enchantable(1)
            .component(
                DataComponents.LORE,
                new ItemLore(List.of(
                    Component.translatable("item.slingshots.slingshot_description").withStyle(ChatFormatting.GRAY)
                ))
            )
            .component(DataComponents.TOOL, new Tool(List.of(), 0, 0, false))
    );

    private static ResourceKey<Item> getKey(Identifier identifier){return ResourceKey.create(Registries.ITEM, identifier);}
    private static <T extends Item> T register(String key, Function<Item.Properties, T> factory, Item.Properties properties){
        Identifier identifier = Slingshots.id(key);
        T item = factory.apply(properties.setId(getKey(identifier)));
        return Registry.register(BuiltInRegistries.ITEM, Slingshots.id(key), item);
    }

    public static void register(){
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.COMBAT).register(
            entries -> entries.addBefore(Items.BOW, SLINGSHOT)
        );
    }
}
