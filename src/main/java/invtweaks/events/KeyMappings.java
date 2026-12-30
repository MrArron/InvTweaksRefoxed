package invtweaks.events;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingContext;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import com.mojang.blaze3d.platform.InputConstants;
import invtweaks.InvTweaksMod;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public class KeyMappings {
    private KeyMappings() {
    }

    public static final KeyMapping.Category KEY_CATEGORY = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(InvTweaksMod.MODID, InvTweaksMod.MODID));

    public static final KeyMapping SORT_PLAYER = new KeyMapping("key.invtweaks_sort_player.desc",
            InputConstants.Type.KEYBOARD, InputConstants.KEY_BACKSLASH, KEY_CATEGORY);

    public static final KeyMapping SORT_INVENTORY = new KeyMapping("key.invtweaks_sort_inventory.desc",
            InputConstants.Type.KEYBOARD, InputConstants.KEY_GRAVE, KEY_CATEGORY);

    public static final KeyMapping SORT_EITHER = new KeyMapping("key.invtweaks_sort_either.desc",
            InputConstants.Type.MOUSE, InputConstants.MOUSE_BUTTON_MIDDLE, KEY_CATEGORY);

    public static void register() {
        KeyMappingHelper.registerKeyMapping(SORT_PLAYER, KeyMappingContext.IN_SCREEN);
        KeyMappingHelper.registerKeyMapping(SORT_INVENTORY, KeyMappingContext.IN_SCREEN);
        KeyMappingHelper.registerKeyMapping(SORT_EITHER, KeyMappingContext.IN_SCREEN);
    }
}
