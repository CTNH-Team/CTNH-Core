package io.github.cpearl0.ctnhcore.data.tags;

import io.github.cpearl0.ctnhcore.CTNHCore;

import com.gregtechceu.gtceu.common.data.GTItems;
import com.gregtechceu.gtceu.common.data.GTMachines;
import com.gregtechceu.gtceu.data.recipe.CustomTags;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

import appeng.api.features.P2PTunnelAttunement;
import com.tterrag.registrate.providers.RegistrateTagsProvider;
import tech.luckyblock.mcmod.ctnhenergy.registry.CEItems;

import java.util.Arrays;
import java.util.Objects;
import java.util.stream.Stream;

import static com.gregtechceu.gtceu.api.data.tag.TagPrefix.*;

public class ItemTags {

    public static final TagKey<Item> DRUMS = TagKey.create(Registries.ITEM, CTNHCore.id("drums"));

    public static void init(RegistrateTagsProvider<Item> provider) {
        var attunement = P2PTunnelAttunement.getAttunementTag(CEItems.EU_P2P);

        provider.addTag(attunement)
                .addTag(CustomTags.EV_CIRCUITS);

        var drums = provider.addTag(DRUMS);
        Stream.of(GTMachines.WOODEN_DRUM, GTMachines.BRONZE_DRUM, GTMachines.STEEL_DRUM,
                GTMachines.ALUMINIUM_DRUM, GTMachines.STAINLESS_STEEL_DRUM, GTMachines.GOLD_DRUM,
                GTMachines.TITANIUM_DRUM, GTMachines.TUNGSTENSTEEL_DRUM)
                .forEach(drum -> drums.add(ResourceKey.create(Registries.ITEM, drum.getId())));

        // GTCEu 模头
        var appender = provider.addTag(curvingHeadsTag());
        Arrays.stream(GTItems.SHAPE_EXTRUDERS)
                .filter(Objects::nonNull)
                .forEach(mold -> appender.add(mold.getKey()));
    }

    private static TagKey<Item> curvingHeadsTag() {
        return TagKey.create(Registries.ITEM,
                ResourceLocation.fromNamespaceAndPath("vintageimprovements", "curving_heads"));
    }
}
