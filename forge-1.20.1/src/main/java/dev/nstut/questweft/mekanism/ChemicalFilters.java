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

    /** Use the same canonical spelling as the picker, without enumerating registries on each debit. */
    static boolean accepts(String required, String text) {
        int slash = text.indexOf('/');
        boolean qualified = slash > 0 && slash < text.indexOf(':');
        String family = qualified ? text.substring(0, slash) : "";
        String raw = qualified ? text.substring(slash + 1) : text;
        ResourceLocation id = ResourceLocation.tryParse(raw);
        if (id == null || !id.toString().equals(raw) || qualified != (matches(id) > 1)) return false;
        if (qualified && !required.isEmpty() && !required.equals(family)) return false;
        String kind = qualified ? family : required;
        return ((kind.isEmpty() || kind.equals("gas")) && present(MekanismAPI.gasRegistry(), id))
                || ((kind.isEmpty() || kind.equals("infusion")) && present(MekanismAPI.infuseTypeRegistry(), id))
                || ((kind.isEmpty() || kind.equals("pigment")) && present(MekanismAPI.pigmentRegistry(), id))
                || ((kind.isEmpty() || kind.equals("slurry")) && present(MekanismAPI.slurryRegistry(), id));
    }

    private static boolean present(net.minecraftforge.registries.IForgeRegistry<? extends Chemical<?>> registry,
                                   ResourceLocation id) {
        if (!registry.containsKey(id)) return false;
        var value = registry.getValue(id);
        return value != null && !value.isEmptyType();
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
