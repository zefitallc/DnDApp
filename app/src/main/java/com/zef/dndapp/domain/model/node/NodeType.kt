package com.zef.dndapp.domain.model.node

enum class NodeType(val displayName: String, val color: Long) {
    START("Старт", 0xFF4CAF50),
    DICE_ROLL("Бросок дайса", 0xFFFF5722),
    CONDITION("Условие", 0xFFFFC107),
    COMPARE("Сравнение", 0xFFFF9800),
    MATH("Математика", 0xFF2196F3),
    VARIABLE_SET("Задать переменную", 0xFF9C27B0),
    VARIABLE_GET("Получить переменную", 0xFF9C27B0),
    TEXT("Текст", 0xFF607D8B),
    OUTPUT("Вывод", 0xFFE91E63),
    INPUT_FIELD("Поле ввода", 0xFF00BCD4),
    RANDOM("Случайное число", 0xFFFF5722),
    LOOP("Повтор", 0xFF00ACC1),
    DELAY("Задержка", 0xFF795548),
    BRANCH("Ветвление", 0xFFFF6F00),
    EVENT("Событие", 0xFFD500F9),
    SHEET_FIELD("Поле листа", 0xFF009688),
    MODIFIER("Модификатор", 0xFF7C4DFF),
    ADVANTAGE("Преимущество/Помеха", 0xFFFFD700),
    DICE_EXPRESSION("Выражение дайсов", 0xFFFF8C00),
    CONCAT("Конкатенация", 0xFF5C6BC0),
    TABLE_LOOKUP("Поиск по таблице", 0xFFAB47BC),
    ABILITY_CHECK("Проверка характеристики", 0xFF43A047),
    BUTTON("Кнопка", 0xFFE91E63),
    SCRIPT("Скрипт", 0xFF00E5FF)
}
