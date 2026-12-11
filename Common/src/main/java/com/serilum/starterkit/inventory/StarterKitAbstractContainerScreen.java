package com.serilum.starterkit.inventory;

import com.serilum.starterkit.data.Constants;
import com.serilum.starterkit.util.Reference;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.ComponentPath;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.inventory.SlotGroup;
import net.minecraft.client.gui.components.inventory.SlotWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.MenuAccess;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

public abstract class StarterKitAbstractContainerScreen<T extends AbstractContainerMenu> extends Screen implements MenuAccess<T> {
	public static final Identifier INVENTORY_LOCATION = Identifier.fromNamespaceAndPath(Reference.MOD_ID, "textures/gui/container/inventory.png");
	private static final Component EQUIPMENT_GROUP_NAME = Component.translatable("narration.slot_group.equipment");
	private static final Component INPUT_GROUP_NAME = Component.translatable("narration.slot_group.input");
	private static final Component SECOND_INPUT_GROUP_NAME = Component.translatable("narration.slot_group.second_input");
	private static final Component FUEL_GROUP_NAME = Component.translatable("narration.slot_group.fuel");
	private static final Component RESULT_GROUP_NAME = Component.translatable("narration.slot_group.result");
	private static final Component INVENTORY_GROUP_NAME = Component.translatable("narration.slot_group.inventory");
	private static final Component HOTBAR_GROUP_NAME = Component.translatable("narration.slot_group.hotbar");
	private static final Component DESTROY_ITEM_GROUP_NAME = Component.translatable("inventory.binSlot");
	private static final long DOUBLE_KEY_PRESS_THRESHOLD_MS = 250L;
	private static final float KEYBOARD_CARRIED_ITEM_SMOOTHING_MS = 50.0F;
	protected int imageWidth = 176;
	protected int imageHeight = 166;
	protected int titleLabelX;
	protected int titleLabelY;
	protected int inventoryLabelX;
	protected int inventoryLabelY;
	protected T menu;
	protected Component playerInventoryTitle;
	private final List<SlotGroup> slotGroups = new ArrayList<>();
	@Nullable
	private SlotWidget lastClickSlotWidget;
	@Nullable
	private SlotWidget lastKeyPressedSlotWidget;
	protected int leftPos;
	protected int topPos;
	protected final Set<SlotWidget> quickCraftSlots = new HashSet<>();
	private boolean isQuickCrafting;
	private int quickCraftingType;
	private int quickCraftingButton;
	private boolean skipNextRelease;
	private int quickCraftingRemainder;
	private boolean doubleclick;
	private boolean doubleKeyPress;
	private long lastKeyPressTime;
	private int lastKeyPressed;
	private ItemStack lastQuickMoved = ItemStack.EMPTY;
	private boolean carriedItemAnimStarted;
	private float carriedItemAnimX;
	private float carriedItemAnimY;
	private long carriedItemAnimTime;

	public StarterKitAbstractContainerScreen(T menu, Inventory playerInventory, Component title) {
		super(title);

		if (playerInventory == null) {
			Constants.logger.warn(Constants.logPrefix + "Cannot initiate StarterKitAbstractContainerScreen, the playerInventory is null.");
			return;
		}

		this.menu = menu;
		this.playerInventoryTitle = playerInventory.getDisplayName();
		this.skipNextRelease = true;
		this.titleLabelX = 8;
		this.titleLabelY = 6;
		this.inventoryLabelX = 8;
		this.inventoryLabelY = this.imageHeight - 94;
	}

	@Override
	protected void init() {
		this.leftPos = (this.width - this.imageWidth) / 2;
		this.topPos = (this.height - this.imageHeight) / 2;

		if (this.menu == null) {
			return;
		}

		this.updateSlotWidgets();
	}

	protected void updateSlotWidgets() {
		List<SlotWidget> slotWidgets = new ArrayList<>();

		for (Slot slot : this.menu.slots) {
			slotWidgets.add(new SlotWidget(slot, this.minecraft, this.imageWidth, this.leftPos, this.topPos, SlotWidget.defaultTooltip(this.minecraft)));
		}

		this.setSlotWidgets(slotWidgets);
	}

	protected final void setSlotWidgets(List<SlotWidget> slotWidgets) {
		for (SlotGroup slotGroup : this.slotGroups) {
			this.removeWidget(slotGroup);
		}

		this.slotGroups.clear();

		Map<Slot.Section, List<SlotWidget>> slotWidgetsPerSection = new EnumMap<>(Slot.Section.class);
		for (SlotWidget slotWidget : slotWidgets) {
			slotWidgetsPerSection.computeIfAbsent(slotWidget.slot().getSection(), section -> new ArrayList<>()).add(slotWidget);
		}

		for (Slot.Section section : slotWidgetsPerSection.keySet()) {
			SlotGroup slotGroup = this.addWidget(new SlotGroup(this.getSlotGroupName(section), slotWidgetsPerSection.get(section)));
			slotGroup.setTabOrderGroup(this.getTabOrderGroup(section));
			this.slotGroups.add(slotGroup);
		}
	}

	private Component getSlotGroupName(Slot.Section section) {
		return switch (section) {
			case EQUIPMENT -> EQUIPMENT_GROUP_NAME;
			case CONTAINER -> this.getTitle();
			case INPUT -> INPUT_GROUP_NAME;
			case SECOND_INPUT -> SECOND_INPUT_GROUP_NAME;
			case FUEL -> FUEL_GROUP_NAME;
			case RESULT -> RESULT_GROUP_NAME;
			case INVENTORY -> INVENTORY_GROUP_NAME;
			case HOTBAR -> HOTBAR_GROUP_NAME;
			case DESTROY_ITEM -> DESTROY_ITEM_GROUP_NAME;
		};
	}

	protected int getTabOrderGroup(Slot.Section section) {
		return switch (section) {
			case EQUIPMENT -> 1;
			case CONTAINER -> 2;
			case INPUT -> 4;
			case SECOND_INPUT -> 5;
			case FUEL -> 6;
			case RESULT -> 8;
			case INVENTORY -> 10;
			case HOTBAR, DESTROY_ITEM -> 11;
		};
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor guiGraphics) {
		if (this.menu == null) {
			return;
		}

		this.extractContents(guiGraphics);
		this.extractCarriedItem(guiGraphics);
	}

	public void extractContents(GuiGraphicsExtractor guiGraphics) {
		int left = this.leftPos;
		int top = this.topPos;
		super.extractRenderState(guiGraphics);

		guiGraphics.pose().pushMatrix();
		guiGraphics.pose().translate(left, top);
		this.extractLabels(guiGraphics);
		guiGraphics.pose().popMatrix();

		this.extractSlots(guiGraphics);
	}

	public void updateScreenPositions() {
		for (SlotGroup slotGroup : this.slotGroups) {
			slotGroup.updateX(this.leftPos);
		}
	}

	public void extractCarriedItem(GuiGraphicsExtractor guiGraphics) {
		ItemStack carried = this.menu.getCarried();
		if (carried.isEmpty()) {
			this.carriedItemAnimStarted = false;
			return;
		}

		if (this.isQuickCrafting && this.quickCraftSlots.size() > 1) {
			carried = carried.copyWithCount(this.quickCraftingRemainder);
		}

		guiGraphics.nextStratum();

		int x;
		int y;
		ComponentPath currentFocusPath = this.getCurrentFocusPath();
		if (this.minecraft.getLastInputType().isKeyboard() && currentFocusPath != null && currentFocusPath.leafComponent() instanceof AbstractWidget focusedWidget) {
			float targetX = focusedWidget.getX() + 2;
			float targetY = focusedWidget.getY() - 2;
			long now = Util.getMillis();

			if (this.carriedItemAnimStarted) {
				float lerpFactor = 1.0F - (float)Math.exp((float)(-(now - this.carriedItemAnimTime)) / KEYBOARD_CARRIED_ITEM_SMOOTHING_MS);
				this.carriedItemAnimX = Mth.lerp(lerpFactor, this.carriedItemAnimX, targetX);
				this.carriedItemAnimY = Mth.lerp(lerpFactor, this.carriedItemAnimY, targetY);
			}
			else {
				this.carriedItemAnimX = targetX;
				this.carriedItemAnimY = targetY;
				this.carriedItemAnimStarted = true;
			}

			this.carriedItemAnimTime = now;
			x = Math.round(this.carriedItemAnimX);
			y = Math.round(this.carriedItemAnimY);
		}
		else {
			this.carriedItemAnimStarted = false;
			x = guiGraphics.mouseX() - 8;
			y = guiGraphics.mouseY() - 8;
		}

		this.extractFloatingItem(guiGraphics, carried, x, y);
	}

	protected void extractSlots(GuiGraphicsExtractor guiGraphics) {
		for (SlotGroup slotGroup : this.slotGroups) {
			for (SlotWidget slotWidget : slotGroup.children()) {
				if (slotWidget.slot().isActive()) {
					this.updateQuickCrafting(slotWidget);
				}
			}

			slotGroup.extractRenderState(guiGraphics);
		}
	}

	private void extractFloatingItem(GuiGraphicsExtractor guiGraphics, ItemStack carried, int x, int y) {
		guiGraphics.item(carried, x, y);
		guiGraphics.itemDecorations(this.font, carried, x, y);
	}

	protected void extractLabels(GuiGraphicsExtractor guiGraphics) {
		guiGraphics.text(this.font, this.title, this.titleLabelX, this.titleLabelY, -12566464, false);
		guiGraphics.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, -12566464, false);
	}

	private void updateQuickCrafting(SlotWidget slotWidget) {
		Slot slot = slotWidget.slot();
		ItemStack carried = this.menu.getCarried();

		if (this.isQuickCrafting && this.quickCraftSlots.size() > 1 && this.quickCraftSlots.contains(slotWidget) && !carried.isEmpty()) {
			if (AbstractContainerMenu.canItemQuickReplace(slot, carried, true) && this.menu.canDragTo(slot)) {
				int maxSize = Math.min(carried.getMaxStackSize(), slot.getMaxStackSize(carried));
				int carry = 0;
				if (!slot.getItem().isEmpty()) {
					carry = slot.getItem().getCount();
				}

				int newCount = AbstractContainerMenu.getQuickCraftPlaceCount(this.quickCraftSlots.size(), this.quickCraftingType, carried) + carry;
				String overrideItemCount = null;
				if (newCount > maxSize) {
					newCount = maxSize;
					overrideItemCount = ChatFormatting.YELLOW.toString() + maxSize;
				}

				slotWidget.overrideItemToRender(carried.copyWithCount(newCount), overrideItemCount);
				return;
			}

			this.quickCraftSlots.remove(slotWidget);
			this.recalculateQuickCraftRemaining();
		}

		slotWidget.overrideItemToRender(null, null);
	}

	private void recalculateQuickCraftRemaining() {
		ItemStack carried = this.menu.getCarried();
		if (carried.isEmpty() || !this.isQuickCrafting) {
			return;
		}

		if (this.quickCraftingType == 2) {
			this.quickCraftingRemainder = carried.getMaxStackSize();
			return;
		}

		this.quickCraftingRemainder = carried.getCount();

		for (SlotWidget slotWidget : this.quickCraftSlots) {
			Slot slot = slotWidget.slot();
			ItemStack slotStack = slot.getItem();
			int carry = 0;
			if (!slotStack.isEmpty()) {
				carry = slotStack.getCount();
			}

			int maxSize = Math.min(carried.getMaxStackSize(), slot.getMaxStackSize(carried));
			int newCount = Math.min(AbstractContainerMenu.getQuickCraftPlaceCount(this.quickCraftSlots.size(), this.quickCraftingType, carried) + carry, maxSize);
			this.quickCraftingRemainder -= newCount - carry;
		}
	}

	@Nullable
	protected SlotWidget getHoveredSlot() {
		double mouseX = this.minecraft.mouseHandler.getScaledXPos(this.minecraft.getWindow());
		double mouseY = this.minecraft.mouseHandler.getScaledYPos(this.minecraft.getWindow());

		for (SlotGroup slotGroup : this.slotGroups) {
			for (SlotWidget slotWidget : slotGroup.children()) {
				if (slotWidget.isMouseOver(mouseX, mouseY)) {
					return slotWidget;
				}
			}
		}

		return null;
	}

	private static int getContainerClickButton(MouseButtonEvent mouseButtonEvent) {
		return switch (mouseButtonEvent.button()) {
			case 1 -> 0;
			case 3 -> 1;
			default -> mouseButtonEvent.button();
		};
	}

	private static int getContainerClickButton(KeyEvent keyEvent) {
		if (keyEvent.hasControlDown()) {
			return 1;
		}

		return 0;
	}

	@Override
	public boolean mouseClicked(@NotNull MouseButtonEvent mouseButtonEvent, boolean doubleClick) {
		boolean mouseClickedResult = super.mouseClicked(mouseButtonEvent, doubleClick);
		boolean cloning = this.minecraft.options.keyPickItem.matchesMouse(mouseButtonEvent) && this.minecraft.player.hasInfiniteMaterials();
		SlotWidget slotWidget = this.getHoveredSlot();
		this.doubleclick = this.lastClickSlotWidget == slotWidget && doubleClick;
		this.lastClickSlotWidget = slotWidget;
		this.skipNextRelease = false;

		if (!mouseButtonEvent.isLeftMouse() && !mouseButtonEvent.isRightMouse() && !cloning) {
			return this.checkHotbarSwap((keyMapping) -> keyMapping.matchesMouse(mouseButtonEvent)) || mouseClickedResult;
		}

		if (this.isQuickCrafting) {
			return true;
		}

		int slotId;
		if (this.hasClickedOutside(mouseButtonEvent.x(), mouseButtonEvent.y())) {
			slotId = -999;
		}
		else {
			if (slotWidget == null) {
				return true;
			}

			slotId = slotWidget.slot().index;
		}

		if (this.menu.getCarried().isEmpty()) {
			this.tryPickUpItem(slotWidget, slotId, getContainerClickButton(mouseButtonEvent), cloning, mouseButtonEvent.hasShiftDown());
		}
		else {
			this.setupQuickCrafting(mouseButtonEvent.isLeftMouse(), mouseButtonEvent.isRightMouse(), cloning, getContainerClickButton(mouseButtonEvent));
		}

		return true;
	}

	private void tryPickUpItem(@Nullable SlotWidget slotWidget, int slotId, int buttonNum, boolean cloning, boolean hasShiftDown) {
		ContainerInput containerInput = ContainerInput.PICKUP;
		if (cloning) {
			containerInput = ContainerInput.CLONE;
		}
		else if (slotId == -999) {
			containerInput = ContainerInput.THROW;
		}
		else if (hasShiftDown) {
			containerInput = ContainerInput.QUICK_MOVE;
		}

		this.slotClicked(slotWidget, slotId, buttonNum, containerInput);
		this.skipNextRelease = true;
	}

	private void setupQuickCrafting(boolean shouldBeCharitable, boolean shouldBeGreedy, boolean cloning, int buttonNum) {
		this.isQuickCrafting = true;
		this.quickCraftingButton = buttonNum;
		this.quickCraftSlots.clear();

		if (shouldBeGreedy) {
			this.quickCraftingType = 1;
		}
		else if (cloning) {
			this.quickCraftingType = 2;
		}
		else if (shouldBeCharitable) {
			this.quickCraftingType = 0;
		}
	}

	private boolean checkHotbarSwap(Predicate<KeyMapping> matches) {
		if (!this.menu.getCarried().isEmpty()) {
			return false;
		}

		SlotWidget hoveredSlotWidget = this.getSlotWidgetToMove();
		if (hoveredSlotWidget == null) {
			return false;
		}

		Slot hoveredSlot = hoveredSlotWidget.slot();
		if (matches.test(this.minecraft.options.keySwapOffhand)) {
			this.slotClicked(hoveredSlotWidget, hoveredSlot.index, 40, ContainerInput.SWAP);
			return true;
		}

		for (int i = 0; i < 9; i++) {
			if (matches.test(this.minecraft.options.keyHotbarSlots[i])) {
				this.slotClicked(hoveredSlotWidget, hoveredSlot.index, i, ContainerInput.SWAP);
				return true;
			}
		}

		return false;
	}

	@Nullable
	private SlotWidget getSlotWidgetToMove() {
		SlotWidget hoveredSlotWidget = this.getHoveredSlot();
		if (hoveredSlotWidget != null) {
			return hoveredSlotWidget;
		}

		return this.getFocusedSlotWidget();
	}

	protected boolean hasClickedOutside(double mouseX, double mouseY) {
		return mouseX < this.leftPos || mouseY < this.topPos || mouseX >= this.leftPos + this.imageWidth || mouseY >= this.topPos + this.imageHeight;
	}

	@Override
	public boolean mouseDragged(@NotNull MouseButtonEvent mouseButtonEvent, double dragX, double dragY) {
		SlotWidget slotWidget = this.getHoveredSlot();
		ItemStack carried = this.menu.getCarried();

		if (slotWidget != null && this.shouldAddSlotToQuickCraft(slotWidget, carried, this.doubleclick) && this.quickCraftSlots.add(slotWidget)) {
			this.recalculateQuickCraftRemaining();
			return true;
		}

		return super.mouseDragged(mouseButtonEvent, dragX, dragY);
	}

	@Override
	public boolean mouseReleased(@NotNull MouseButtonEvent mouseButtonEvent) {
		SlotWidget slotWidget = this.getHoveredSlot();

		int slotId = -1;
		if (this.hasClickedOutside(mouseButtonEvent.x(), mouseButtonEvent.y())) {
			slotId = -999;
		}
		else if (slotWidget != null) {
			slotId = slotWidget.slot().index;
		}

		if (this.handleDoublePress(slotWidget, this.doubleclick, mouseButtonEvent.hasShiftDown(), getContainerClickButton(mouseButtonEvent))) {
			this.doubleclick = false;
			this.isQuickCrafting = false;
			return super.mouseReleased(mouseButtonEvent);
		}

		if (this.isQuickCrafting && this.quickCraftingButton != getContainerClickButton(mouseButtonEvent)) {
			this.isQuickCrafting = false;
			this.quickCraftSlots.clear();
			this.skipNextRelease = true;
			return true;
		}

		if (this.skipNextRelease) {
			this.skipNextRelease = false;
			return true;
		}

		if (this.isQuickCrafting && !this.quickCraftSlots.isEmpty()) {
			this.quickCraftToSlots();
		}
		else if (!this.menu.getCarried().isEmpty()) {
			this.releaseCarriedItem(slotWidget, slotId, getContainerClickButton(mouseButtonEvent), this.minecraft.options.keyPickItem.matchesMouse(mouseButtonEvent), mouseButtonEvent.hasShiftDown());
		}

		this.isQuickCrafting = false;
		return super.mouseReleased(mouseButtonEvent);
	}

	private boolean handleDoublePress(@Nullable SlotWidget slotWidget, boolean isDoublePress, boolean hasShiftDown, int buttonNum) {
		if (slotWidget == null || !isDoublePress || buttonNum != 0 || !this.menu.canTakeItemForPickAll(ItemStack.EMPTY, slotWidget.slot())) {
			return false;
		}

		int slotId = slotWidget.slot().index;
		if (!hasShiftDown) {
			this.slotClicked(slotWidget, slotId, buttonNum, ContainerInput.PICKUP_ALL);
			return true;
		}

		if (this.lastQuickMoved.isEmpty()) {
			return true;
		}

		for (SlotGroup slotGroup : this.slotGroups) {
			for (SlotWidget targetWidget : slotGroup.children()) {
				Slot target = targetWidget.slot();
				if (target.mayPickup(this.minecraft.player) && target.hasItem() && target.container == slotWidget.slot().container && AbstractContainerMenu.canItemQuickReplace(target, this.lastQuickMoved, true)) {
					this.slotClicked(targetWidget, target.index, buttonNum, ContainerInput.QUICK_MOVE);
				}
			}
		}

		return true;
	}

	private void releaseCarriedItem(@Nullable SlotWidget slotWidget, int slotId, int buttonNum, boolean cloning, boolean hasShiftDown) {
		ContainerInput containerInput = ContainerInput.PICKUP;
		if (cloning) {
			containerInput = ContainerInput.CLONE;
		}
		else if (slotId != -999 && hasShiftDown) {
			containerInput = ContainerInput.QUICK_MOVE;
		}

		this.slotClicked(slotWidget, slotId, buttonNum, containerInput);
	}

	@SuppressWarnings("SameParameterValue")
	protected boolean isHovering(int x, int y, int width, int height, double mouseX, double mouseY) {
		int left = this.leftPos;
		int top = this.topPos;
		mouseX -= left;
		mouseY -= top;
		return mouseX >= (double)(x - 1) && mouseX < (double)(x + width + 1) && mouseY >= (double)(y - 1) && mouseY < (double)(y + height + 1);
	}

	protected void slotClicked(@Nullable SlotWidget slotWidget, int slotId, int buttonNum, ContainerInput containerInput) {
		if (slotWidget != null) {
			Slot slot = slotWidget.slot();
			slotId = slot.index;
			slotWidget.clickSlot(containerInput);

			if (containerInput == ContainerInput.QUICK_MOVE) {
				this.updateLastQuickMoved(slot);
			}
		}

		this.minecraft.gameMode.handleContainerInput(this.menu.containerId, slotId, buttonNum, containerInput, this.minecraft.player);
	}

	protected void updateLastQuickMoved(@Nullable Slot slot) {
		if (slot != null && slot.hasItem()) {
			this.lastQuickMoved = slot.getItem().copy();
			return;
		}

		this.lastQuickMoved = ItemStack.EMPTY;
	}

	protected void handleSlotStateChanged(int slotId, int containerId, boolean newState) {
		this.minecraft.gameMode.handleSlotStateChanged(slotId, containerId, newState);
	}

	@Override
	public boolean keyPressed(@NotNull KeyEvent keyEvent) {
		if (this.isInputCaptured()) {
			return super.keyPressed(keyEvent);
		}

		boolean keyPressedResult = super.keyPressed(keyEvent);
		if (this.minecraft.options.keyInventory.matches(keyEvent)) {
			this.onClose();
			return true;
		}

		this.checkHotbarKeyPressed(keyEvent);

		boolean selectionPressed = keyEvent.isSelection() && !keyEvent.repeat();
		if (selectionPressed) {
			this.skipNextRelease = false;
		}

		SlotWidget focusedSlotWidget = this.getFocusedSlotWidget();
		if (!keyEvent.repeat()) {
			this.doubleKeyPress = this.lastKeyPressedSlotWidget == focusedSlotWidget && Util.getMillis() - this.lastKeyPressTime < DOUBLE_KEY_PRESS_THRESHOLD_MS && this.lastKeyPressed == keyEvent.key();
			this.lastKeyPressTime = Util.getMillis();
			this.lastKeyPressedSlotWidget = focusedSlotWidget;
			this.lastKeyPressed = keyEvent.key();
		}

		SlotWidget slotWidget = null;
		if (focusedSlotWidget != null) {
			if (selectionPressed && !this.isQuickCrafting) {
				boolean cloning = keyEvent.hasAltDown() && this.minecraft.player.hasInfiniteMaterials();
				if (this.menu.getCarried().isEmpty()) {
					this.tryPickUpItem(focusedSlotWidget, focusedSlotWidget.slot().index, getContainerClickButton(keyEvent), cloning, keyEvent.hasShiftDown());
				}
				else {
					this.setupQuickCrafting(!keyEvent.hasControlDown(), keyEvent.hasControlDown(), cloning, getContainerClickButton(keyEvent));
				}
			}

			if (this.shouldAddSlotToQuickCraft(focusedSlotWidget, this.menu.getCarried(), this.doubleKeyPress) && this.quickCraftSlots.add(focusedSlotWidget)) {
				this.recalculateQuickCraftRemaining();
			}

			slotWidget = focusedSlotWidget;
		}

		SlotWidget hoveredSlotWidget = this.getHoveredSlot();
		if (hoveredSlotWidget != null && hoveredSlotWidget.slot().hasItem()) {
			slotWidget = hoveredSlotWidget;
		}

		if (slotWidget != null) {
			if (this.minecraft.options.keyPickItem.matches(keyEvent) && this.minecraft.player.hasInfiniteMaterials()) {
				this.slotClicked(slotWidget, slotWidget.slot().index, 0, ContainerInput.CLONE);
			}
			else if (this.minecraft.options.keyDrop.matches(keyEvent)) {
				this.slotClicked(slotWidget, slotWidget.slot().index, getContainerClickButton(keyEvent), ContainerInput.THROW);
			}
		}

		return keyPressedResult;
	}

	@Override
	public boolean keyReleased(@NotNull KeyEvent keyEvent) {
		if (!keyEvent.isSelection()) {
			return super.keyReleased(keyEvent);
		}

		SlotWidget slotWidget = this.getFocusedSlotWidget();
		if (this.handleDoublePress(slotWidget, this.doubleKeyPress, keyEvent.hasShiftDown(), getContainerClickButton(keyEvent))) {
			this.doubleKeyPress = false;
			this.isQuickCrafting = false;
			return super.keyReleased(keyEvent);
		}

		if (this.skipNextRelease) {
			this.skipNextRelease = false;
			return true;
		}

		if (this.isQuickCrafting && !this.quickCraftSlots.isEmpty()) {
			this.quickCraftToSlots();
		}
		else if (slotWidget != null && !this.menu.getCarried().isEmpty()) {
			ContainerInput containerInput = ContainerInput.PICKUP;
			if (keyEvent.hasShiftDown()) {
				containerInput = ContainerInput.QUICK_MOVE;
			}

			this.slotClicked(slotWidget, slotWidget.slot().index, getContainerClickButton(keyEvent), containerInput);
		}

		this.isQuickCrafting = false;
		return super.keyReleased(keyEvent);
	}

	@SuppressWarnings("UnusedReturnValue")
	protected boolean checkHotbarKeyPressed(KeyEvent keyEvent) {
		return this.checkHotbarSwap((keyMapping) -> keyMapping.matches(keyEvent));
	}

	@Nullable
	protected SlotWidget getFocusedSlotWidget() {
		if (!this.minecraft.getLastInputType().isKeyboard()) {
			return null;
		}

		ComponentPath currentFocusPath = this.getCurrentFocusPath();
		if (currentFocusPath != null && currentFocusPath.leafComponent() instanceof SlotWidget focusedSlotWidget) {
			return focusedSlotWidget;
		}

		return null;
	}

	@Override
	public void removed() {
		if (this.minecraft.player != null) {
			this.menu.removed(this.minecraft.player);
		}
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public final void tick() {
		super.tick();

		if (this.minecraft.player.isAlive() && !this.minecraft.player.isRemoved()) {
			this.containerTick();
		}
		else {
			this.minecraft.player.closeContainer();
		}
	}

	protected void containerTick() {
	}

	private boolean shouldAddSlotToQuickCraft(SlotWidget slotWidget, ItemStack carried, boolean doublePress) {
		return this.isQuickCrafting && !carried.isEmpty() && (carried.getCount() > this.quickCraftSlots.size() || this.quickCraftingType == 2) && AbstractContainerMenu.canItemQuickReplace(slotWidget.slot(), carried, true) && slotWidget.slot().mayPlace(carried) && this.menu.canDragTo(slotWidget.slot()) && !doublePress;
	}

	private void quickCraftToSlots() {
		this.slotClicked(null, -999, AbstractContainerMenu.getQuickcraftMask(0, this.quickCraftingType), ContainerInput.QUICK_CRAFT);

		for (SlotWidget quickSlotWidget : this.quickCraftSlots) {
			this.slotClicked(quickSlotWidget, quickSlotWidget.slot().index, AbstractContainerMenu.getQuickcraftMask(1, this.quickCraftingType), ContainerInput.QUICK_CRAFT);
		}

		this.slotClicked(null, -999, AbstractContainerMenu.getQuickcraftMask(2, this.quickCraftingType), ContainerInput.QUICK_CRAFT);
		this.quickCraftSlots.clear();
	}

	public @NotNull T getMenu() {
		return this.menu;
	}

	@Override
	public void onClose() {
		SlotWidget hoveredSlotWidget = this.getHoveredSlot();
		if (hoveredSlotWidget != null) {
			hoveredSlotWidget.onStopHovering();
		}

		this.minecraft.player.closeContainer();
		super.onClose();
	}
}
