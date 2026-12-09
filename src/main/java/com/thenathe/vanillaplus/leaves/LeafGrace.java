package com.thenathe.vanillaplus.leaves;

/** Added to every entity: the tick it last passed through leaves under a rider who may. */
public interface LeafGrace {
    int vanillaPlus$lastSteeredTick();

    void vanillaPlus$setLastSteeredTick(int tick);
}
