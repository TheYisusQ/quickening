package dev.quickening.api;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

/** Parte de cliente: el boton Configurar del menu Mods abre la pantalla de configuracion. */
@Mod(value = QuickeningApiMod.MOD_ID, dist = Dist.CLIENT)
public final class QuickeningApiClient {
    public QuickeningApiClient(ModContainer container) {
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }
}
