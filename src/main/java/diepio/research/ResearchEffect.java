package diepio.research;

import diepio.entity.Tank;
import mindustry.gen.Player;

@FunctionalInterface
public interface ResearchEffect {

    void apply(Player player, Tank tank);

    default void update(Player player, Tank tank) { }
}
