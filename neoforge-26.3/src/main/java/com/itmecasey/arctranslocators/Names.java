package com.itmecasey.arctranslocators;

import java.util.List;

/** Registry names, kept apart from {@link ModContent} so they can be read before the registries open. */
public final class Names {
    public static final List<String> PLATES = List.of("item_translocator", "fluid_translocator", "power_translocator");
    public static final List<String> ITEMS = List.of("item_translocator", "fluid_translocator", "power_translocator",
            "translocator_linker", "speed_upgrade", "capacity_upgrade", "range_upgrade", "guide_book");

    private Names() {
    }
}
