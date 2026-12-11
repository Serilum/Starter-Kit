package com.serilum.starterkit.events;

import com.natamus.collective.functions.TaskFunctions;
import com.serilum.starterkit.config.ConfigHandler;
import com.serilum.starterkit.data.Variables;
import com.serilum.starterkit.functions.StarterCheckFunctions;
import com.serilum.starterkit.functions.StarterDataFunctions;
import com.serilum.starterkit.functions.StarterGearFunctions;
import com.serilum.starterkit.util.Reference;
import com.serilum.starterkit.util.Util;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;

public class StarterServerEvents {
	public static void onServerStarting(MinecraftServer minecraftServer) {
		StarterDataFunctions.init(minecraftServer);
	}

	public static void onSpawn(Level level, Entity entity) {
		if (level.isClientSide) {
			return;
		}
		
		if (!(entity instanceof Player)) {
			return;
		}

		Player player = (Player)entity;
		if (player.getTags().contains("collective.firstJoin." + Reference.MOD_ID)) { // Version < 5.5 backwards compatibility
			return;
		}

		if (!ConfigHandler.giveStarterKitOnFirstJoin) {
			return;
		}

		StarterGearFunctions.initStarterKitHandle(level, player, null);
	}

	public static void onRespawn(ServerPlayer serverPlayer, boolean returnedFromEnd) {
		if (!ConfigHandler.giveStarterKitOnRespawn || returnedFromEnd) {
			return;
		}

		ServerLevel serverLevel = serverPlayer.serverLevel();
		if (serverLevel.getGameRules().getBoolean(GameRules.RULE_KEEPINVENTORY)) {
			return;
		}

		if (ConfigHandler.giveStarterKitOnFirstJoin && StarterCheckFunctions.shouldPlayerReceiveStarterKit(serverPlayer)) {
			return;
		}

		String kitName = StarterGearFunctions.getLastReceivedKitName(serverPlayer);
		if (Variables.starterGearEntries.containsKey(kitName)) {
			TaskFunctions.enqueueCollectiveServerTask(serverLevel.getServer(), () -> {
				StarterGearFunctions.giveStarterKit(serverPlayer, null, kitName);
			}, 10);
			return;
		}

		if (!StarterCheckFunctions.hasReceivedStarterKit(serverPlayer)) {
			return;
		}

		StarterDataFunctions.resetTrackingForPlayer(serverPlayer);
		if (!ConfigHandler.giveStarterKitOnFirstJoin) {
			StarterGearFunctions.initStarterKitHandle(serverLevel, serverPlayer, null);
		}
	}

	public static void onChangeDimension(ServerPlayer serverPlayer, ResourceKey<Level> dimension) {
		if (!ConfigHandler.enableFTBTeamBasesCompatibility) {
			return;
		}

		if (!Util.isFTBTeamBasesBaseDimension(dimension)) {
			return;
		}

		String visitedBaseTag = Util.getVisitedFTBTeamBaseTag(dimension);
		if (serverPlayer.getTags().contains(visitedBaseTag)) {
			return;
		}

		serverPlayer.addTag(visitedBaseTag);

		StarterDataFunctions.resetTrackingForPlayer(serverPlayer);
		StarterGearFunctions.initStarterKitHandle(serverPlayer.level(), serverPlayer, null);
	}
}
