package dev.nstut.questweft.mekanism;

/** Transient token for one machine step. Null outside the instrumented method. */
public interface EnergyScope {
    Object ACTIVE = new Object();
    Object questweft$token();
    void questweft$token(Object token);
}
