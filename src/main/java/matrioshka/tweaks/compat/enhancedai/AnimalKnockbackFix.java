package matrioshka.tweaks.compat.enhancedai;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.Entity;

/**
 * Enhanced AI 3.3.7.5's Animal scared attack feature adds a permanent "Animal knockback" modifier to an
 * animal's attack knockback every time the animal joins a level (every chunk load, every dimension
 * change), each with a new random UUID, and never removes the one before. They are saved, so they pile
 * up by the hundred, multiply the animal's knockback and make loading it slow (see AttributeTrim).
 *
 * <p>This runs at the start of Enhanced AI's own join handler and removes the copies already there, so
 * Enhanced AI's add leaves exactly one. Other attack knockback modifiers are left alone.
 */
public final class AnimalKnockbackFix {
    public static final String MODIFIER_NAME = "Animal knockback";

    private AnimalKnockbackFix() {}

    public static void removeOldCopies(Entity entity) {
        if (!(entity instanceof Animal animal)) {
            return;
        }
        AttributeInstance knockback = animal.getAttribute(Attributes.ATTACK_KNOCKBACK);
        if (knockback == null) {
            return;
        }
        List<AttributeModifier> old = new ArrayList<>();
        for (AttributeModifier modifier : knockback.getModifiers()) {
            if (MODIFIER_NAME.equals(modifier.getName())) {
                old.add(modifier);
            }
        }
        for (AttributeModifier modifier : old) {
            knockback.removePermanentModifier(modifier.getId());
        }
    }
}
