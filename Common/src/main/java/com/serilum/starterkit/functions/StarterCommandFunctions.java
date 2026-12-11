package com.serilum.starterkit.functions;

import com.mojang.brigadier.suggestion.SuggestionProvider;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.network.chat.Component;

public class StarterCommandFunctions {
	public static final SuggestionProvider<CommandSourceStack> activeKitSuggestions = SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(
		StarterGearFunctions.getActiveKitNames(), builder,
		value -> value.replace(" ", "_").toLowerCase(),
		value -> Component.literal(value.replace(" ", "_").toLowerCase())
	));

	public static final SuggestionProvider<CommandSourceStack> inactiveKitSuggestions = SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(
		StarterGearFunctions.getInactiveKitNames(), builder,
		value -> value.replace(" ", "_").toLowerCase(),
		value -> Component.literal(value.replace(" ", "_").toLowerCase())
	));

	public static final SuggestionProvider<CommandSourceStack> activeKitSuggestionsWithAll = SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(
		StarterGearFunctions.getActiveKitNames(true), builder,
		value -> value.replace(" ", "_").toLowerCase(),
		value -> Component.literal(value.replace(" ", "_").toLowerCase())
	));

	public static final SuggestionProvider<CommandSourceStack> inactiveKitSuggestionsWithAll = SuggestionProviders.serverOnly((server, context, builder) -> SuggestionContext.suggest(
		StarterGearFunctions.getInactiveKitNames(true), builder,
		value -> value.replace(" ", "_").toLowerCase(),
		value -> Component.literal(value.replace(" ", "_").toLowerCase())
	));
}
