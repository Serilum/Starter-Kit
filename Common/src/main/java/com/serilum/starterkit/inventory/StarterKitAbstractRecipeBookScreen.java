package com.serilum.starterkit.inventory;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.ImageButton;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.navigation.ScreenPosition;
import net.minecraft.client.gui.screens.recipebook.RecipeBookComponent;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.RecipeBookMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.crafting.display.RecipeDisplay;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public abstract class StarterKitAbstractRecipeBookScreen<T extends RecipeBookMenu> extends StarterKitAbstractContainerScreen<T> implements RecipeUpdateListener {
	private final RecipeBookComponent<?> recipeBookComponent;

	public StarterKitAbstractRecipeBookScreen(T menu, RecipeBookComponent<?> recipeBookComponent, Inventory playerInventory, Component title) {
		super(menu, playerInventory, title);
		this.recipeBookComponent = recipeBookComponent;
	}

	@Override
	protected void init() {
		super.init();
		this.recipeBookComponent.init(this.width, this.height, this.minecraft);
		this.updateScreenPositions();
		this.initButton();
	}

	protected abstract ScreenPosition getRecipeBookButtonPosition();

	private void initButton() {
		ScreenPosition buttonPosition = this.getRecipeBookButtonPosition();
		this.addWidget(this.recipeBookComponent);
		this.addRenderableWidget(new ImageButton(buttonPosition.x(), buttonPosition.y(), 20, 18, RecipeBookComponent.RECIPE_BUTTON_SPRITES, (button) -> {
			this.recipeBookComponent.toggleVisibility();
			this.updateScreenPositions();
			ScreenPosition updatedButtonPosition = this.getRecipeBookButtonPosition();
			button.setPosition(updatedButtonPosition.x(), updatedButtonPosition.y());
			this.onRecipeBookButtonClick();
		}));
		this.recipeBookComponent.setTabOrderGroup(0);
	}

	@Override
	public void updateScreenPositions() {
		if (this.recipeBookComponent.isVisible() && !this.recipeBookComponent.isWidthTooNarrow()) {
			this.leftPos = 177 + (this.width - this.imageWidth - 200) / 2;
		}
		else {
			this.leftPos = (this.width - this.imageWidth) / 2;
		}

		super.updateScreenPositions();
	}

	protected void onRecipeBookButtonClick() {
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
		if (this.recipeBookComponent.isVisible() && this.recipeBookComponent.isWidthTooNarrow()) {
			this.extractBackground(guiGraphics);
		}
		else {
			super.extractContents(guiGraphics);
		}

		guiGraphics.nextStratum();
		this.recipeBookComponent.extractRenderState(guiGraphics);
		guiGraphics.nextStratum();
		this.extractCarriedItem(guiGraphics);
	}

	@Override
	protected void updateSlotWidgets() {
		List<SlotWidget> slotWidgets = new ArrayList<>();

		for (Slot slot : this.menu.slots) {
			slotWidgets.add(new SlotWidget(slot, this.minecraft, this.imageWidth, this.leftPos, this.topPos, SlotWidget.defaultTooltipWithCustomEmpty(this.minecraft, this.recipeBookComponent::getGhostSlotTooltip)));
		}

		this.setSlotWidgets(slotWidgets);
	}

	@Override
	protected void extractSlots(GuiGraphicsExtractor guiGraphics) {
		super.extractSlots(guiGraphics);
		this.recipeBookComponent.extractGhostRecipe(guiGraphics, this.leftPos, this.topPos, this.isBiggerResultSlot());
	}

	protected boolean isBiggerResultSlot() {
		return true;
	}

	public boolean charTyped(@NotNull CharacterEvent characterEvent) {
		return this.recipeBookComponent.charTyped(characterEvent) || super.charTyped(characterEvent);
	}

	@Override
	public boolean keyPressed(@NotNull KeyEvent keyEvent) {
		return this.recipeBookComponent.keyPressed(keyEvent) || super.keyPressed(keyEvent);
	}

	@Override
	public boolean isInputCaptured() {
		return super.isInputCaptured() || this.recipeBookComponent.capturesInput();
	}

	@Override
	public boolean mouseClicked(@NotNull MouseButtonEvent mouseButtonEvent, boolean doubleClick) {
		if (this.recipeBookComponent.mouseClicked(mouseButtonEvent, doubleClick)) {
			this.setFocused(this.recipeBookComponent);
			return true;
		}

		if (this.recipeBookComponent.isWidthTooNarrow() && this.recipeBookComponent.isVisible()) {
			return true;
		}

		return super.mouseClicked(mouseButtonEvent, doubleClick);
	}

	@Override
	@Nullable
	protected SlotWidget getHoveredSlot() {
		if (this.recipeBookComponent.isWidthTooNarrow() && this.recipeBookComponent.isVisible()) {
			return null;
		}

		return super.getHoveredSlot();
	}

	@Override
	protected boolean hasClickedOutside(double mouseX, double mouseY) {
		boolean clickedOutside = super.hasClickedOutside(mouseX, mouseY);
		return this.recipeBookComponent.hasClickedOutside(mouseX, mouseY, this.leftPos, this.topPos, this.imageWidth, this.imageHeight) && clickedOutside;
	}

	@Override
	protected void slotClicked(@Nullable SlotWidget slotWidget, int slotId, int mouseButton, ContainerInput containerInput) {
		super.slotClicked(slotWidget, slotId, mouseButton, containerInput);
		this.recipeBookComponent.slotClicked(slotWidget);
	}

	@Override
	public void containerTick() {
		super.containerTick();
		this.recipeBookComponent.tick();
	}

	@Override
	public void recipesUpdated() {
		this.recipeBookComponent.recipesUpdated();
	}

	@Override
	public void fillGhostRecipe(@NotNull RecipeDisplay recipeDisplay) {
		this.recipeBookComponent.fillGhostRecipe(recipeDisplay);
	}
}
