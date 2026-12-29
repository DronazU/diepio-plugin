package diepio.research;

import arc.util.Log;
import mindustry.gen.Iconc;
import mindustry.type.Item;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class ResearchNode {
    private static final Set<String> CUSTOM_COST_ITEMS = Set.of(
            "dp-beryl", "dp-agate", "dp-morion", "dp-eidolite", "dp-cryonite"
    );

    public final String id;
    public final String title;
    public final String description;
    public ResearchEffect effect;
    public char icon = Iconc.book;
    public String iconItemId;
    public final List<ResearchRequirement> costs = new ArrayList<>();
    public final List<ResearchRequirement> requirements = new ArrayList<>();
    public final List<ResearchNode> parents = new ArrayList<>();
    public final List<ResearchNode> children = new ArrayList<>();
    public ResearchNode owner;
    public int depth;
    public int row;
    public int span = 1;
    public int index;

    public ResearchNode(String id, String title, String description, ResearchEffect effect) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.effect = effect;
    }

    public ResearchNode icon(char icon) {
        this.icon = icon;
        this.iconItemId = null;
        return this;
    }

    public ResearchNode icon(String itemId) {
        return iconItem(itemId);
    }

    public ResearchNode icon(Item item) {
        return item == null ? this : iconItem(item.name);
    }

    public ResearchNode effect(ResearchEffect effect) {
        this.effect = effect;
        return this;
    }

    public ResearchNode iconItem(String itemId) {
        this.iconItemId = itemId;
        return this;
    }

    public ResearchNode costItem(String itemId, int amount) {
        String normalized = normalizeCostItem(itemId);
        if (normalized == null) {
            Log.err("[Research] Item '@' cannot be used as research cost. Allowed: @.", itemId, CUSTOM_COST_ITEMS);
            return this;
        }
        costs.add(ResearchRequirement.item(normalized, amount));
        return this;
    }

    public ResearchNode costItem(Item item, int amount) {
        if (item == null) return this;
        return costItem(item.name, amount);
    }

    private static String normalizeCostItem(String itemId) {
        if (itemId == null || itemId.isBlank()) return null;
        String normalized = itemId.trim().toLowerCase(Locale.ROOT);
        if (!normalized.startsWith("dp-")) normalized = "dp-" + normalized;
        return CUSTOM_COST_ITEMS.contains(normalized) ? normalized : null;
    }

    public ResearchNode require(ResearchRequirement requirement) {
        if (requirement != null) requirements.add(requirement);
        return this;
    }

    public ResearchNode requireScore(long amount) {
        return require(ResearchRequirement.score(amount));
    }

    public ResearchNode requireKills(long amount) {
        return require(ResearchRequirement.kills(amount));
    }
}
