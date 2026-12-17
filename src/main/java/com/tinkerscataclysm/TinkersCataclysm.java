package com.tinkerscataclysm;

import com.tinkerscataclysm.config.TCConfig;
import com.tinkerscataclysm.registry.Modifiers;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

@Mod(TinkersCataclysm.MOD_ID)
public final class TinkersCataclysm {
    public static final String MOD_ID = "tinkers_cataclysm";
    public static final Logger LOGGER = LogManager.getLogger(MOD_ID);

    public TinkersCataclysm() {
        IEventBus modBus = FMLJavaModLoadingContext.get().getModEventBus();
        Modifiers.REGISTER.register(modBus);
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, TCConfig.SPEC, "tinkers_cataclysm-common.toml");
    }

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }
}
