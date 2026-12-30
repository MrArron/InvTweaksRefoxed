# Inventory Tweaks Refoxed

An updated fork of Inventory Tweaks Renewed.

A spiritual successor of Inventory Tweaks, for 1.15 and later.

Features:

- Auto Refill (on servers without the mod, only broken tools are replaced)
- Hold shift and move the pointer over stacks to shift-click them
- Inventory Sorting
- Quick view of item quantities


## Mod compatibility

Mods can blacklist their own screens from sorting with an InterModComms message

``InterModComms.sendTo("invtweaks", "blacklist-screen", () -> "net.minecraft.client.gui.screens.*");``
