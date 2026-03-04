package mmt007.mods.slingshots.client.render;

import mmt007.mods.slingshots.client.render.entity.SlingProjectileEntityRenderer;
import mmt007.mods.slingshots.world.entity.SEntityTypes;
import net.minecraft.client.renderer.entity.EntityRenderers;

public class SEntityRenders {
    public static void register(){
        EntityRenderers.register(
            SEntityTypes.SLINGSHOT_PROJECTILE, SlingProjectileEntityRenderer::new
        );
    }
}
