package dev.ecotone.api;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Parte de cliente: el boton Configurar del menu Mods abre la pantalla de configuracion. */
@Mod(value = EcotoneApiMod.MOD_ID, dist = Dist.CLIENT)
public final class EcotoneApiClient {
    public EcotoneApiClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
