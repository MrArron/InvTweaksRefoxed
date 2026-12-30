package invtweaks.mixin;

import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
    @Accessor("leftPos")
    int invtweaks$leftPos();

    @Accessor("topPos")
    int invtweaks$topPos();

    @Accessor("doubleclick")
    void invtweaks$setDoubleclick(boolean doubleclick);

    @Invoker("getHoveredSlot")
    @Nullable SlotWidget invtweaks$hoveredSlot();
}
