package diepio.research;

import diepio.entity.Tank;
import mindustry.gen.Player;

public abstract class Ability implements ResearchEffect {
    public final String id;
    public final String name;
    public final String description;

    protected Ability(String id, String name, String description) {
        this.id = id;
        this.name = name;
        this.description = description;
    }

    @Override
    public void apply(Player player, Tank tank) {
        if (!tank.researchAbilities.contains(id)) tank.researchAbilities.add(id);
    }

    @Override
    public void update(Player player, Tank tank) { }

    public abstract void use(Player player, Tank tank);
}
