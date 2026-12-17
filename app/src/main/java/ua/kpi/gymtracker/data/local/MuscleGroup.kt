package ua.kpi.gymtracker.data.local

enum class MuscleGroup(val title: String, val wgerCategory: Int) {
    CHEST("Груди", 11),
    BACK("Спина", 12),
    LEGS("Ноги", 9),
    SHOULDERS("Плечі", 13),
    ARMS("Руки", 8),
    ABS("Прес", 10),
    CALVES("Литки", 14);

    companion object {
        fun fromName(name: String): MuscleGroup = entries.firstOrNull { it.name == name } ?: CHEST
    }
}
