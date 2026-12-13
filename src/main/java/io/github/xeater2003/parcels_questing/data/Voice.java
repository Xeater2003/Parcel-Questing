package io.github.xeater2003.parcels_questing.data;

import com.google.gson.JsonObject;

/** Voice settings are only carried along until voice lines are built (plan section 5). */
public record Voice(JsonObject json) {
}
