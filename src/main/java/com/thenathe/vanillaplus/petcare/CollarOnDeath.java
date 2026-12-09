package com.thenathe.vanillaplus.petcare;

import com.thenathe.vanillaplus.config.ServerConfig;

/** What an animal leaves when it dies, from whether it wears a collar, whether it is a pet, and the settings. */
enum CollarOnDeath {
    /** It dies as in vanilla. */
    NOTHING,
    /** It dies as in vanilla and drops the collar it wore as a blank one, so a crafted collar is never lost. */
    BLANK_COLLAR,
    /** It is saved, with everything it carries, and leaves a collar that brings it back. */
    SAVED;

    /**
     * @param wearsCollar whether someone put a collar on it
     * @param isPet       whether it is a tamed animal with an owner ({@link TamedPets#isPet})
     */
    static CollarOnDeath decide(ServerConfig settings, boolean wearsCollar, boolean isPet) {
        if (settings.petCollars && isPet && (wearsCollar || settings.everyPetLeavesCollar)) {
            return SAVED;
        }
        return wearsCollar ? BLANK_COLLAR : NOTHING;
    }
}
