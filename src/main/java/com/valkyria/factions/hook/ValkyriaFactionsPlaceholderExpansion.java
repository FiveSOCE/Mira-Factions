package com.valkyria.factions.hook;

import com.mira.factions.MiraFactionsPlugin;
import com.mira.factions.hook.MiraFactionsPlaceholderExpansion;
import com.mira.factions.service.FactionLandValueService;
import com.mira.factions.service.FactionService;
import org.jetbrains.annotations.NotNull;

/**
 * New Project Valkyria PlaceholderAPI namespace.
 * The inherited resolver ensures both legacy and rebranded placeholders
 * return identical values throughout the staggered migration.
 */
public final class ValkyriaFactionsPlaceholderExpansion extends MiraFactionsPlaceholderExpansion {
    public ValkyriaFactionsPlaceholderExpansion(MiraFactionsPlugin plugin, FactionService service,
                                                FactionLandValueService landValue) {
        super(plugin, service, landValue);
    }

    @Override
    public @NotNull String getIdentifier() {
        return "valkyriafactions";
    }
}
