package com.hbm.main;

import com.hbm.items.tools.ConveyorWandItem;
import com.hbm.items.tools.FertilizerItem;
import com.hbm.items.tools.SettingsToolItem;
import com.hbm.blockentity.bomb.LaunchPadBaseBlockEntity;
import com.hbm.blockentity.machine.MachineRadarBlockEntity;
import com.hbm.blocks.NtmBlocks;
import com.hbm.blockentity.NtmBlockEntityTypes;
import com.hbm.blockentity.ProxyComboBlockEntity;
import com.hbm.commands.ChunkRadCommand;
import com.hbm.commands.LivingPropsCommand;
import com.hbm.commands.PollutionCommand;
import com.hbm.commands.SatellitesCommand;
import com.hbm.config.FalloutConfigJSON;
import com.hbm.entity.NtmEntityTypes;
import com.hbm.entity.mob.CreeperNuclear;
import com.hbm.entity.mob.Duck;
import com.hbm.handler.EntityEffectHandler;
import com.hbm.handler.HTTPHandler;
import com.hbm.handler.HazmatRegistry;
import com.hbm.hazard.HazardRegistry;
import com.hbm.hazard.HazardSystem;
import com.hbm.inventory.FluidContainerRegistry;
import com.hbm.inventory.NtmMenuTypes;
import com.hbm.inventory.fluid.Fluids;
import com.hbm.inventory.recipes.GasCentrifugeRecipes;
import com.hbm.inventory.recipes.loader.SerializableRecipe;
import com.hbm.inventory.screens.*;
import com.hbm.items.IEquipReceiver;
import com.hbm.items.NtmItems;
import com.hbm.items.weapon.sedna.GunBaseNTItem;
import com.hbm.saveddata.satellite.XSatelliteRegistry;
import com.hbm.util.ArmorUtil;
import com.hbm.util.DamageResistanceHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.OptionalDispenseItemBehavior;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.AdventureModePredicate;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.Container;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.registries.DeferredHolder;
import javax.annotation.Nullable;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent.BreakEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

@EventBusSubscriber(modid = NuclearTechMod.MODID)
public class CommonEvents {

    @SubscribeEvent
    public static void commonSetup(FMLCommonSetupEvent event) {

        event.enqueueWork(() -> {
            // to make sure that foreign registered fluids are accounted for,
            // even when the reload listener is registered too late due to load order
            // IMPORTANT: fluids have to load before recipes. weird shit happens if not.
            Fluids.reloadFluids();
            FluidContainerRegistry.register();

            //the good stuff
            SerializableRecipe.registerAllHandlers();
            SerializableRecipe.initialize();
            // Hardcoded gas centrifuge table: needs the reloaded fluids and the registered items.
            GasCentrifugeRecipes.register();

            HTTPHandler.loadStats();
            FalloutConfigJSON.initialize();
            DamageResistanceHandler.init();
            HazardRegistry.registerItems();
            HazmatRegistry.registerHazmats();
            ArmorUtil.register();
            XSatelliteRegistry.register();
            LaunchPadBaseBlockEntity.registerLaunchables();

            MachineRadarBlockEntity.registerEntityClasses();
            MachineRadarBlockEntity.registerConverters();

            // Original DispenserBehaviorHandler.java:54-74: fertilizes in front of the dispenser, the failure click when nothing grew
            DispenserBlock.registerBehavior(NtmItems.POWDER_FERTILIZER, new OptionalDispenseItemBehavior() {
                @Override
                protected ItemStack execute(BlockSource source, ItemStack stack) {
                    BlockPos pos = source.pos().relative(source.state().getValue(DispenserBlock.FACING));
                    this.setSuccess(FertilizerItem.useFertilizer(stack, source.level(), pos));
                    return stack;
                }
            });
        });
    }

    @SubscribeEvent
    public static void onLeftClickBlock(PlayerInteractEvent.LeftClickBlock event) {
        ItemStack itemInHand = event.getEntity().getItemInHand(InteractionHand.MAIN_HAND);
        if(itemInHand.getItem() instanceof GunBaseNTItem) event.setCanceled(true);
    }

    /**
     * NeoForge skips Item.onItemUseFirst for a player who may not build (IItemStackExtension.onItemUseFirst), so in adventure mode the
     * settings tool would fall through to the machine's own right-click and open its screen. The original tool always acts before the
     * block (ItemSettingsTool.onItemUseFirst:81-122): it gets the click here in exactly that case; copying needs no build permission,
     * pasting keeps its own check.
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        ItemStack stack = event.getItemStack();
        if(!(stack.getItem() instanceof SettingsToolItem tool) || player.isSpectator() || player.getAbilities().mayBuild || event.getUseItem().isFalse()) return;

        AdventureModePredicate canPlaceOn = stack.get(DataComponents.CAN_PLACE_ON);
        if(canPlaceOn != null && canPlaceOn.test(new BlockInWorld(event.getLevel(), event.getPos(), false))) return;

        InteractionResult result = tool.onItemUseFirst(stack, new UseOnContext(player, event.getHand(), event.getHitVec()));
        if(result != InteractionResult.PASS) {
            event.setCanceled(true);
            event.setCancellationResult(result);
        }
    }

    @SubscribeEvent
    public static void onEntityAttributeCreation(EntityAttributeCreationEvent event) {
        event.put(NtmEntityTypes.DUCK.get(), Duck.createAttributes().build());
        event.put(NtmEntityTypes.CREEPER_NUCLEAR.get(), CreeperNuclear.createAttributes().build());
    }

    /**
     * Every NEO block entity type offers the item handler capability (GOAL31 decision 2), so other mods' pipes and vanilla hoppers
     * reach NEO machines through it, with each machine's own face rules: a WorldlyContainer is wrapped in SidedInvWrapper (inserting
     * still asks canPlaceItemThroughFace and canPlaceItem), a plain Container in InvWrapper. Queries without a side get nothing,
     * because SidedInvWrapper would then expose every slot by index with no face rule (phantom filter and upgrade slots, machine
     * internals); that is stricter than NeoForge's vanilla containers. A multiblock proxy only answers while its inventory flag is
     * set. Types registered by later batches are covered by the loop.
     */
    @SubscribeEvent
    public static void registerCapabilities(RegisterCapabilitiesEvent event) {
        for(DeferredHolder<BlockEntityType<?>, ? extends BlockEntityType<?>> type : NtmBlockEntityTypes.BLOCK_ENTITY_TYPES.getEntries()) {
            event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, type.get(), CommonEvents::itemHandlerOf);
        }

        // The multiblock proxy type has no valid blocks (each multiblock creates its proxies itself), so registering the type reaches
        // no block; its ports are registered on every block that has a block entity and answer only for a proxy.
        Block[] entityBlocks = NtmBlocks.BLOCKS.getEntries().stream().map(DeferredHolder::get).filter(block -> block instanceof EntityBlock).toArray(Block[]::new);
        event.registerBlock(Capabilities.ItemHandler.BLOCK, (level, pos, state, be, side) -> be instanceof ProxyComboBlockEntity ? itemHandlerOf(be, side) : null, entityBlocks);
    }

    @Nullable
    public static IItemHandler itemHandlerOf(BlockEntity be, @Nullable Direction side) {
        if(side == null) return null;
        if(be instanceof ProxyComboBlockEntity proxy && !proxy.hasInventory()) return null;
        if(be instanceof WorldlyContainer sided) return new SidedInvWrapper(sided, side);
        if(be instanceof Container container) return new InvWrapper(container);
        return null;
    }

    @SubscribeEvent
    public static void onLivingTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();

        // Material hazards of held and worn stacks are applied on the server only, once per stack per tick, as in the original
        // ModEventHandler: a player through updatePlayerInventory (:1023), any other living entity through updateLivingInventory
        // (:572-576). A Player is also a LivingEntity; letting it reach updateLivingInventory as well applied its selected hotbar
        // item, offhand and armor twice.
        if (entity instanceof Player player) {
            if (!player.level().isClientSide) HazardSystem.updatePlayerInventory(player);
        }
        // Dropped-item hazards (water reaction, burning explosive) discard the item and explode, so they are server-side only as in the
        // original ModEventHandler.worldTick (:624). The original's ITEM_HAZARD_DROP_TICKRATE throttle is not carried over: the two
        // item types that act are stateless checks, and NEO has no such config key.
        if (entity instanceof ItemEntity itemEntity) {
            if (!itemEntity.level().isClientSide) HazardSystem.updateDroppedItem(itemEntity);
        }
        if (entity instanceof LivingEntity livingEntity) {
            if (!(livingEntity instanceof Player) && !livingEntity.level().isClientSide) HazardSystem.updateLivingInventory(livingEntity);
            EntityEffectHandler.tick(livingEntity);
        }
    }

    @SubscribeEvent
    public static void onEquipmentChange(LivingEquipmentChangeEvent event) {
        if(event.getSlot() != EquipmentSlot.MAINHAND) return;

        if(!(event.getEntity() instanceof ServerPlayer player)) return;

        ItemStack from = event.getFrom();
        ItemStack to = event.getTo();

        if(to.isEmpty()) return;
        if(!from.isEmpty() && from.getItem() == to.getItem()) return;

        if(to.getItem() instanceof IEquipReceiver receiver) {
            receiver.onEquip(player, to);
        }
    }

    /** Last, so a listener that cancels the break also keeps the rest of the conveyor line. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBlockBreakConveyorLine(BreakEvent event) {
        ConveyorWandItem.onBlockBreak(event);
    }

    @SubscribeEvent
    public static void onBlockBreak(BreakEvent event) {
        BlockPos pos = event.getPos();
        Level level = (Level) event.getLevel();

        if (!level.isClientSide) {
            if (event.getState() == Blocks.COAL_ORE.defaultBlockState() || event.getState() == Blocks.DEEPSLATE_COAL_ORE.defaultBlockState() || event.getState() == Blocks.COAL_BLOCK.defaultBlockState()) {
                for (Direction dir : Direction.values()) {
                    BlockPos offsetPos = pos.relative(dir);

                    if (level.random.nextInt(2) == 0 && level.getBlockState(offsetPos).isAir()) {
                        level.setBlock(offsetPos, NtmBlocks.GAS_COAL.get().defaultBlockState(), 3);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void registerCommands(RegisterCommandsEvent event) {
        LivingPropsCommand.register(event.getDispatcher());
        SatellitesCommand.register(event.getDispatcher());
        ChunkRadCommand.register(event.getDispatcher());
        PollutionCommand.register(event.getDispatcher());
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(NtmMenuTypes.MACHINE_SOLDERING_STATION.get(), MachineSolderingStationScreen::new);
        event.register(NtmMenuTypes.MACHINE_ARC_WELDER.get(), MachineArcWelderScreen::new);
        event.register(NtmMenuTypes.MACHINE_ARC_FURNACE.get(), MachineArcFurnaceScreen::new);
        event.register(NtmMenuTypes.MACHINE_SHREDDER.get(), MachineShredderScreen::new);
        event.register(NtmMenuTypes.MACHINE_ELECTRIC_FURNACE.get(), MachineElectricFurnaceScreen::new);
        event.register(NtmMenuTypes.MACHINE_OIL_WELL.get(), MachineOilWellScreen::new);
        event.register(NtmMenuTypes.MACHINE_REFINERY.get(), MachineRefineryScreen::new);
        event.register(NtmMenuTypes.MACHINE_VACUUM_DISTILL.get(), com.hbm.inventory.screens.MachineVacuumDistillScreen::new);
        event.register(NtmMenuTypes.MACHINE_ROTARY_FURNACE.get(), com.hbm.inventory.screens.MachineRotaryFurnaceScreen::new);
        event.register(NtmMenuTypes.FURNACE_COMBINATION.get(), MachineFurnaceCombinationScreen::new);
        event.register(NtmMenuTypes.MACHINE_CRUCIBLE.get(), MachineCrucibleScreen::new);
        event.register(NtmMenuTypes.MACHINE_BLAST_FURNACE.get(), MachineBlastFurnaceScreen::new);
        event.register(NtmMenuTypes.MACHINE_WOOD_BURNER.get(), MachineWoodBurnerScreen::new);
        event.register(NtmMenuTypes.MACHINE_CENTRIFUGE.get(), MachineCentrifugeScreen::new);
        event.register(NtmMenuTypes.MACHINE_CHEMICAL_PLANT.get(), MachineChemicalPlantScreen::new);
        event.register(NtmMenuTypes.SAT_LINKER.get(), MachineSatLinkerScreen::new);
        event.register(NtmMenuTypes.BARREL.get(), BarrelScreen::new);
        event.register(NtmMenuTypes.CRATE.get(), CrateScreen::new);
        event.register(NtmMenuTypes.ANVIL.get(), AnvilMenuScreen::new);
        event.register(NtmMenuTypes.HEATER_FIREBOX.get(), HeaterFireboxScreen::new);
        event.register(NtmMenuTypes.HEATER_OVEN.get(), HeaterOvenScreen::new);
        event.register(NtmMenuTypes.HEATER_OILBURNER.get(), HeaterOilburnerScreen::new);
        event.register(NtmMenuTypes.HEATER_HEATEX.get(), HeaterHeatexScreen::new);

        event.register(NtmMenuTypes.FLUID_TANK.get(), MachineFluidTankScreen::new);

        event.register(NtmMenuTypes.ASSEMBLY_MACHINE.get(), MachineAssemblyMachineScreen::new);
        event.register(NtmMenuTypes.PRESS.get(), MachinePressScreen::new);

        event.register(NtmMenuTypes.REACTOR_ZIRNOX.get(), ReactorZirnoxScreen::new);

        event.register(NtmMenuTypes.BATTERY_SOCKET.get(), BatterySocketScreen::new);
        event.register(NtmMenuTypes.BATTERY_REDD.get(), BatteryREDDScreen::new);

        event.register(NtmMenuTypes.NUKE_GADGET.get(), NukeGadgetScreen::new);
        event.register(NtmMenuTypes.NUKE_LITTLE_BOY.get(), NukeLittleBoyScreen::new);
        event.register(NtmMenuTypes.NUKE_FAT_MAN.get(), NukeFatManScreen::new);
        event.register(NtmMenuTypes.NUKE_IVY_MIKE.get(), NukeIvyMikeScreen::new);
        event.register(NtmMenuTypes.NUKE_TSAR_BOMBA.get(), NukeTsarBombaScreen::new);
        event.register(NtmMenuTypes.NUKE_PROTOTYPE.get(), NukePrototypeScreen::new);
        event.register(NtmMenuTypes.NUKE_FLEIJA.get(), NukeFleijaScreen::new);
        event.register(NtmMenuTypes.NUKE_SOLINIUM.get(), NukeSoliniumScreen::new);
        event.register(NtmMenuTypes.NUKE_N2.get(), NukeN2Screen::new);
        event.register(NtmMenuTypes.NUKE_FSTBMB.get(), NukeFstbmbScreen::new);

        event.register(NtmMenuTypes.LAUNCH_PAD_LARGE.get(), LaunchPadLargeScreen::new);
        event.register(NtmMenuTypes.SOYUZ_LAUNCHER.get(), SoyuzLauncherScreen::new);
    }
}
