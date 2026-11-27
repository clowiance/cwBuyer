package dev.clowiance.buyer.model.level;

import java.util.List;
import java.util.Optional;

// уровни идут подряд с единицы, нулевой уровень это отсутствие бонуса
public final class LevelCatalog {

    private final List<LevelDef> levels;
    private final String headTexture;

    public LevelCatalog(List<LevelDef> levels, String headTexture) {
        this.levels = List.copyOf(levels);
        this.headTexture = headTexture == null ? "" : headTexture;
    }

    // base64 текстуры головы на кнопке уровня, пусто для обычной головы
    public String headTexture() {
        return headTexture;
    }

    public int max() {
        return levels.size();
    }

    public List<LevelDef> all() {
        return levels;
    }

    public Optional<LevelDef> find(int number) {
        return number >= 1 && number <= levels.size() ? Optional.of(levels.get(number - 1)) : Optional.empty();
    }

    public int bonusPercent(int level) {
        return find(level).map(LevelDef::bonusPercent).orElse(0);
    }

    // прибавка уровня к предыдущему
    public int increment(int number) {
        return bonusPercent(number) - bonusPercent(number - 1);
    }
}
