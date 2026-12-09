package be.elmital.fixmcstats;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

@Environment(EnvType.CLIENT)
public class FixMcStatsClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        BasicCommand.registerClientSideArguments();

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, registryAccess) ->
                BasicCommand.registerClientSide(dispatcher, new BasicCommand<>() {
                    @Override
                    public void sendClientFeedBack(FabricClientCommandSource clientCommandSource, Component text) {
                        clientCommandSource.sendFeedback(text);
                    }
                })
        );
    }
}