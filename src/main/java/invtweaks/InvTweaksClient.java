package invtweaks;

import invtweaks.config.InvTweaksConfig;
import invtweaks.events.ClientEvents;
import invtweaks.events.ClientToolRefill;
import invtweaks.events.KeyMappings;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

public class InvTweaksClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        InvTweaksConfig.CLIENT_CONFIG.load(FabricLoader.getInstance().getConfigDir().resolve("invtweaks-client.toml"));
        KeyMappings.register();
        ClientEvents.register();
        ClientTickEvents.END_CLIENT_TICK.register(ClientToolRefill::onClientTick);
    }
}
