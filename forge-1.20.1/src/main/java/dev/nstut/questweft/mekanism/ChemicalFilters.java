package dev.nstut.questweft.mekanism;

import java.util.Collection;
import java.util.TreeSet;
import mekanism.api.MekanismAPI;
import mekanism.api.chemical.Chemical;
import net.minecraft.resources.ResourceLocation;

final class ChemicalFilters {
    private ChemicalFilters() {}

    static int matches(ResourceLocation id) {
        return (MekanismAPI.gasRegistry().containsKey(id) ? 1 : 0)
                + (MekanismAPI.infuseTypeRegistry().containsKey(id) ? 1 : 0)
                + (MekanismAPI.pigmentRegistry().containsKey(id) ? 1 : 0)
                + (MekanismAPI.slurryRegistry().containsKey(id) ? 1 : 0);
    }

    static String name(String family, ResourceLocation id) {
        return matches(id) > 1 ? family + "/" + id : id.toString();
    }

    static Collection<String> choices() {
        var values = new TreeSet<String>();
        add(values, "gas", MekanismAPI.gasRegistry());
        add(values, "infusion", MekanismAPI.infuseTypeRegistry());
        add(values, "pigment", MekanismAPI.pigmentRegistry());
        add(values, "slurry", MekanismAPI.slurryRegistry());
        return values;
    }

    static Collection<String> choices(String family) {
        var values = new TreeSet<String>();
        switch (family) {
            case "gas" -> add(values, family, MekanismAPI.gasRegistry());
            case "pigment" -> add(values, family, MekanismAPI.pigmentRegistry());
            case "slurry" -> add(values, family, MekanismAPI.slurryRegistry());
        }
        return values;
    }

    private static void add(Collection<String> values, String family, Iterable<? extends Chemical<?>> chemicals) {
        for (var chemical : chemicals) {
            if (!chemical.isEmptyType()) values.add(name(family, chemical.getRegistryName()));
        }
    }
}
