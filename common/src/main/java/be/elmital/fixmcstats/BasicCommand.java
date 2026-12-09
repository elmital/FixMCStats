package be.elmital.fixmcstats;

import be.elmital.fixmcstats.platform.Services;
import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.mojang.serialization.Codec;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.SerializableArgument;
import net.minecraft.commands.arguments.StringRepresentableArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.permissions.PermissionCheck;
import net.minecraft.server.permissions.PermissionProviderCheck;
import net.minecraft.server.permissions.PermissionSetSupplier;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.util.CommonColors;
import net.minecraft.util.StringRepresentable;
import org.apache.commons.lang3.function.TriConsumer;
import org.jspecify.annotations.NonNull;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;



public abstract class BasicCommand<C extends SuggestionContext> {
    static void registerServerSideArguments() {
        Constants.LOGGER.info("Registering commands argument types server side...");
        Registry.register(BuiltInRegistries.COMMAND_ARGUMENT_TYPE, Identifier.fromNamespaceAndPath("fix-mc-stats", "patchaction"), PatchActionArgumentType.TYPE);
        Registry.register(BuiltInRegistries.COMMAND_ARGUMENT_TYPE, Identifier.fromNamespaceAndPath("fix-mc-stats", "patch" + ModEnvironment.SERVER.name().toLowerCase()), PatchArgumentType.SERVER_TYPE);
        Constants.LOGGER.info("Commands server side argument types registered");
    }

    static void registerClientSideArguments() {
        Constants.LOGGER.info("Registering commands argument types client side...");
        Registry.register(BuiltInRegistries.COMMAND_ARGUMENT_TYPE, Identifier.fromNamespaceAndPath("fix-mc-stats", "patch" + ModEnvironment.CLIENT.name().toLowerCase()), BasicCommand.PatchArgumentType.CLIENT_TYPE);
        Constants.LOGGER.info("Commands client side argument types registered");
    }

    static void registerServerSide(CommandDispatcher<CommandSourceStack> commandDispatcher) {
        Constants.LOGGER.info("Registering commands server side...");
        commandDispatcher.register(BasicCommand.commandNodeBuilder(ModEnvironment.SERVER, ((source, text, aBoolean) -> source.getSource().sendSuccess(() -> text, aBoolean))));
        Constants.LOGGER.info("Server commands registered!");
    }

    static <S extends SuggestionContext> void registerClientSide(CommandDispatcher<S> commandDispatcher, BasicCommand<S> basicCommand) {
        Constants.LOGGER.info("Registering commands client side...");
        commandDispatcher.register(BasicCommand.commandNodeBuilder(ModEnvironment.CLIENT, (context, text, aBoolean) -> basicCommand.sendClientFeedBack(context.getSource(), text)));
        Constants.LOGGER.info("Client commands registered!");
    }

    public static <S extends PermissionSetSupplier, E extends ModEnvironment> LiteralArgumentBuilder<S> commandNodeBuilder(E environment, TriConsumer<CommandContext<S>, Component, Boolean> sourceNotification) {
        return LiteralArgumentBuilder.<S>literal("fixmcstats-" + environment.name().toLowerCase())
                .requires(new PermissionProviderCheck<>(new PermissionCheck.Require(Permissions.COMMANDS_ADMIN)))
                .then(LiteralArgumentBuilder.<S>literal("translation")
                        .executes(commandContext -> {
                            notifySource(commandContext, Component.literal("If you find errors in the translations or would like to contribute by adding a new language that you are fluent in, you can open an issue in the Github project :").withStyle(style -> style.withColor(CommonColors.SOFT_YELLOW)).append(Component.literal("[CLICK TO OPEN]").withStyle(style -> style.withClickEvent(new ClickEvent.OpenUrl(URI.create("https://github.com/elmital/FixMCStats/issues"))).withColor(CommonColors.HIGH_CONTRAST_DIAMOND))), false, sourceNotification);
                            return Command.SINGLE_SUCCESS;
                        }))
                .then(LiteralArgumentBuilder.<S>literal("status")
                        .then(PatchArgumentType.<S>argumentBuilder(environment)
                                //.suggests(Configs.ConfigEntry.suggest())
                                .executes(commandContext -> {
                                    Configs.ConfigEntry patchEntry = PatchArgumentType.getPatch(commandContext, "patch");
                                    notifySource(commandContext, (patchEntry.isExperimental() ? Component.translatable("commands.fix-mc-stats.patch.experimental").withColor(CommonColors.RED).append(Component.literal("\n")) : Component.empty()).append(
                                            Component.translatable("commands.fix-mc-stats.patch.config." + (patchEntry.isActive() ? "activated" : "deactivated"), patchEntry.getPatchId())).withColor(CommonColors.LIGHT_GRAY), false, sourceNotification);
                                    return Command.SINGLE_SUCCESS;
                                }))
                ).then(LiteralArgumentBuilder.<S>literal("link")
                        .then(PatchArgumentType.<S>argumentBuilder(environment)
                                //.suggests(Configs.ConfigEntry.suggest())
                                .executes(commandContext -> {
                                    Configs.ConfigEntry patchEntry = PatchArgumentType.getPatch(commandContext, "patch");
                                    notifySource(commandContext, Component.translatable("commands.fix-mc-stats.patch.link", patchEntry.getPatchId()).withColor(CommonColors.HIGH_CONTRAST_DIAMOND).withStyle(style -> patchEntry.getPatchLink() == null ? style : style.withClickEvent(new ClickEvent.OpenUrl(patchEntry.getPatchLink()))), false, sourceNotification);
                                    return Command.SINGLE_SUCCESS;
                                }))
                ).then(RequiredArgumentBuilder.<S,PatchAction>argument("action", PatchActionArgumentType.pathAction())
                        .then(PatchArgumentType.<S>argumentBuilder(environment)
                                //.suggests(Configs.ConfigEntry.suggest())
                                .executes(context -> {
                                    Configs.ConfigEntry patchEntry = PatchArgumentType.getPatch(context, "patch");
                                    boolean activate = PatchActionArgumentType.getPathAction(context, "action").equals(PatchAction.ACTIVATE);
                                    if (patchEntry.isActive() == activate && !patchEntry.requireRestart()) {
                                        notifySource(context, Component.translatable("commands.fix-mc-stats.already." + (activate ? "activated" : "deactivated")).withColor(CommonColors.RED), false, sourceNotification);
                                        return Command.SINGLE_SUCCESS;
                                    }

                                    try {
                                        patchEntry.updateActive(activate);
                                        if (patchEntry.requireRestart() && Services.PLATFORM.isDedicatedServer())
                                            notifySource(context, Component.translatable("commands.fix-mc-stats.config.update.restart.needed").withColor(CommonColors.YELLOW), true, sourceNotification);
                                        else
                                            notifySource(context, Component.translatable("commands.fix-mc-stats.config.update.success." + (activate ? "activated" : "deactivated"), patchEntry.getPatchId()).withColor(CommonColors.GREEN), true, sourceNotification);
                                    } catch (IOException e) {
                                        notifySource(context, Component.translatable("commands.fix-mc-stats.config.update.fail"), false, sourceNotification);
                                    }
                                    return Command.SINGLE_SUCCESS;
                                })
                        ));
    }

    private static <S, C extends CommandContext<S>> void notifySource(C source, Component message, boolean broadCastOp, TriConsumer<C,Component,Boolean> consumer) {
        consumer.accept(source, message, broadCastOp);
    }

    public abstract void sendClientFeedBack(C clientCommandSource, Component text);

    public enum PatchAction implements StringRepresentable {
        ACTIVATE,
        DEACTIVATE;

        public static final Codec<PatchAction> CODEC = StringRepresentable.fromEnum(PatchAction::values);

        @Override
        public @NonNull String getSerializedName() {
            return name().toLowerCase();
        }
    }


    public static class PatchActionArgumentType extends StringRepresentableArgument<PatchAction> {
        public static final PatchActionArgumentType INSTANCE = new PatchActionArgumentType();
        public static final SerializableArgument.Type<PatchActionArgumentType> TYPE = SerializableArgument.singletonType(INSTANCE);

        private PatchActionArgumentType() {
            super(PatchAction.CODEC, PatchAction::values);
        }

        public static ArgumentType<PatchAction> pathAction() {
            return INSTANCE.toBrigadier();
        }

        public static <S> PatchAction getPathAction(CommandContext<S> context, String id) {
            return context.getArgument(id, PatchAction.class);
        }

        @Override
        public Type<? extends StringRepresentableArgument<PatchAction>> type() {
            return TYPE;
        }
    }

    public static abstract class PatchArgumentType implements SerializableArgument.ContextFree<Configs.ConfigEntry> {
        private static final PatchArgumentType CLIENT_INSTANCE = new PatchArgumentType(ModEnvironment.CLIENT) {
            @Override
            public Type<? extends ContextFree<Configs.ConfigEntry>> type() {
                return CLIENT_TYPE;
            }
        };
        private static final PatchArgumentType SERVER_INSTANCE = new PatchArgumentType(ModEnvironment.SERVER) {
            @Override
            public Type<? extends ContextFree<Configs.ConfigEntry>> type() {
                return SERVER_TYPE;
            }
        };
        public static final SerializableArgument.Type<PatchArgumentType> CLIENT_TYPE = SerializableArgument.singletonType(CLIENT_INSTANCE);
        public static final SerializableArgument.Type<PatchArgumentType> SERVER_TYPE = SerializableArgument.singletonType(SERVER_INSTANCE);

        final ModEnvironment environment;
        final Collection<String> EXAMPLES;

        PatchArgumentType(ModEnvironment modenvironment) {
            this.environment = modenvironment;
            this.EXAMPLES = generateExamples(modenvironment);
        }

        public static PatchArgumentType patchArgument(ModEnvironment environment) {
            return environment.equals(ModEnvironment.CLIENT) ? CLIENT_INSTANCE : SERVER_INSTANCE;
        }
        public static <S> RequiredArgumentBuilder<S,Configs.ConfigEntry> argumentBuilder(ModEnvironment environment) {
            return RequiredArgumentBuilder.argument("patch", PatchArgumentType.patchArgument(environment).toBrigadier());
        }

        public static <S> Configs.ConfigEntry getPatch(CommandContext<S> context, String id) {
            return context.getArgument(id, Configs.ConfigEntry.class);
        }

        @Override
        public Configs.ConfigEntry parse(StringReader stringReader) throws CommandSyntaxException {
            var value = stringReader.readUnquotedString();
            for (Configs.ConfigEntry configEntry : Configs.getAllValidPatchConfigEntries(this.environment)) {
                if (Objects.equals(configEntry.getPatchId(), value))
                    return configEntry;
            }
            throw new SimpleCommandExceptionType(Component.nullToEmpty("Invalid patch ID")).createWithContext(stringReader);
        }

        @Override
        public Collection<String> getExamples() {
            return EXAMPLES;
        }

        private static Collection<String> generateExamples(ModEnvironment modEnvironment) {
            return Configs.getAllValidPatchConfigEntries(modEnvironment).stream().map(Configs.ConfigEntry::getPatchId).filter(Objects::nonNull).sorted(Comparator.naturalOrder()).collect(Collectors.toCollection(ArrayList::new));
        }

        @Override
        public CompletableFuture<Suggestions> listSuggestions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder) throws CommandSyntaxException {
            return SuggestionContext.suggest(EXAMPLES, builder).thenApply(suggestions -> {
                suggestions.getList().sort(Comparator.comparing(suggestion -> Integer.parseInt(suggestion.getText().replace("MC-" , ""))));
                return suggestions;
            });
        }
    }
}
