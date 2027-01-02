package isensehostility.windowsilldelight.gametest;

import com.mojang.authlib.GameProfile;
import isensehostility.windowsilldelight.PieSlices;
import isensehostility.windowsilldelight.StealPieGoal;
import isensehostility.windowsilldelight.WindowsillBlock;
import isensehostility.windowsilldelight.WindowsillBlockEntity;
import isensehostility.windowsilldelight.WindowsillDelight;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestGenerator;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestFunction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Cat;
import net.minecraft.world.entity.animal.Fox;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public class WindowsillTests {
    static final String YARD = "windowsilldelight:yard";
    /** In front of a window in the back wall, one block above the ground. The yard's floor is at y = 1. */
    private static final BlockPos SILL = new BlockPos(6, 3, 2);
    private static final int COOLING_TICKS = 180 * 20;

    /** Annotations would be shorter, but each mod loader reads those differently. */
    @GameTestGenerator
    public static Collection<TestFunction> tests() {
        List<TestFunction> tests = new ArrayList<>();
        add(tests, "defaultBatch", "acceptsEveryFarmersDelightPie", 100, WindowsillTests::acceptsEveryFarmersDelightPie);
        add(tests, "defaultBatch", "coolsDownIntoBetterSlices", 100, WindowsillTests::coolsDownIntoBetterSlices);
        add(tests, "defaultBatch", "cooledSlicesLastTwiceAsLong", 100, WindowsillTests::cooledSlicesLastTwiceAsLong);
        add(tests, "defaultBatch", "dropsWhatIsOnIt", 100, WindowsillTests::dropsWhatIsOnIt);
        add(tests, "defaultBatch", "foxSwapsSliceForGift", 800, WindowsillTests::foxSwapsSliceForGift);
        add(tests, "defaultBatch", "foxReachesHigherSill", 800, WindowsillTests::foxReachesHigherSill);
        add(tests, "defaultBatch", "foxLeavesWhatItCarried", 800, WindowsillTests::foxLeavesWhatItCarried);
        add(tests, "defaultBatch", "foxStretchesFromTheCorner", 100, WindowsillTests::foxStretchesFromTheCorner);
        add(tests, "defaultBatch", "foxAlwaysRunsOff", 100, WindowsillTests::foxAlwaysRunsOff);
        add(tests, "defaultBatch", "foxDropsWhatItWasDoing", 100, WindowsillTests::foxDropsWhatItWasDoing);
        add(tests, "defaultBatch", "foxCannotReachThroughGlass", 800, WindowsillTests::foxCannotReachThroughGlass);
        add(tests, "defaultBatch", "foxInCaveBelowIsNotTempted", 800, WindowsillTests::foxInCaveBelowIsNotTempted);
        add(tests, "defaultBatch", "foxOnAWalkIsNotConfused", 100, WindowsillTests::foxOnAWalkIsNotConfused);
        add(tests, "defaultBatch", "tameDogGuardsPie", 800, WindowsillTests::tameDogGuardsPie);
        add(tests, "defaultBatch", "standingPlayerGuardsPie", 800, WindowsillTests::standingPlayerGuardsPie);
        add(tests, "defaultBatch", "scaredFoxIsNotTempted", 100, WindowsillTests::scaredFoxIsNotTempted);
        add(tests, "defaultBatch", "crouchingPlayerCanWatch", 800, WindowsillTests::crouchingPlayerCanWatch);
        add(tests, "defaultBatch", "cooledPieDoesNotSmell", 800, WindowsillTests::cooledPieDoesNotSmell);
        // Changes a game rule, so it cannot run next to the others.
        add(tests, "mob_griefing_off", "respectsMobGriefing", 800, WindowsillTests::respectsMobGriefing);
        add(tests, "defaultBatch", "foxWaitsAfterARestart", 800, WindowsillTests::foxWaitsAfterARestart);
        add(tests, "defaultBatch", "catNapsOnEmptyWindowsill", 1600, WindowsillTests::catNapsOnEmptyWindowsill);
        add(tests, "defaultBatch", "catNapsOnLowWindowsill", 1600, WindowsillTests::catNapsOnLowWindowsill);
        add(tests, "defaultBatch", "catLeavesPiesAndStrangersAlone", 1000, WindowsillTests::catLeavesPiesAndStrangersAlone);
        add(tests, "defaultBatch", "everyWoodWorks", 100, WindowsillTests::everyWoodWorks);
        add(tests, "defaultBatch", "everyGiftRollGivesSomething", 100, WindowsillTests::everyGiftRollGivesSomething);
        add(tests, "defaultBatch", "snowFoxBringsOtherGifts", 100, WindowsillTests::snowFoxBringsOtherGifts);
        add(tests, "defaultBatch", "milestonesAreNoticed", 100, WindowsillTests::milestonesAreNoticed);
        add(tests, "defaultBatch", "playersSeeAnEmptyWindowsill", 100, WindowsillTests::playersSeeAnEmptyWindowsill);
        add(tests, "block_drops_off", "nothingGetsLostWithoutBlockDrops", 100, WindowsillTests::nothingGetsLostWithoutBlockDrops);
        add(tests, "defaultBatch", "flowerPotStandsOnWindowsill", 100, WindowsillTests::flowerPotStandsOnWindowsill);
        add(tests, "defaultBatch", "everyPottedPlantFits", 100, WindowsillTests::everyPottedPlantFits);
        return tests;
    }

    private static void add(List<TestFunction> tests, String batch, String name, int timeout, Consumer<GameTestHelper> test) {
        tests.add(new TestFunction(batch, name, YARD, timeout, 0L, true, test));
    }

    // ---- Pies ----

    private static void acceptsEveryFarmersDelightPie(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        for (Item item : List.of(fd("apple_pie"), fd("chocolate_pie"), fd("sweet_berry_cheesecake"), Items.PUMPKIN_PIE)) {
            Player player = player(helper, new ItemStack(item, 2));
            click(helper, player);
            helper.assertTrue(sill.isSteaming() && sill.slicesLeft() == 4, item + " should be on the sill");
            helper.assertTrue(player.getMainHandItem().getCount() == 1, item + " should be used up");
            helper.assertBlockProperty(SILL, WindowsillBlock.OCCUPIED, true);

            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            player.setShiftKeyDown(true);
            click(helper, player);
            helper.assertTrue(sill.isEmpty() && player.getInventory().countItem(item) == 1, "Should get the warm " + item + " back");
            helper.assertBlockProperty(SILL, WindowsillBlock.OCCUPIED, false);
        }
        Player player = player(helper, new ItemStack(Items.CAKE));
        click(helper, player);
        helper.assertTrue(sill.isEmpty(), "Cake is not a pie");
        helper.succeed();
    }

    private static void coolsDownIntoBetterSlices(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, COOLING_TICKS - 10);
        helper.assertTrue(sill.isSteaming(), "Should still be steaming");
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(sill.isCooled(), "Should be cooled");
            Player player = player(helper, new ItemStack(fd("iron_knife")));
            click(helper, player);
            helper.assertTrue(sill.slicesLeft() == 3, "Knife should cut one slice");
            ItemStack cut = onlyDrop(helper);
            helper.assertTrue(cut.is(fd("apple_pie_slice")) && PieSlices.isCooled(cut), "Should cut a cooled slice, got " + cut);
            helper.assertTrue(ItemStack.isSameItemSameTags(cut, sill.takeSlice()), "Cooled slices should stack");
            helper.succeed();
        });
    }

    private static void cooledSlicesLastTwiceAsLong(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        for (boolean cooled : new boolean[] {false, true}) {
            int expected = cooled ? 1200 : 600;
            putPie(helper, sill, cooled ? COOLING_TICKS : 0);
            if (cooled) {
                restart(helper, sill, tag -> tag.putBoolean("Cooled", true));
            }

            Player fromSill = player(helper, ItemStack.EMPTY);
            fromSill.getFoodData().setFoodLevel(10);
            click(helper, fromSill);
            assertSpeed(helper, fromSill, expected, "eaten off the sill, cooled=" + cooled);
            helper.assertTrue(fromSill.getFoodData().getFoodLevel() == 13, "Should fill 3 hunger");
            helper.assertTrue(sill.slicesLeft() == 3, "Should have eaten one slice");

            Player fromHand = player(helper, sill.takeSlice());
            fromHand.getMainHandItem().finishUsingItem(helper.getLevel(), fromHand);
            assertSpeed(helper, fromHand, expected, "eaten from the hand, cooled=" + cooled);
            sill.takeSlice();
            sill.takeSlice();
            helper.assertTrue(sill.isEmpty(), "Pie should be gone after four slices");
        }
        helper.succeed();
    }

    private static void dropsWhatIsOnIt(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, 0);
        helper.destroyBlock(SILL);
        helper.assertItemEntityCountIs(fd("apple_pie"), SILL, 2, 1);

        sill = placeSill(helper, SILL);
        putPie(helper, sill, 0);
        sill.takeSlice();
        helper.destroyBlock(SILL);
        helper.assertItemEntityCountIs(fd("apple_pie_slice"), SILL, 2, 3);
        helper.succeed();
    }

    private static void nothingGetsLostWithoutBlockDrops(GameTestHelper helper) {
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        rule.set(false, helper.getLevel().getServer());
        try {
            WindowsillBlockEntity sill = placeSill(helper, SILL);
            putPie(helper, sill, 0);
            click(helper, player(helper, new ItemStack(fd("iron_knife"))));
            helper.assertTrue(onlyDrop(helper).is(fd("apple_pie_slice")), "Should drop the slice that was cut");
            helper.killAllEntitiesOfClass(ItemEntity.class);
            sill.gifts().set(0, new ItemStack(Items.EMERALD));
            helper.getLevel().destroyBlock(helper.absolutePos(SILL), true);
            Set<Item> drops = new HashSet<>();
            helper.getEntities(EntityType.ITEM, SILL, 3).forEach(drop -> drops.add(drop.getItem().getItem()));
            helper.assertTrue(drops.equals(Set.of(fd("apple_pie_slice"), Items.EMERALD)), "Should drop the pie and the gift, but not the windowsill, dropped " + drops);
            helper.killAllEntitiesOfClass(ItemEntity.class);
        } finally {
            rule.set(true, helper.getLevel().getServer());
        }
        helper.succeed();
    }

    private static void playersSeeAnEmptyWindowsill(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        WindowsillBlockEntity seen = new WindowsillBlockEntity(sill.getBlockPos(), sill.getBlockState());
        seen.setPie(new ItemStack(fd("apple_pie")));
        sill.setPie(new ItemStack(fd("apple_pie")));
        sill.takeBackPie();
        CompoundTag tag = ((ClientboundBlockEntityDataPacket) sill.getUpdatePacket()).getTag();
        // The game of a player does nothing with an empty one.
        helper.assertTrue(tag != null && !tag.isEmpty(), "Should tell players that nothing is left");
        seen.load(tag);
        helper.assertTrue(seen.isEmpty(), "Players should see that the pie is gone");
        helper.succeed();
    }

    // ---- Flower pots ----

    private static void flowerPotStandsOnWindowsill(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        Player player = player(helper, new ItemStack(Items.FLOWER_POT, 2));
        click(helper, player);
        helper.assertTrue(sill.hasPot() && player.getMainHandItem().getCount() == 1, "The flower pot should be on the sill");
        helper.assertBlockProperty(SILL, WindowsillBlock.OCCUPIED, true);
        helper.assertTrue(sill.potState().is(Blocks.FLOWER_POT), "The flower pot should be empty");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(fd("apple_pie")));
        click(helper, player);
        helper.assertTrue(!sill.hasPie() && player.getMainHandItem().is(fd("apple_pie")), "There should be no room for a pie");
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STONE));
        click(helper, player);
        helper.assertTrue(sill.hasPot() && !sill.hasPlant(), "Stone is not a plant");

        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.POPPY, 2));
        click(helper, player);
        click(helper, player);
        helper.assertTrue(sill.hasPlant() && player.getMainHandItem().getCount() == 1, "One poppy should be in the flower pot");
        restart(helper, sill, tag -> {
        });
        helper.assertTrue(sill.potState().is(Blocks.POTTED_POPPY), "The poppy should still be there after a restart");

        player.getInventory().clearContent();
        click(helper, player);
        helper.assertTrue(!sill.hasPlant() && sill.hasPot() && player.getMainHandItem().is(Items.POPPY), "An empty hand should take the poppy first");
        player.getInventory().clearContent();
        click(helper, player);
        helper.assertTrue(sill.isEmpty() && player.getMainHandItem().is(Items.FLOWER_POT), "An empty hand should then take the flower pot");
        helper.assertBlockProperty(SILL, WindowsillBlock.OCCUPIED, false);

        sill.setPot(new ItemStack(Items.FLOWER_POT));
        sill.setPlant(new ItemStack(Items.CACTUS));
        helper.destroyBlock(SILL);
        helper.assertItemEntityCountIs(Items.FLOWER_POT, SILL, 2, 1);
        helper.assertItemEntityCountIs(Items.CACTUS, SILL, 2, 1);
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    private static void everyPottedPlantFits(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        sill.setPot(new ItemStack(Items.FLOWER_POT));
        int plants = 0;
        for (Block block : BuiltInRegistries.BLOCK) {
            if (!(block instanceof FlowerPotBlock pot) || pot.getContent() == Blocks.AIR || !BuiltInRegistries.BLOCK.getKey(block).getNamespace().equals("minecraft")) {
                continue;
            }
            Player player = player(helper, new ItemStack(pot.getContent()));
            click(helper, player);
            helper.assertTrue(player.getMainHandItem().isEmpty() && sill.potState().is(block), block + " should fit, but the windowsill shows " + sill.potState());
            helper.assertTrue(sill.takePlantOrPot().is(pot.getContent().asItem()), block + " should give its plant back");
            plants++;
        }
        helper.assertTrue(plants > 30, "Should have tried every plant, but only found " + plants);
        helper.succeed();
    }

    // ---- Foxes ----

    private static void foxSwapsSliceForGift(GameTestHelper helper) {
        foxStealsFrom(helper, SILL, fox -> {
        }, gift -> helper.assertTrue(!gift.isEmpty(), "Should leave a gift"));
    }

    private static void foxReachesHigherSill(GameTestHelper helper) {
        foxStealsFrom(helper, SILL.above(), fox -> {
        }, gift -> helper.assertTrue(!gift.isEmpty(), "Should leave a gift"));
    }

    private static void foxLeavesWhatItCarried(GameTestHelper helper) {
        foxStealsFrom(helper, SILL, fox -> fox.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.AMETHYST_SHARD)),
                gift -> helper.assertTrue(gift.is(Items.AMETHYST_SHARD), "Should trade its shard, left " + gift));
    }

    /** Foxes stop walking anywhere in a block, so also where the pie is almost out of reach. */
    private static void foxStretchesFromTheCorner(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, 0);
        Fox fox = spawnFox(helper);
        helper.runAfterDelay(5, () -> {
            Vec3 pie = Vec3.atCenterOf(sill.getBlockPos());
            fox.setPos(pie.x + 1.4, fox.getY(), pie.z + 1.4);
            helper.assertTrue(StealPieGoal.of(fox).tempt(sill), "Should be tempted");
        });
        helper.runAfterDelay(25, () -> {
            helper.assertTrue(sill.slicesLeft() == 3, "Should reach the pie");
            helper.succeed();
        });
    }

    private static void foxDropsWhatItWasDoing(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, 0);
        Fox fox = spawnFox(helper);
        helper.runAfterDelay(5, () -> {
            BlockPos corner = helper.absolutePos(new BlockPos(11, 2, 11));
            helper.assertTrue(fox.getNavigation().moveTo(corner.getX(), corner.getY(), corner.getZ(), 1.0), "Should be able to walk to the corner");
            StealPieGoal goal = StealPieGoal.of(fox);
            helper.assertTrue(goal.tempt(sill), "Should be tempted");
            goal.start();
            goal.tick();
            helper.assertTrue(fox.getNavigation().getPath().getTarget().closerThan(sill.getBlockPos(), 3), "Should walk to the pie, not to the corner");
            helper.succeed();
        });
    }

    /** There are walls around this yard, and a fox does not always find a good spot at first. */
    private static void foxAlwaysRunsOff(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        Fox fox = spawnFox(helper);
        helper.runAfterDelay(5, () -> {
            Vec3 pie = Vec3.atCenterOf(sill.getBlockPos());
            fox.setPos(pie.x + 1.4, fox.getY(), pie.z + 1.4);
            StealPieGoal goal = StealPieGoal.of(fox);
            for (int i = 0; i < 100; i++) {
                putPie(helper, sill, 0);
                helper.assertTrue(goal.tempt(sill), "Should be tempted");
                goal.start();
                goal.tick();
                helper.assertTrue(sill.slicesLeft() == 3, "Should reach the pie");
                helper.assertTrue(goal.canContinueToUse(), "Should run off, but stayed after theft " + i);
                Vec3 end = Vec3.atBottomCenterOf(fox.getNavigation().getPath().getEndNode().asBlockPos());
                helper.assertTrue(end.distanceTo(pie) > 4, "Should run away from the pie after theft " + i);
                goal.stop();
                sill.takeGifts();
                fox.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            }
            helper.succeed();
        });
    }

    private static void foxCannotReachThroughGlass(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        for (Direction direction : Direction.values()) {
            BlockPos side = SILL.relative(direction);
            helper.setBlock(side, Blocks.GLASS);
        }
        putPie(helper, sill, 190);
        spawnFox(helper);
        helper.runAfterDelay(500, () -> {
            helper.assertTrue(sill.slicesLeft() == 4, "Pie behind glass should be safe");
            helper.succeed();
        });
    }

    private static void foxInCaveBelowIsNotTempted(GameTestHelper helper) {
        // Directly on the ground, with the one block high gap under the yard within a fox's reach.
        WindowsillBlockEntity sill = placeSill(helper, SILL.below());
        putPie(helper, sill, 190);
        Fox fox = helper.spawn(EntityType.FOX, new BlockPos(6, 0, 5));
        helper.onEachTick(() -> helper.assertTrue(!StealPieGoal.of(fox).isAfter(sill.getBlockPos()), "Should not be after a pie it cannot reach"));
        helper.runAfterDelay(300, helper::succeed);
    }

    /** The first time leaves the fox with a path and a destination that have nothing to do with each other. */
    private static void foxOnAWalkIsNotConfused(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        for (Direction direction : Direction.values()) {
            helper.setBlock(SILL.relative(direction), Blocks.GLASS);
        }
        helper.setBlock(SILL.south().below(), Blocks.GLASS);
        helper.setBlock(SILL.south().east().below(), Blocks.GLASS);
        helper.setBlock(SILL.south().west().below(), Blocks.GLASS);
        helper.setBlock(SILL.south().east(), Blocks.GLASS);
        helper.setBlock(SILL.south().west(), Blocks.GLASS);
        putPie(helper, sill, 0);
        Fox fox = spawnFox(helper);
        helper.runAfterDelay(5, () -> {
            BlockPos corner = helper.absolutePos(new BlockPos(11, 2, 11));
            helper.assertTrue(fox.getNavigation().moveTo(corner.getX(), corner.getY(), corner.getZ(), 1.0), "Should be able to walk to the corner");
            for (int i = 0; i < 2; i++) {
                helper.assertFalse(StealPieGoal.of(fox).tempt(sill), "Should not be after a pie behind glass");
            }
            helper.succeed();
        });
    }

    private static void tameDogGuardsPie(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        Wolf dog = helper.spawn(EntityType.WOLF, new BlockPos(9, 2, 4));
        dog.setTame(true);
        dog.setOrderedToSit(true);
        putPie(helper, sill, 190);
        spawnFox(helper);
        helper.runAfterDelay(500, () -> {
            helper.assertTrue(sill.slicesLeft() == 4, "Dog should keep foxes away");
            helper.succeed();
        });
    }

    private static void standingPlayerGuardsPie(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        Player player = playerInYard(helper, false);
        putPie(helper, sill, 190);
        spawnFox(helper);
        helper.runAfterDelay(500, () -> {
            player.discard();
            helper.assertTrue(sill.slicesLeft() == 4, "Player should scare foxes off");
            helper.succeed();
        });
    }

    /** Usually it would be running already, but not when it is cornered. */
    private static void scaredFoxIsNotTempted(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, 0);
        StealPieGoal goal = StealPieGoal.of(spawnFox(helper));
        Player player = playerInYard(helper, false);
        helper.runAfterDelay(5, () -> {
            helper.assertFalse(goal.tempt(sill), "Should be scared of a standing player");
            player.setShiftKeyDown(true);
            helper.assertTrue(goal.tempt(sill) && goal.canUse(), "Should not mind a sneaking player");
            player.setShiftKeyDown(false);
            helper.assertFalse(goal.canContinueToUse() || goal.canUse(), "Should give up when the player stands up");
            player.discard();
            helper.succeed();
        });
    }

    private static void crouchingPlayerCanWatch(GameTestHelper helper) {
        Player player = playerInYard(helper, true);
        foxStealsFrom(helper, SILL, fox -> {
        }, gift -> player.discard());
    }

    private static void cooledPieDoesNotSmell(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, COOLING_TICKS - 1);
        spawnFox(helper);
        helper.runAfterDelay(400, () -> {
            helper.assertTrue(sill.isCooled() && sill.slicesLeft() == 4, "Foxes should ignore a cooled pie");
            helper.succeed();
        });
    }

    /** The first gift is from a fox that was here just before. */
    private static void foxWaitsAfterARestart(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, 300);
        sill.gifts().set(0, new ItemStack(Items.EGG));
        restart(helper, sill, tag -> {
        });
        spawnFox(helper);
        helper.runAfterDelay(500, () -> {
            helper.assertTrue(sill.isSteaming() && sill.slicesLeft() == 4, "Foxes should wait half a minute after a theft");
            helper.succeed();
        });
    }

    private static void respectsMobGriefing(GameTestHelper helper) {
        GameRules.BooleanValue rule = helper.getLevel().getGameRules().getRule(GameRules.RULE_MOBGRIEFING);
        rule.set(false, helper.getLevel().getServer());
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, 190);
        spawnFox(helper);
        helper.runAfterDelay(400, () -> {
            rule.set(true, helper.getLevel().getServer());
            helper.assertTrue(sill.slicesLeft() == 4, "Foxes should respect mobGriefing");
            helper.succeed();
        });
    }

    // ---- Cats ----

    private static void catNapsOnEmptyWindowsill(GameTestHelper helper) {
        catNapsOn(helper, SILL);
    }

    private static void catNapsOnLowWindowsill(GameTestHelper helper) {
        catNapsOn(helper, SILL.below());
    }

    private static void catNapsOn(GameTestHelper helper, BlockPos pos) {
        WindowsillBlockEntity sill = placeSill(helper, pos);
        Cat cat = spawnCat(helper);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(cat.isLying() && cat.blockPosition().equals(sill.getBlockPos()), "Cat should nap on the windowsill"))
                .thenExecute(() -> {
                    // Somebody who stands right in front of it, like a player who leans on it.
                    BlockPos front = new BlockPos(pos.getX(), 2, pos.getZ() + 1);
                    helper.spawn(EntityType.ARMOR_STAND, front).setPos(Vec3.atBottomCenterOf(helper.absolutePos(front)).add(0.0, 0.0, -0.3));
                })
                .thenIdle(200)
                .thenExecute(() -> {
                    helper.assertTrue(cat.isLying() && cat.blockPosition().equals(sill.getBlockPos()), "Cat should keep napping");
                    putPie(helper, sill, 0);
                })
                .thenIdle(40)
                .thenExecute(() -> helper.assertTrue(!cat.isLying() && !cat.blockPosition().equals(sill.getBlockPos()), "Cat should make room for a pie"))
                .thenExecute(() -> helper.assertTrue(sill.isSteaming() && sill.slicesLeft() == 4, "Cats do not eat pie"))
                .thenSucceed();
    }

    private static void catLeavesPiesAndStrangersAlone(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        putPie(helper, sill, 0);
        Cat cat = spawnCat(helper);
        helper.onEachTick(() -> helper.assertTrue(!cat.blockPosition().equals(sill.getBlockPos()), "Cat should not sit on a pie"));
        helper.runAfterDelay(450, () -> {
            sill.takeBackPie();
            cat.setTame(false);
        });
        helper.runAfterDelay(900, helper::succeed);
    }

    // ---- Woods ----

    private static void everyWoodWorks(GameTestHelper helper) {
        helper.assertTrue(WindowsillDelight.windowsills().size() == 11, "Should have a windowsill for all 11 woods");
        placeSill(helper, SILL);
        WindowsillDelight.windowsills().forEach((wood, block) -> {
            helper.setBlock(SILL, block.get().defaultBlockState().setValue(WindowsillBlock.FACING, Direction.SOUTH));
            WindowsillBlockEntity sill = (WindowsillBlockEntity) helper.getBlockEntity(SILL);
            click(helper, player(helper, new ItemStack(fd("apple_pie"))));
            helper.assertTrue(sill.isSteaming(), wood + " should hold a pie");
            helper.assertTrue(helper.getBlockState(SILL).is(BlockTags.MINEABLE_WITH_AXE), wood + " should be mined with an axe");
            sill.takeBackPie();

            // GameTestHelper#destroyBlock would not drop the block itself.
            helper.getLevel().destroyBlock(helper.absolutePos(SILL), true);
            ItemStack drop = onlyDrop(helper);
            helper.assertTrue(drop.is(block.get().asItem()) && drop.getCount() == 1, wood + " should drop itself, dropped " + drop);
            helper.killAllEntitiesOfClass(ItemEntity.class);

            ItemStack slab = new ItemStack(vanilla(wood + "_slab"));
            TransientCraftingContainer grid = new TransientCraftingContainer(new CraftingMenu(0, new Inventory(player(helper, ItemStack.EMPTY))), 3, 3,
                    NonNullList.of(ItemStack.EMPTY, slab, slab, slab, ItemStack.EMPTY, new ItemStack(vanilla(wood + "_trapdoor")), ItemStack.EMPTY,
                            ItemStack.EMPTY, ItemStack.EMPTY, ItemStack.EMPTY));
            ItemStack result = helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel())
                    .map(recipe -> recipe.assemble(grid, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
            helper.assertTrue(result.is(block.get().asItem()) && result.getCount() == 2, wood + " recipe gave " + result);
        });
        helper.succeed();
    }

    // ---- Data ----

    private static void everyGiftRollGivesSomething(GameTestHelper helper) {
        rollGifts(helper, spawnFox(helper));
        helper.succeed();
    }

    private static void snowFoxBringsOtherGifts(GameTestHelper helper) {
        Set<Item> fromTheForest = Set.of(Items.SWEET_BERRIES, Items.POPPY, Items.GLOW_BERRIES);
        Set<Item> fromTheSnow = Set.of(Items.SNOWBALL, Items.SALMON, Items.FERN);
        Fox fox = spawnFox(helper);
        Set<Item> gifts = rollGifts(helper, fox);
        helper.assertTrue(gifts.containsAll(fromTheForest) && Collections.disjoint(gifts, fromTheSnow), "A red fox should not bring " + gifts);
        fox.setVariant(Fox.Type.SNOW);
        gifts = rollGifts(helper, fox);
        helper.assertTrue(gifts.containsAll(fromTheSnow) && Collections.disjoint(gifts, fromTheForest), "A snow fox should not bring " + gifts);
        helper.succeed();
    }

    /** Everything this fox brings. There are so many rolls that even an emerald is practically always among them. */
    private static Set<Item> rollGifts(GameTestHelper helper, Fox fox) {
        LootParams params = new LootParams.Builder(helper.getLevel())
                .withParameter(LootContextParams.ORIGIN, fox.position())
                .withParameter(LootContextParams.THIS_ENTITY, fox)
                .create(LootContextParamSets.GIFT);
        Set<Item> found = new HashSet<>();
        for (int i = 0; i < 1000; i++) {
            List<ItemStack> gifts = helper.getLevel().getServer().getLootData().getLootTable(WindowsillDelight.FOX_GIFT).getRandomItems(params);
            helper.assertTrue(gifts.size() == 1 && !gifts.get(0).isEmpty(), "Every roll should give one gift");
            found.add(gifts.get(0).getItem());
        }
        helper.assertTrue(found.contains(Items.EMERALD) && found.size() == 8, "Every fox should bring eight kinds of gifts, but got " + found);
        return found;
    }

    private static void milestonesAreNoticed(GameTestHelper helper) {
        WindowsillBlockEntity sill = placeSill(helper, SILL);
        // GameTestHelper#makeMockServerPlayerInLevel does not work on Forge.
        MinecraftServer server = helper.getLevel().getServer();
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), new GameProfile(UUID.randomUUID(), "test-mock-baker"));
        player.connection = new ServerGamePacketListenerImpl(server, new Connection(PacketFlow.SERVERBOUND), player);

        ItemStack knife = new ItemStack(fd("iron_knife"));
        putPie(helper, sill, 0);
        player.setItemInHand(InteractionHand.MAIN_HAND, knife);
        click(helper, player);
        assertReached(helper, player, "cooled_slice", false);
        restart(helper, sill, tag -> tag.putBoolean("Cooled", true));
        click(helper, player);
        helper.assertTrue(sill.slicesLeft() == 2, "Should have cut two slices");
        assertReached(helper, player, "cooled_slice", true);

        assertReached(helper, player, "gift", false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sill.gifts().set(0, new ItemStack(Items.POPPY));
        click(helper, player);
        assertReached(helper, player, "gift", true);
        assertReached(helper, player, "emerald", false);
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        sill.gifts().set(1, new ItemStack(Items.EMERALD));
        click(helper, player);
        assertReached(helper, player, "emerald", true);
        helper.killAllEntitiesOfClass(ItemEntity.class);
        helper.succeed();
    }

    private static void assertReached(GameTestHelper helper, ServerPlayer player, String name, boolean expected) {
        var advancement = helper.getLevel().getServer().getAdvancements().getAdvancement(WindowsillDelight.id(name));
        helper.assertTrue(advancement != null, "There should be an advancement " + name);
        helper.assertTrue(player.getAdvancements().getOrStartProgress(advancement).isDone() == expected, name + " should " + (expected ? "" : "not ") + "be reached");
    }

    // ---- Helpers ----

    private static void foxStealsFrom(GameTestHelper helper, BlockPos pos, Consumer<Fox> setup, Consumer<ItemStack> checkGift) {
        WindowsillBlockEntity sill = placeSill(helper, pos);
        putPie(helper, sill, 190);
        Fox fox = spawnFox(helper);
        setup.accept(fox);
        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(sill.slicesLeft() == 3, "No slice was stolen"))
                .thenExecute(() -> {
                    helper.assertTrue(fox.getItemBySlot(EquipmentSlot.MAINHAND).is(fd("apple_pie_slice")), "Fox should hold the slice");
                    checkGift.accept(sill.gifts().get(0));
                })
                .thenWaitUntil(() -> helper.assertTrue(fox.distanceToSqr(Vec3.atCenterOf(helper.absolutePos(pos))) > 16, "Fox should run off"))
                .thenExecute(() -> {
                    helper.assertTrue(fox.getItemBySlot(EquipmentSlot.MAINHAND).is(fd("apple_pie_slice")), "Fox should not have eaten yet");
                    Player player = player(helper, ItemStack.EMPTY);
                    helper.getBlockState(pos).use(helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(helper, pos));
                    helper.assertTrue(!sill.hasGifts() && !player.getInventory().isEmpty(), "Player should collect the gift");
                    helper.assertTrue(sill.slicesLeft() == 3, "Collecting should not touch the pie");
                })
                .thenSucceed();
    }

    private static WindowsillBlockEntity placeSill(GameTestHelper helper, BlockPos pos) {
        // A house wall behind the sill, with a window in it.
        for (int x = 3; x <= 9; x++) {
            for (int y = 2; y <= 5; y++) {
                helper.setBlock(new BlockPos(x, y, 1), Blocks.OAK_PLANKS);
            }
        }
        helper.setBlock(pos.north(), Blocks.GLASS);
        helper.setBlock(pos, WindowsillDelight.windowsills().get("oak").get().defaultBlockState().setValue(WindowsillBlock.FACING, Direction.SOUTH));
        return (WindowsillBlockEntity) helper.getBlockEntity(pos);
    }

    /** Puts down an apple pie that has been cooling for a while, by way of save data. */
    private static void putPie(GameTestHelper helper, WindowsillBlockEntity sill, int coolingTicks) {
        sill.setPie(new ItemStack(fd("apple_pie")));
        restart(helper, sill, tag -> tag.putInt("CoolingTicks", coolingTicks));
    }

    /** Saves a windowsill, changes something in its data, and loads it again. */
    private static void restart(GameTestHelper helper, WindowsillBlockEntity sill, Consumer<CompoundTag> change) {
        CompoundTag tag = sill.saveWithoutMetadata();
        change.accept(tag);
        sill.load(tag);
    }

    private static Fox spawnFox(GameTestHelper helper) {
        Fox fox = helper.spawn(EntityType.FOX, new BlockPos(6, 2, 9));
        fox.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
        return fox;
    }

    /** A tame cat only walks around while its owner is near. This owner is not really in the world, so that foxes do not see it. */
    private static Cat spawnCat(GameTestHelper helper) {
        Player owner = player(helper, ItemStack.EMPTY);
        Cat cat = new Cat(EntityType.CAT, helper.getLevel()) {
            @Override
            public LivingEntity getOwner() {
                return owner;
            }
        };
        cat.setTame(true);
        cat.setPersistenceRequired();
        cat.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(6, 2, 6))));
        helper.getLevel().addFreshEntity(cat);
        return cat;
    }

    private static Player player(GameTestHelper helper, ItemStack held) {
        // GameTestHelper#makeMockPlayer is always in creative mode.
        Player player = new Player(helper.getLevel(), BlockPos.ZERO, 0.0F, new GameProfile(UUID.randomUUID(), "test-mock-player")) {
            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean isCreative() {
                return false;
            }
        };
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(SILL.south(2).below())));
        player.setItemInHand(InteractionHand.MAIN_HAND, held);
        return player;
    }

    private static Player playerInYard(GameTestHelper helper, boolean crouching) {
        Player player = player(helper, ItemStack.EMPTY);
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(9, 2, 3))));
        player.setShiftKeyDown(crouching);
        helper.getLevel().addFreshEntity(player);
        return player;
    }

    /** Right-clicks the sill the way the game does. */
    private static void click(GameTestHelper helper, Player player) {
        if (!player.isSecondaryUseActive() || player.getMainHandItem().isEmpty()) {
            helper.getBlockState(SILL).use(helper.getLevel(), player, InteractionHand.MAIN_HAND, hit(helper, SILL));
        }
    }

    private static BlockHitResult hit(GameTestHelper helper, BlockPos pos) {
        BlockPos absolute = helper.absolutePos(pos);
        return new BlockHitResult(Vec3.atCenterOf(absolute), Direction.UP, absolute, false);
    }

    private static ItemStack onlyDrop(GameTestHelper helper) {
        List<ItemEntity> drops = helper.getEntities(EntityType.ITEM, SILL, 3);
        helper.assertTrue(drops.size() == 1, "Expected one dropped item, found " + drops.size());
        return drops.get(0).getItem();
    }

    private static void assertSpeed(GameTestHelper helper, Player player, int ticks, String when) {
        helper.assertTrue(player.hasEffect(MobEffects.MOVEMENT_SPEED), "Should have speed when " + when);
        int actual = player.getEffect(MobEffects.MOVEMENT_SPEED).getDuration();
        helper.assertTrue(actual == ticks, "Speed should last " + ticks + " ticks when " + when + ", was " + actual);
    }

    private static Item vanilla(String name) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation(name));
    }

    private static Item fd(String name) {
        return BuiltInRegistries.ITEM.get(new ResourceLocation("farmersdelight", name));
    }
}
