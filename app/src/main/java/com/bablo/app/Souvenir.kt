package com.bablo.app

import androidx.compose.ui.graphics.Color

enum class Souvenir(val icon: String, val title: String, val flavor: String, val price: Double, val tint: Color) {
    BOTTLE("🍶", "Чекушка", "250 мл тумана из хаммама. Можно брать ещё.", 67.0, Color(0xFF75E8FA)),
    DUCK("🦆", "Утка-аудитор", "Смотрит на расходы с осуждением.", 670.0, Color(0xFFFFCE61)),
    BRICK("🧱", "Карманный кирпич", "На случай, если станет слишком легко.", 6_700.0, Color(0xFFFF927E)),
    SOCK("🧦", "Левый носок", "Правый ушёл в другое измерение.", 67_000.0, Color(0xFFB5A4FF)),
    PICKLE("🥒", "Огурец +67", "Даёт +67 к огуречности.", 670_000.0, Color(0xFF86F599)),
    DISC("💿", "Диск с тишиной", "67 минут абсолютных хитов.", 6.7e6, Color(0xFFFF91DF)),
    UFO("🛸", "Тарелка братана", "Пробег скручен на две галактики.", 6.7e8, Color(0xFF67FFDA)),
    MOAI("🗿", "Министерство серьёзности", "Один сотрудник. Без выходных.", 6.7e10, Color(0xFFFFB374)),
}
