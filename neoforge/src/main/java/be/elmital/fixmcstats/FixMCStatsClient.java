package be.elmital.fixmcstats;


import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

@Mod(value = "fixmcstats", dist = Dist.CLIENT)
@EventBusSubscriber
public class FixMCStatsClient {
    public FixMCStatsClient(IEventBus modBus) {
    }

    @SubscribeEvent
    public static void registerClientCommands(RegisterClientCommandsEvent event) {
        BasicCommand.registerClientSide(event.getDispatcher(), new BasicCommand<>() {
            @Override
            public void sendClientFeedBack(CommandSourceStack clientCommandSource, Component text) {
                clientCommandSource.sendSystemMessage(text);
            }
        });
    }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.COMMAND_ARGUMENT_TYPE, registry -> {
            if (Configs.DISALLOW_COMMANDS.isActive()) {
                Constants.LOGGER.info("Commands are disallowed, skip argument type registration");
                return;
            }
            BasicCommand.registerClientSideArguments();
        });
    }
}
