package dev.nstut.questweft.mekanism.launch;

import java.util.Map;
import net.minecraftforge.fml.relauncher.IFMLLoadingPlugin;

@IFMLLoadingPlugin.Name("QuestweftMekanismRecipes")
@IFMLLoadingPlugin.MCVersion("1.12.2")
@IFMLLoadingPlugin.SortingIndex(1001)
@IFMLLoadingPlugin.TransformerExclusions("dev.nstut.questweft.mekanism.launch.")
public final class RecipePlugin implements IFMLLoadingPlugin {
    public String[] getASMTransformerClass() { return new String[]{ RecipeTransformer.class.getName() }; }
    public String getModContainerClass() { return null; }
    public String getSetupClass() { return null; }
    public void injectData(Map<String, Object> data) {}
    public String getAccessTransformerClass() { return null; }
}
