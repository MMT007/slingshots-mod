package mmt007.mods.slingshots;

import mmt007.mods.slingshots.world.entity.SEntityTypes;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;

public class Slingshots implements ModInitializer {
    public static final String MOD_ID = "slingshots";

    @Override
    public void onInitialize() {
        SItems.register();
        SEntityTypes.register();
    }

    public static Identifier id(String key){
        return Identifier.fromNamespaceAndPath(MOD_ID,key);
    }
}
