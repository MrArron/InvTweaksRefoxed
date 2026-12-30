package invtweaks;

import invtweaks.events.ServerEvents;
import invtweaks.network.NetworkDispatcher;
import net.fabricmc.api.ModInitializer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class InvTweaksMod implements ModInitializer {
    public static final String MODID = "invtweaks";
    public static final Logger LOGGER = LogManager.getLogger(MODID);

    @Override
    public void onInitialize() {
        NetworkDispatcher.register();
        ServerEvents.register();
    }
}
