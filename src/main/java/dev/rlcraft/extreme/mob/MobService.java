package dev.rlcraft.extreme.mob;

import org.bukkit.Location;
import org.bukkit.entity.LivingEntity;

import java.util.List;
import java.util.Optional;

/** Public service published by MobModule. */
public interface MobService {

    Optional<LivingEntity> spawn(String mobId, Location location, String tag);

    List<String> mobIds();

    List<String> mobIdsByTier(MobTier tier);

    int activeCount();
}
