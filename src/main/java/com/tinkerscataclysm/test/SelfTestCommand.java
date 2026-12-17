package com.tinkerscataclysm.test;

import com.mojang.brigadier.CommandDispatcher;
import com.tinkerscataclysm.TinkersCataclysm;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.TextComponent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Registers /tcat_selftest (permission level 2). See SelfTests; intended for integration verification. */
@Mod.EventBusSubscriber(modid = TinkersCataclysm.MOD_ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class SelfTestCommand {
    private SelfTestCommand() {}

    @SubscribeEvent
    public static void onRegisterCommands(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("tcat_selftest").requires(source -> source.hasPermission(2)).executes(context -> {
            CommandSourceStack source = context.getSource();
            List<String> results = SelfTests.run(source.getLevel());
            int passed = 0;
            for (String line : results) {
                if (!line.startsWith("PASS")) {
                    TinkersCataclysm.LOGGER.error("[tcat_selftest] {}", line);
                } else {
                    passed++;
                    TinkersCataclysm.LOGGER.info("[tcat_selftest] {}", line);
                }
            }
            String summary = "Tinkers' Cataclysm self-test: " + passed + "/" + results.size() + " passed";
            TinkersCataclysm.LOGGER.info("[tcat_selftest] {}", summary);
            source.sendSuccess(new TextComponent(summary), false);
            return passed == results.size() ? results.size() : 0;
        }));
    }
}
