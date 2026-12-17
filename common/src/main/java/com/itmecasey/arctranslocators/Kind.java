package com.itmecasey.arctranslocators;

/** What a plate moves. */
public enum Kind {
    ITEM("item"), FLUID("fluid"), POWER("power");

    public final String id;

    Kind(String id) {
        this.id = id;
    }
}
