package com.serilum.starterkit.inventory;

import com.serilum.collective.functions.GearFunctions;
import com.serilum.collective.implementations.networking.api.Dispatcher;
import com.serilum.starterkit.config.ConfigHandler;
import com.serilum.starterkit.data.ConstantsClient;
import com.serilum.starterkit.data.VariablesClient;
import com.serilum.starterkit.functions.StarterClientFunctions;
import com.serilum.starterkit.networking.packets.ToServerSendKitChoicePacket;
import com.serilum.starterkit.util.Reference;
import com.serilum.starterkit.util.Util;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ComponentRenderUtils;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.screens.social.EntityPortraitWidget;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.core.NonNullList;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.EntityEquipment;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3x2fStack;

import java.util.Arrays;
import java.util.List;

public class StarterKitInventoryScreen extends StarterKitAbstractContainerScreen<StarterKitInventoryMenu> {
	private boolean buttonClicked;


	public StarterKitInventoryScreen(Player player) {
		super(new StarterKitInventoryMenu(player), VariablesClient.cachedStarterKitInventory, Util.getKitNameComponent(VariablesClient.cachedStarterKitName).withStyle(ChatFormatting.BOLD));

		if (player == null) {
			return;
		}

		Inventory kitInventory = VariablesClient.cachedStarterKitInventory;
		if (kitInventory == null) {
			return;
		}

		NonNullList<ItemStack> itemList = kitInventory.getNonEquipmentItems();

		EntityEquipment entityEquipment = GearFunctions.getEntityEquipment(kitInventory);
		List<ItemStack> armourList = Arrays.asList(entityEquipment.get(EquipmentSlot.HEAD), entityEquipment.get(EquipmentSlot.CHEST), entityEquipment.get(EquipmentSlot.LEGS), entityEquipment.get(EquipmentSlot.FEET)); // kitInventory.armor;
		List<ItemStack> offhandList = Arrays.asList(entityEquipment.get(EquipmentSlot.OFFHAND));

		player.getInventory().setSelectedSlot(0);
		player.setItemSlot(EquipmentSlot.HEAD, armourList.get(0));
		player.setItemSlot(EquipmentSlot.CHEST, armourList.get(1));
		player.setItemSlot(EquipmentSlot.LEGS, armourList.get(2));
		player.setItemSlot(EquipmentSlot.FEET, armourList.get(3));
		player.setItemSlot(EquipmentSlot.MAINHAND, itemList.get(0));
		player.setItemSlot(EquipmentSlot.OFFHAND, offhandList.get(0));

		if (!ConstantsClient.mc.gui.hud.isHidden()) {
			ConstantsClient.mc.gui.hud.toggle();
		}
	}

	public void containerTick() {
	}

	public void onClose() {
		if (ConfigHandler.lockKitChoiceScreen) {
			return;
		}

		super.onClose();
	}

	protected void init() {
		super.init();

		setupButtons();
	}

	protected ScreenPosition getRecipeBookButtonPosition() {
		return new ScreenPosition(this.leftPos + 104, this.height / 2 - 22);
	}

	private void setupButtons() {
		Button previousKitButton = Button.builder(Component.literal(" < "), (button) -> {
			StarterClientFunctions.cycleChooseKitScreen(this.minecraft.player, false);
		}).bounds(this.width/2 + 13, this.height/2 - 21, 30, 16).build();

		Button nextKitButton = Button.builder(Component.literal(" > "), (button) -> {
			StarterClientFunctions.cycleChooseKitScreen(this.minecraft.player, true);
		}).bounds(this.width/2 + 47, this.height/2 - 21, 30, 16).build();

		Button chooseKitButton = Button.builder(Component.translatable("collective.starterkit.gui.choose", Reference.NAME), (button) -> {
			StarterClientFunctions.clearPriorEquipmentCache();
			Dispatcher.sendToServer(new ToServerSendKitChoicePacket(VariablesClient.cachedStarterKitName));
			ConstantsClient.mc.gui.setScreen(null);
		}).bounds(this.width/2 - 60, this.height/2 + 88, 120, 20).build();

		this.addRenderableWidget(previousKitButton);
		this.addRenderableWidget(nextKitButton);
		this.addRenderableWidget(chooseKitButton);
	}

	protected void extractLabels(@NotNull GuiGraphicsExtractor guiGraphics) {
		String playerName = "";
		if (this.minecraft.player != null) {
			playerName = this.minecraft.player.getName().getString();
		}

		// Header
		String headerString = Util.getCustomTextComponent(ConfigHandler.chooseKitText, playerName).getString();
		if (playerName.isEmpty()) {
			headerString = headerString.replace(", p", "P");
		}

		Component headerComponent = Component.literal(headerString).withStyle(ChatFormatting.GOLD).withStyle(ChatFormatting.BOLD);
		int headerWidth = this.font.width(headerComponent);
		guiGraphics.text(this.font, headerComponent, -((headerWidth - this.imageWidth)/2), -16, 0xFFFFFFFF, true);

		// Kit Name
		String fullKitName = Util.getKitNameComponent(VariablesClient.cachedStarterKitName).getString();
		String kitName = fullKitName;
		while (this.font.width(kitName) > 88) {
			kitName = Util.removeLastChar(kitName);
		}

		if (!fullKitName.equalsIgnoreCase(kitName)) {
			kitName += "...";
		}

		guiGraphics.text(this.font, kitName, 79, 7, 0xFF323200, false);

		// Kit Description
		if (VariablesClient.cachedStarterKitDescriptions.containsKey(VariablesClient.cachedStarterKitName.toLowerCase())) {
			Matrix3x2fStack matrixStack = guiGraphics.pose();
			matrixStack.pushMatrix();

			String kitDescription = VariablesClient.cachedStarterKitDescriptions.get(VariablesClient.cachedStarterKitName.toLowerCase());
			Component descriptionComponent = Util.getCustomTextComponent(kitDescription);

			matrixStack.scale(0.66F, 0.66F);

			int y = 28;
			List<FormattedCharSequence> descriptionLines = ComponentRenderUtils.wrapComponents(descriptionComponent, 136, this.minecraft.font);
			for (FormattedCharSequence line : descriptionLines) {
				int x = 120;
				if (y > 28) {
					x -= 2;
				}

				if (y > 70 && descriptionLines.size() > 6) {
					guiGraphics.text(this.font, "...", x + 132, y, 0xFF323200, false);
				}

				guiGraphics.text(this.font, line, x, y, 0xFF323200, false);
				y += 10;

				if (y > 80) {
					break;
				}
			}

			matrixStack.popMatrix();
		}
	}

	public void extractBackground(@NotNull GuiGraphicsExtractor guiGraphics) {
		super.extractBackground(guiGraphics);

		int left = this.leftPos;
		int top = this.topPos;
		guiGraphics.blit(GuiPipeline.TEXTURED, INVENTORY_LOCATION, left, top, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);
		EntityPortraitWidget.extractEntityInInventoryFollowsMouse(guiGraphics, left + 26, top + 8, left + 75, top + 78, 30.0F, 0.0625F, this.minecraft.player);
	}

	public boolean mouseReleased(@NotNull MouseButtonEvent mouseButtonEvent) {
		if (this.buttonClicked) {
			this.buttonClicked = false;
			return true;
		} else {
			return super.mouseReleased(mouseButtonEvent);
		}
	}

	protected void slotClicked(@Nullable SlotWidget slotWidget, int slotId, int mouseButton, @NotNull ContainerInput containerInput) {

	}

	public void recipesUpdated() {

	}
}
