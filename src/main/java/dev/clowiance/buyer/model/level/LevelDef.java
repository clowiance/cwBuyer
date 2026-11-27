package dev.clowiance.buyer.model.level;

// один уровень скупщика: бонус к сдаче и условия получения
public record LevelDef(int number, int bonusPercent, long earnedPoints, long coins, String opens) {
}
