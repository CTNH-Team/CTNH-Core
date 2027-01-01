package io.github.cpearl0.ctnhcore.data.recipe.mana;

import io.github.cpearl0.ctnhcore.CTNHCore;
import io.github.cpearl0.ctnhcore.data.materials.EnderIOMaterials;

import com.gregtechceu.gtceu.api.data.chemical.ChemicalHelper;
import com.gregtechceu.gtceu.api.data.chemical.material.Material;
import com.gregtechceu.gtceu.api.recipe.ingredient.fluid.FluidIngredient;
import com.gregtechceu.gtceu.common.data.GTMaterials;

import net.minecraft.data.recipes.FinishedRecipe;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;

import com.enderio.api.capability.StoredEntityData;
import com.enderio.base.common.init.EIOItems;
import com.magicbee.ctnhmana.api.recipe.condition.HellForgeCondition;
import com.magicbee.ctnhmana.api.recipe.condition.ZenithCondition;
import com.magicbee.ctnhmana.registry.CMBlocks;
import com.magicbee.ctnhmana.registry.CMItems;
import com.simibubi.create.AllItems;
import io.github.lounode.extrabotany.common.block.ExtraBotanyBlocks;
import vectorwing.farmersdelight.data.builder.CookingPotRecipeBuilder;
import wayoftime.bloodmagic.common.fluid.BloodMagicFluids;

import java.util.function.Consumer;

import static com.gregtechceu.gtceu.api.GTValues.MV;
import static com.gregtechceu.gtceu.api.GTValues.VA;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.block;
import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.ingot;
import static com.magicbee.ctnhmana.registry.CMRecipeTypes.HELL_FORGE_RECIPES;
import static com.magicbee.ctnhmana.registry.CMRecipeTypes.MANA_TRANSFORMER_RECIPES;
import static wayoftime.bloodmagic.common.item.BloodMagicItems.REAGENT_BINDING;
import static wayoftime.bloodmagic.common.item.BloodMagicItems.REAGENT_BLOOD_LIGHT;

public class MiscManaRecipes {

    public static void init(Consumer<FinishedRecipe> provider) {
        registerIngotConversions(provider);

        CookingPotRecipeBuilder.cookingPotRecipe(CMItems.MIRACLE_PRESERVES.get(), 1, 600, 0.35F, Items.GLASS_BOTTLE)
                .addIngredient(CMBlocks.ELVEN_BERRIES.asItem())
                .addIngredient(CMItems.COLLAPSE_BERRIES.get())
                .addIngredient(CMItems.MANA_HONEY_BOTTLE.get())
                .addIngredient(CMItems.ABYSSAL_MANA_HONEY.get())
                .addIngredient(Items.SUGAR)
                .unlockedByAnyIngredient(CMItems.ABYSSAL_MANA_HONEY.get())
                .save(provider, CTNHCore.id("cooking/miracle_preserves"));

        CookingPotRecipeBuilder.cookingPotRecipe(CMItems.COLLAPSE_LAYER_PANCAKE.get(), 1, 600, 0.35F)
                .addIngredient(Items.EGG)
                .addIngredient(AllItems.WHEAT_FLOUR.get())
                .addIngredient(CMItems.SHROUD_CACTUS_FRUIT.get())
                .addIngredient(CMItems.COLLAPSE_BERRIES.get(), 2)
                .addIngredient(CMItems.FADED_ALOE.get())
                .unlockedByAnyIngredient(CMItems.COLLAPSE_BERRIES.get())
                .save(provider, CTNHCore.id("cooking/collapse_layer_pancake"));

        CookingPotRecipeBuilder.cookingPotRecipe(CMItems.IRIDESCENT_CANDY.get(), 4, 200, 0.35F)
                .addIngredient(CMBlocks.IRIDESCENT_CLUSTER.asItem())
                .addIngredient(Items.SUGAR, 2)
                .addIngredient(CMBlocks.CAMOUFLAGE_CACTUS.asItem())
                .unlockedByAnyIngredient(CMBlocks.IRIDESCENT_CLUSTER.asItem())
                .save(provider, CTNHCore.id("cooking/iridescent_candy"));

        var filled = EIOItems.FILLED_SOUL_VIAL.get().getDefaultInstance();
        CompoundTag tag = filled.getOrCreateTag();
        CompoundTag entityTag = new CompoundTag();
        entityTag.put("EntityStorage",
                StoredEntityData.of(ResourceLocation.tryParse("minecraft:wither")).serializeNBT());
        tag.put("BlockEntityTag", entityTag);

        HELL_FORGE_RECIPES.recipeBuilder(CTNHCore.id("wither_soul_vial"))
                .addCondition(new HellForgeCondition(450))// 恶魔意志消耗量
                .inputItems(ChemicalHelper.get(block, GTMaterials.NetherStar))// 下界之星块
                .inputItems(REAGENT_BLOOD_LIGHT)// 血光试剂
                .inputItems(REAGENT_BINDING)// 束缚试剂
                .inputItems(EIOItems.EMPTY_SOUL_VIAL)// 空灵魂瓶
                .inputFluids(FluidIngredient.of(BloodMagicFluids.DOUBT_FLUID.get(), 6666))
                .outputItems(filled)
                .duration(200)
                .EUt(8000)
                .circuitMeta(1)
                .save(provider);
    }

    private static void registerIngotConversions(Consumer<FinishedRecipe> provider) {
        // 电路编号 1–9 按下列顺序选择输出锭。
        Material[] metals = {
                GTMaterials.Gold, GTMaterials.Silver, GTMaterials.Copper, GTMaterials.Iron, GTMaterials.Steel,
                GTMaterials.Cupronickel, EnderIOMaterials.RedstoneAlloy, GTMaterials.Aluminium, GTMaterials.Manganese
        };
        for (int i = 0; i < metals.length; i++) {
            Material output = metals[i];
            for (Material input : metals) {
                if (input == output) continue;
                String id = "convert_" + input.getName() + "_to_" + output.getName();
                MANA_TRANSFORMER_RECIPES.recipeBuilder(CTNHCore.id(id))
                        .addCondition(new ZenithCondition(true, "GT", 1))
                        .notConsumable(ExtraBotanyBlocks.dimensionCatalyst.asItem())
                        .circuitMeta(i + 1)
                        .inputItems(ingot, input, 1)
                        .outputItems(ingot, output, 1)
                        .EUt(VA[MV])
                        .duration(20)
                        .save(provider);
            }
        }
    }
}
