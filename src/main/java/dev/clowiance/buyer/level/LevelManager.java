package dev.clowiance.buyer.level;

import dev.clowiance.buyer.economy.Economy;
import dev.clowiance.buyer.model.level.LevelCatalog;
import dev.clowiance.buyer.model.level.LevelDef;
import dev.clowiance.buyer.model.profile.BuyerProfile;
import dev.clowiance.buyer.util.Live;

import lombok.RequiredArgsConstructor;
import org.bukkit.entity.Player;

import java.util.Optional;

// уровни скупщика: открываются по порядку за заработанные очки и монетки
@RequiredArgsConstructor
public final class LevelManager {

    // состояние уровня для игрока
    public enum State {
        // уже получен
        OWNED,
        // следующий и все условия выполнены
        AVAILABLE,
        // следующий, но условий не хватает
        NEXT,
        // сначала нужен предыдущий
        LOCKED
    }

    public enum Status {
        OK, UNKNOWN, NOT_NEXT, NOT_ENOUGH_POINTS, NOT_ENOUGH_COINS
    }

    public record Result(Status status, LevelDef level) {
    }

    private final Live<LevelCatalog> levels;
    private final Live<Economy> economy;

    public LevelCatalog catalog() {
        return levels.get();
    }

    public boolean maxed(BuyerProfile profile) {
        return profile.getLevel() >= levels.get().max();
    }

    // следующий уровень, пусто на максимуме
    public Optional<LevelDef> next(BuyerProfile profile) {
        return levels.get().find(profile.getLevel() + 1);
    }

    public boolean pointsEnough(BuyerProfile profile, LevelDef def) {
        return profile.getPointsEarned() >= def.earnedPoints();
    }

    public boolean coinsEnough(Player player, LevelDef def) {
        return def.coins() <= 0 || economy.get().has(player, def.coins());
    }

    public State state(Player player, BuyerProfile profile, LevelDef def) {
        if (def.number() <= profile.getLevel()) {
            return State.OWNED;
        }
        if (def.number() != profile.getLevel() + 1) {
            return State.LOCKED;
        }
        return pointsEnough(profile, def) && coinsEnough(player, def) ? State.AVAILABLE : State.NEXT;
    }

    public Result buy(Player player, BuyerProfile profile, int number) {
        Optional<LevelDef> found = levels.get().find(number);
        if (found.isEmpty()) {
            return new Result(Status.UNKNOWN, null);
        }
        LevelDef def = found.get();
        // проверка, списание монеток и повышение уровня идут одним блоком под замком профиля
        synchronized (profile) {
            if (def.number() != profile.getLevel() + 1) {
                return new Result(Status.NOT_NEXT, def);
            }
            if (!pointsEnough(profile, def)) {
                return new Result(Status.NOT_ENOUGH_POINTS, def);
            }
            if (def.coins() > 0 && !economy.get().withdraw(player, def.coins())) {
                return new Result(Status.NOT_ENOUGH_COINS, def);
            }
            profile.setLevel(def.number());
            return new Result(Status.OK, def);
        }
    }
}
