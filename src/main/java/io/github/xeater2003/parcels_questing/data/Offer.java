package io.github.xeater2003.parcels_questing.data;

import java.util.UUID;

public record Offer(UUID id, ItemSpec item, long price, int levelRequirement, boolean forEveryMember) {
}
