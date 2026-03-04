package mmt007.mods.slingshots.client;

import mmt007.mods.slingshots.client.render.SEntityRenders;
import net.fabricmc.api.ClientModInitializer;

public class SlingshotsClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        SEntityRenders.register();
    }
}
