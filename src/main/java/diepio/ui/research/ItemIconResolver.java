package diepio.ui.research;

import diepio.research.ResearchRequirement;
import mindustry.Vars;
import mindustry.ctype.ContentType;
import mindustry.type.Item;

public final class ItemIconResolver {
    private static final String CUSTOM_PREFIX = "dp-";
    private static final String[] CUSTOM_PREFIXES = {"dp-", "ability-"};

    private ItemIconResolver() {}

    public static String region(String itemId) {
        if (itemId == null || itemId.isBlank() || Vars.content == null) return null;

        Item vanilla = vanillaItem(itemId);
        if (vanilla != null) return vanillaRegion(vanilla);

        Item custom = customItem(itemId);
        if (custom != null) return customRegion(custom);

        return null;
    }

    public static String displayName(String itemId) {
        return ResearchRequirement.itemDisplayName(itemId);
    }

    private static Item vanillaItem(String itemId) {
        if (itemId.startsWith(CUSTOM_PREFIX)) return null;
        Item item = Vars.content.getByName(ContentType.item, itemId);
        return item != null && !isCustom(item) ? item : null;
    }

    private static Item customItem(String itemId) {
        Item direct = Vars.content.getByName(ContentType.item, itemId);
        if (isCustom(direct)) return direct;

        String prefixed = itemId.startsWith(CUSTOM_PREFIX) ? itemId : CUSTOM_PREFIX + itemId;
        Item item = Vars.content.getByName(ContentType.item, prefixed);
        return isCustom(item) ? item : null;
    }

    private static boolean isCustom(Item item) {
        if (item == null || item.name == null) return false;
        if (item.isModded()) return true;
        for (String prefix : CUSTOM_PREFIXES) {
            if (item.name.startsWith(prefix)) return true;
        }
        return false;
    }

    private static String vanillaRegion(Item item) {
        return "item-" + item.name + "-ui";
    }

    private static String customRegion(Item item) {
        if (item.fullOverride != null && !item.fullOverride.isBlank()) return item.fullOverride;
        return item.name;
    }
}
