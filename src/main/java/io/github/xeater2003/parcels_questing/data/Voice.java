package io.github.xeater2003.parcels_questing.data;

import com.google.gson.JsonObject;

/** A quest's or trader's voice settings, kept as written in the file. */
public record Voice(JsonObject json) {
}
