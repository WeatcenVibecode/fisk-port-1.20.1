package com.fiskmods.fisktag;

import com.fiskmods.heroes.FiskHeroesMod;
import net.minecraft.world.item.Item;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.List;

/**
 * Item registrations for all 11 FiskTag laser guns and tactical equipment.
 */
public final class FiskTagItems {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, FiskHeroesMod.MOD_ID);

    public static final RegistryObject<Item> RIFLE = registerGun("rifle");
    public static final RegistryObject<Item> PISTOLS = registerGun("pistols");
    public static final RegistryObject<Item> SNIPER = registerGun("sniper");
    public static final RegistryObject<Item> SHOTGUN = registerGun("shotgun");
    public static final RegistryObject<Item> SCATTER_BLASTER = registerGun("scatter_blaster");
    public static final RegistryObject<Item> AUTOMATIC = registerGun("automatic");
    public static final RegistryObject<Item> TESLA_GUN = registerGun("tesla_gun");
    public static final RegistryObject<Item> RAILGUN = registerGun("railgun");
    public static final RegistryObject<Item> ROCKET_LAUNCHER = registerGun("rocket_launcher");
    public static final RegistryObject<Item> MORTAR = registerGun("mortar");
    public static final RegistryObject<Item> BURST_RIFLE = registerGun("burst_rifle");

    /** The one item of the original: which weapon it is comes from its {@code WeaponType} tag (hero packs). */
    public static final RegistryObject<Item> WEAPON = ITEMS.register("fisktag_weapon",
            () -> new FiskTagWeaponItem(null, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> SHIELD_PROJECTOR = ITEMS.register("fisktag_shield",
            () -> new FiskTagEquipmentItem(FiskTagEquipmentItem.Kind.SHIELD_PROJECTOR, new Item.Properties().stacksTo(1)));

    public static final RegistryObject<Item> PULSE_GRENADE = ITEMS.register("fisktag_grenade",
            () -> new FiskTagEquipmentItem(FiskTagEquipmentItem.Kind.PULSE_GRENADE, new Item.Properties().stacksTo(1)));

    private FiskTagItems() {}

    private static RegistryObject<Item> registerGun(String weaponId) {
        return ITEMS.register("fisktag_" + weaponId,
                () -> new FiskTagWeaponItem(weaponId, new Item.Properties().stacksTo(1)));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }

    public static List<Item> getAllItems() {
        return List.of(
                RIFLE.get(), PISTOLS.get(), SNIPER.get(), SHOTGUN.get(),
                SCATTER_BLASTER.get(), AUTOMATIC.get(), TESLA_GUN.get(), RAILGUN.get(),
                ROCKET_LAUNCHER.get(), MORTAR.get(), BURST_RIFLE.get(),
                SHIELD_PROJECTOR.get(), PULSE_GRENADE.get()
        );
    }

    public static Item getWeaponItem(String weaponId) {
        return switch (weaponId) {
            case "pistols" -> PISTOLS.get();
            case "sniper" -> SNIPER.get();
            case "shotgun" -> SHOTGUN.get();
            case "scatter_blaster" -> SCATTER_BLASTER.get();
            case "automatic" -> AUTOMATIC.get();
            case "tesla_gun" -> TESLA_GUN.get();
            case "railgun" -> RAILGUN.get();
            case "rocket_launcher" -> ROCKET_LAUNCHER.get();
            case "mortar" -> MORTAR.get();
            case "burst_rifle" -> BURST_RIFLE.get();
            default -> RIFLE.get();
        };
    }
}
