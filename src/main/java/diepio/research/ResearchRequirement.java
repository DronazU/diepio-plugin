package diepio.research;

import diepio.entity.Tank;
import mindustry.Vars;
import mindustry.ctype.ContentType;
import mindustry.type.Item;

import java.util.function.Function;
import java.util.function.Predicate;

public interface ResearchRequirement {

    boolean isMet(Tank tank);

    default void consume(Tank tank) {
    }

    String describe(Tank tank);

    default String itemId() {
        return null;
    }

    default String value(Tank tank) {
        return describe(tank);
    }

    static ResearchRequirement score(long amount) {
        long required = Math.max(0L, amount);
        return new ResearchRequirement() {
            @Override
            public boolean isMet(Tank tank) {
                return tank != null && tank.globalScore >= required;
            }

            @Override
            public String describe(Tank tank) {
                long have = tank == null ? 0L : tank.globalScore;
                return "Total score: " + formatNumber(have) + " / " + formatNumber(required);
            }
        };
    }

    static ResearchRequirement kills(long amount) {
        long required = Math.max(0L, amount);
        return new ResearchRequirement() {
            @Override
            public boolean isMet(Tank tank) {
                return tank != null && tank.kills >= required;
            }

            @Override
            public String describe(Tank tank) {
                long have = tank == null ? 0L : tank.kills;
                return "Total kills: " + formatNumber(have) + " / " + formatNumber(required);
            }
        };
    }

    static ResearchRequirement item(String itemId, int amount) {
        return item(itemId, null, amount);
    }

    static ResearchRequirement item(String itemId, String name, int amount) {
        String requiredId = itemId == null ? "" : itemId;
        String label = name == null || name.isBlank() ? null : name;
        int required = Math.max(1, amount);
        return new ResearchRequirement() {
            @Override
            public boolean isMet(Tank tank) {
                return tank != null && tank.itemCount(requiredId) >= required;
            }

            @Override
            public void consume(Tank tank) {
                if (tank != null) tank.consumeItem(requiredId, required);
            }

            @Override
            public String itemId() {
                return requiredId;
            }

            @Override
            public String value(Tank tank) {
                int have = tank == null ? 0 : tank.itemCount(requiredId);
                return have + " / " + required;
            }

            @Override
            public String describe(Tank tank) {
                String shown = label != null ? label : itemDisplayName(requiredId);
                return shown + ": " + value(tank);
            }
        };
    }

    static String itemDisplayName(String itemId) {
        if (itemId == null || itemId.isBlank()) return "";
        if (Vars.content != null) {
            Item item = Vars.content.getByName(ContentType.item, itemId);
            if (item == null && itemId.startsWith("dp-")) {
                item = Vars.content.getByName(ContentType.item, itemId.substring(3));
            }
            if (item != null) {
                if (item.localizedName != null && !item.localizedName.isBlank()
                        && !item.localizedName.equals(item.name)) {
                    return item.localizedName;
                }
                return prettifyItemName(item.name);
            }
        }
        return prettifyItemName(itemId);
    }

    private static String prettifyItemName(String id) {
        String value = id.startsWith("dp-") ? id.substring(3) : id;
        if (value.isEmpty()) return id;
        String[] parts = value.split("[_\\-]+");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty()) continue;
            if (!result.isEmpty()) result.append(' ');
            result.append(Character.toUpperCase(part.charAt(0)));
            if (part.length() > 1) result.append(part.substring(1));
        }
        return result.isEmpty() ? value : result.toString();
    }

    static ResearchRequirement maxStatLevel(int level) {
        int required = Math.max(0, level);
        return new ResearchRequirement() {
            @Override
            public boolean isMet(Tank tank) {
                return tank != null && tank.maxStatLevel >= required;
            }

            @Override
            public String value(Tank tank) {
                int have = tank == null ? 0 : Math.max(0, tank.maxStatLevel);
                return have + " / " + required;
            }

            @Override
            public String describe(Tank tank) {
                return "Max stat level: " + value(tank);
            }
        };
    }

    static ResearchRequirement custom(Predicate<Tank> check, Function<Tank, String> text) {
        return new ResearchRequirement() {
            @Override
            public boolean isMet(Tank tank) {
                return tank != null && check != null && check.test(tank);
            }

            @Override
            public String describe(Tank tank) {
                String value = text == null ? null : text.apply(tank);
                return value == null ? "" : value;
            }
        };
    }

    private static String formatNumber(long value) {
        if (value >= 1_000_000L) return (value / 1_000_000L) + "M";
        if (value >= 1_000L) return (value / 1_000L) + "k";
        return String.valueOf(value);
    }
}
