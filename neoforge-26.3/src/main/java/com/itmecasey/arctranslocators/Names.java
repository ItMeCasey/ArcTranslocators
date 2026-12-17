package com.itmecasey.arctranslocators;

import java.util.List;

/** Registry names, kept apart from {@link ModContent} so they can be read before the registries open. */
public final class Names {
    public static final List<String> PLATES = List.of("item_import_translocator", "item_export_translocator",
            "fluid_import_translocator", "fluid_export_translocator", "power_import_translocator", "power_export_translocator");
    public static final List<String> ITEMS = List.of("item_import_translocator", "item_export_translocator",
            "fluid_import_translocator", "fluid_export_translocator", "power_import_translocator", "power_export_translocator",
            "translocator_linker", "speed_upgrade", "capacity_upgrade", "range_upgrade", "guide_book");

    private Names() {
    }
}
