package com.bablo.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.concurrent.Executors
import java.util.concurrent.Future
import kotlin.random.Random

/**
 * Генераторы бабла. Каждый следующий в 100 раз дороже и в 65 раз доходнее предыдущего,
 * так что окупаемость медленно растёт и каждые три нуля даются примерно за полтора часа игры.
 */
enum class Gen(val emoji: String, val title: String, val flavor: String) {
    GRANNY("👵", "Бабушкин кошелёк", "Бабушка подкидывает на мороженое"),
    SHAWARMA("🌯", "Шаурмичная", "Шаурма с баблом внутри"),
    ATM("🏧", "Банкомат-67", "Выдаёт только купюры по 67"),
    FARM("🌱", "Бабло-ферма", "Бабло растёт на деревьях"),
    MINER("⛏️", "Крипто-майнер", "Майнит БаблоКоин"),
    FACTORY("🏭", "Бабло-завод", "Печатает бабло в три смены"),
    OFFSHORE("🏝️", "Офшор", "Бабло загорает и множится"),
    CENTRAL("🏦", "Центробанк", "Сам решает, сколько бабла нужно"),
    OIL("🛢️", "Бабло-вышка", "Качает жидкое бабло из недр"),
    PORTAL("🌀", "Бабло-портал 67", "Бабло из параллельной вселенной"),
    SPACE("🚀", "Космобанк", "Филиалы на орбите"),
    GALAXY("🪐", "Галактический ЦБ", "Курс бабла к звёздам"),
    TIME("⏳", "Машина времени", "Привозит бабло из будущего"),
    DNA("🧬", "Бабло-ДНК", "Бабло в каждой клетке"),
    MULTIVERSE("🌌", "Мультивселенная", "Бабло во всех вселенных сразу"),
    REACTOR("⚛️", "ULTRA 6-7 Реактор", "Расщепляет 6 и 7 на бабло"),
    EYE("👁️", "Око Бабла", "Видит всё бабло мира"),
    HAMMAM_DIM("♨️", "Хаммам-измерение", "Измерение, где всё — пар и бабло"),
    BOTTLER("🍶", "Чекушечный завод", "Разливает туман по 250 мл"),
    CLOUD("☁️", "Аренда облаков", "Сдаёт тень по минутам"),
    ECHO("📡", "Биржа эха", "Продаёт каждое «ало» дважды"),
    ORBIT("🛸", "Такси до Сатурна", "Счётчик крутится даже в гиперсне"),
    TESSERACT("💠", "Склад 4D", "Сдаёт четвёртое измерение по кубометрам"),
    VOID("🕳️", "Ломбард пустоты", "Принимает всё, включая отсутствие всего");

    val baseCost: Double get() = 15.0 * 100.0.pow(ordinal)
    val baseOut: Double get() = 0.1 * 65.0.pow(ordinal)
}

val GEN_MILESTONES = intArrayOf(25, 50, 100, 200, 300, 400, 500)

/** Разовые улучшения кнопки. У каждого — своя механика, а не просто «+1». */
enum class Perk(
    val emoji: String,
    val title: String,
    val description: String,
    val cost: Double,
    val requires: String? = null,
) {
    SAUSAGE("🌭", "Пальцы-сосиски", "Тык x2", 150.0),
    TITAN("🦾", "Титановый палец", "Тык ещё x2", 5e3, "SAUSAGE"),
    CRIT("⚡", "Критический палец", "5% шанс крита: тык x10", 2e3),
    HOLD("✊", "Турбо-зажим", "Зажатая кнопка тычет вдвое быстрее", 2e4),
    PCT1("💹", "Тык с процентом", "Тык приносит +1% дохода/сек", 5e4),
    SIZE("🟢", "Ультимативный размер", "Кнопка больше, тык x2", 6.7e4),
    COMBO("🔥", "Комбо-мастер", "Комбо +2% за тык (вместо 1%) и прощает паузы", 1e5),
    ECHO("🔁", "Эхо-тык", "10% шанс, что тык отзовётся эхом x3", 3e5),
    LONG_BUL("🫧", "Долгий буль", "Турбо-выбулькиватель работает на 15 сек дольше и пускает больше пузырей", 1e6),
    SHARP("🔪", "Острый крит", "Крит x25 вместо x10", 2e6, "CRIT"),
    MAGNET("🧲", "Магнит мешков", "Золотые мешки чаще и живут дольше", 5e6),
    ACCU("🔋", "Ультра-аккумулятор", "Ультра-бабло включается от удержания вдвое быстрее", 1e7),
    PCT2("💹", "Тык с двумя процентами", "Ещё +2% дохода/сек к тыку", 5e7, "PCT1"),
    GOLD67("👑", "Золотая кнопка 67", "Тык x6.7", 6.7e7, "SIZE"),
    RESONANCE("🫧", "Буль-резонанс", "Каждый пойманный пузырь приносит ещё 3 сек дохода", 1e8, "LONG_BUL"),
    MANIA("🎯", "Крит-мания", "Шанс крита +7%", 5e8, "SHARP"),
    SHAWARMA_CRIT("🌯", "Шаурма-крит", "3% критов выбивают золотой мешок", 5e9, "MANIA"),
    SIXTH_SENSE("6️⃣", "Шестьдесят седьмое чувство", "Режим 67 длится вдвое дольше", 6.7e9),
    PCT3("💹", "Тык с тремя процентами", "Ещё +3% дохода/сек к тыку", 5e10, "PCT2"),
    ROULETTE("🎰", "Бабло-рулетка", "Каждый 67-й тык — случайный приз", 1e12),
    ULTRA_FINGER("💥", "ULTRA 6-7 палец", "Лихорадка ULTRA 6-7 даёт x67 вместо x6.7", 6.7e13, "GOLD67"),
    SLOT_INSURANCE("🛡️", "Бабло-страховка", "Пара в слотах возвращает 80% ставки вместо 67%", 6.7e5),
    MINER_HASH("🧮", "Тройной хэш", "Блоки майнера приносят x3 бабла", 6.7e6),
    CPU_CACHE("💾", "Кэш Бурмалды", "Процессор майнера работает на 67% быстрее", 6.7e8, "MINER_HASH"),
    PI_67("🥧", "Шестьдесят семь в π", "«67» в знаках π даёт x670 вместо x67", 6.7e11);

    val requiresPerk: Perk? get() = requires?.let { valueOf(it) }
}

data class HammamStage(val title: String, val perk: String)

/** Хаммам нельзя купить. Но каждый этап улучшения открывает новую механику. */
val HAMMAM_STAGES = listOf(
    HammamStage("Холодный предбанник", "Открывает жар: каждый тык греет хаммам, жар усиливает тык до x2"),
    HammamStage("Тёплый пар", "Хаммам остывает вдвое медленнее"),
    HammamStage("Берёзовый веник", "При жаре от 67° шанс крита +10%"),
    HammamStage("Мраморный лежак", "Жар усиливает и генераторы"),
    HammamStage("Турецкий массаж", "Золотые мешки появляются вдвое чаще"),
    HammamStage("Золотой таз", "Кипение: при жаре от 90° каждые 10 сек капает 10 сек дохода"),
    HammamStage("Пар 67°", "Перезарядка режима 67 на треть короче"),
    HammamStage("Хрустальный купол", "Максимальный жар 150°"),
    HammamStage("Королевская пена", "Комбо не сгорает 2 сек"),
    HammamStage("Ультра-пар", "Ультра-бабло и ультра супер бабло включаются вдвое быстрее"),
    HammamStage("Хаммам 6-7", "Лихорадка ULTRA 6-7 длится вдвое дольше"),
    HammamStage("Космический хаммам", "Оффлайн-доход 50% вместо 10%"),
    HammamStage("Хаммам вечности", "Жар никогда не падает ниже 67°"),
    HammamStage("Хаммам абсолюта", "Максимальный жар 200°"),
    HammamStage("ULTRA 6-7 ХАММАМ", "Всё бабло x6.7"),
)

enum class Skin(val title: String, val emoji: String, val price: Double, val colors: List<Color>, val bonus: Double) {
    CLASSIC("Классика", "🟢", 0.0, listOf(Color(0xFFB9F6CA), Color(0xFF00E676), Color(0xFF1B5E20)), 1.0),
    GOLD("Золото", "🟡", 1e4, listOf(Color(0xFFFFF9C4), Color(0xFFFFD600), Color(0xFFFF6F00)), 1.02),
    NEON("Неон", "🟣", 1e7, listOf(Color(0xFFF8BBD0), Color(0xFFFF4081), Color(0xFF4A148C)), 1.04),
    ICE("Лёд", "🔵", 1e10, listOf(Color(0xFFE1F5FE), Color(0xFF40C4FF), Color(0xFF01579B)), 1.06),
    LAVA("Лава", "🔴", 1e13, listOf(Color(0xFFFFF3E0), Color(0xFFFF3D00), Color(0xFF3E0000)), 1.08),
    RAINBOW("Радуга", "🌈", 1e16, listOf(Color.White, Color.Magenta, Color.Blue), 1.15),
    HAMMAM("Хаммам", "🧖", 1e22, listOf(Color(0xFFFFFFFF), Color(0xFFFFCC80), Color(0xFF6D4C41)), 1.25),
    ULTRA67("ULTRA 6-7", "6️⃣7️⃣", 6.7e25, listOf(Color(0xFFFFE57F), Color(0xFFAA00FF), Color(0xFF12005E)), 1.67),
}

enum class Achievement(val emoji: String, val title: String, val description: String, val check: (BabloGame) -> Boolean) {
    FIRST("👆", "Первый тык", "Нажать на БАБЛО", { it.totalClicks >= 1 }),
    CLICKS_67("6️⃣", "Шестьдесят семь", "67 тыков", { it.totalClicks >= 67 }),
    CLICKS_6767("7️⃣", "6767", "6 767 тыков", { it.totalClicks >= 6767 }),
    CLICKS_67K("🖐️", "Мозоль", "67 000 тыков", { it.totalClicks >= 67_000 }),
    THOUSAND("💵", "Первая тыща", "Заработать 1 000", { it.totalEarned >= 1e3 }),
    MILLION("💰", "Миллионер", "Заработать 1 млн", { it.totalEarned >= 1e6 }),
    BILLION("🏦", "Миллиардер", "Заработать 1 млрд", { it.totalEarned >= 1e9 }),
    TRILLION("🤑", "Триллионер", "Заработать 1 трлн", { it.totalEarned >= 1e12 }),
    QUINT("🪐", "Квинтиллионер", "Заработать 10¹⁸", { it.totalEarned >= 1e18 }),
    DECILL("🌌", "Почти вывод", "Заработать 10³⁰", { it.totalEarned >= 1e30 }),
    GEN_FIRST("👵", "Бизнесмен", "Купить первый генератор", { it.totalGens() >= 1 }),
    GEN_100("🌯", "Сеть шаурмичных", "100 генераторов одного типа", { g -> Gen.entries.any { g.count(it) >= 100 } }),
    GEN_TOP("⚛️", "Реакторщик", "Купить ULTRA 6-7 Реактор", { it.count(Gen.REACTOR) >= 1 }),
    PERKS_10("🛠️", "Тюнинг кнопки", "10 улучшений кнопки", { it.ownedPerks.size >= 10 }),
    PERKS_ALL("💎", "Ультимативная кнопка", "Все улучшения кнопки", { it.ownedPerks.size >= Perk.entries.size }),
    COMBO_25("🔥", "Горячие пальцы", "Комбо x25", { it.maxCombo >= 25 }),
    COMBO_67("💥", "ULTRA 6-7", "Комбо x67 — включить лихорадку", { it.maxCombo >= 67 }),
    HAMMAM_1("🚫", "Наивный", "Попытаться купить хаммам", { it.hammamAttempts >= 1 }),
    HAMMAM_67("🧱", "Упрямый", "67 раз попытаться купить хаммам", { it.hammamAttempts >= 67 }),
    HAMMAM_UP("🧖", "Пар пошёл", "Улучшить хаммам (не покупая!)", { it.hammamLevel >= 1 }),
    HAMMAM_HOT("🌡️", "Жарко!", "Разогреть хаммам до 100°", { it.temperature >= 100f }),
    HAMMAM_MAX("👑", "Хозяин пара", "Хаммам на максимум", { it.hammamLevel >= HAMMAM_STAGES.size }),
    ULTRA("⚡", "Не отпускай", "Удержать кнопку до ультра-бабло", { it.ultraUses >= 1 }),
    ULTRA_SUPER("🌈", "УЛЬТРА СУПЕР", "Включить ультра супер бабло", { it.ultraSuperUses >= 1 }),
    BUBBLES("🫧", "Ловец пузырей", "Поймать 67 пузырей", { it.bubblesPopped >= 67 }),
    BUBBLE_STREAK("🎯", "Ни одного мимо", "Серия из 25 пузырей подряд", { it.bestBubbleStreak >= 25 }),
    GOLDEN("✨", "Золотая рука", "Поймать золотой мешок", { it.goldenCaught >= 1 }),
    GOLDEN_25("🌟", "Ловец мешков", "Поймать 25 золотых мешков", { it.goldenCaught >= 25 }),
    SKIN("🎨", "Модник", "Купить скин кнопки", { it.ownedSkins.size >= 2 }),
    WITHDRAW("💳", "Вывел!", "Вывести 68 квинтиллиардов", { it.withdrawals >= 1 }),
    ALO("📞", "Ало?", "Ответить на звонок от бабла", { it.callsAnswered >= 1 }),
    ALO_67("☎️", "Колл-центр 67", "Ответить на 67 звонков", { it.callsAnswered >= 67 }),
    DEP("🎰", "Депнул", "Крутануть слоты через DEP API", { it.depSpins >= 1 }),
    DEP_JACKPOT("🤑", "Додеп окупился", "Поймать джекпот в DEP", { it.depJackpots >= 1 }),
    DEP_67("🎰", "Додеп x67", "67 депов через DEP API", { it.depSpins >= 67 }),
    SLOTS_1("🎲", "Крутанул", "Крутануть слоты бабла", { it.slotSpins >= 1 }),
    SLOTS_67("🎰", "Лудоман", "67 спинов в слотах", { it.slotSpins >= 67 }),
    SLOTS_670("🎡", "Слотоман", "670 спинов в слотах", { it.slotSpins >= 670 }),
    SLOTS_SIX_SEVEN("6️⃣", "Шесть-семь на барабанах", "Выбить 6️⃣7️⃣ в слотах", { it.slotSixSevens >= 1 }),
    SLOTS_THREE("🍀", "Три в ряд", "Три одинаковых в слотах", { it.slotThrees >= 1 }),
    SLOTS_CROWN("👑", "Королевский джекпот", "👑👑👑 в слотах", { it.slotCrowns >= 1 }),
    MINER("⛏️", "Майнер", "Запустить процессор БУРМАЛДА-67", { it.cpuLevel >= 1 }),
    BLOCK_1("🧱", "Первый блок", "Намайнить блок бабла", { it.blocksFound >= 1 }),
    BLOCK_67("⛏️", "Шахтёр 67", "Намайнить 67 блоков", { it.blocksFound >= 67 }),
    BLOCK_6767("💎", "Бабло-пул", "Намайнить 6 767 блоков", { it.blocksFound >= 6767 }),
    CPU_5("🖥️", "Разгон", "Частота майнера: уровень 5", { it.cpuLevel >= 5 }),
    CPU_MAX("🔥", "Бурмалда на пределе", "Частота майнера на максимум", { it.cpuLevel >= BabloGame.CPU_MAX_LEVEL }),
    INSTR_1M("🧠", "Миллион инструкций", "Процессор выполнил 1 млн инструкций", { it.cpuCycles >= 1_000_000 }),
    INSTR_1B("🤯", "Миллиард инструкций", "Процессор выполнил 1 млрд инструкций", { it.cpuCycles >= 1_000_000_000 }),
    PI_10("🥧", "Десять знаков", "Вычислить 10 знаков π", { it.piCount >= 10 }),
    PI_67("🥧", "67 знаков π", "Вычислить 67 знаков π", { it.piCount >= 67 }),
    PI_670("🧮", "Пи-фанат", "Вычислить 670 знаков π", { it.piCount >= 670 }),
    PI_6767("📜", "Пи-маньяк", "Вычислить 6 767 знаков π", { it.piCount >= 6767 }),
    PI_SIX_SEVEN("6️⃣", "67 в числе π", "Найти «67» в знаках π", { it.piSixSevens >= 1 }),
    CLICKS_670K("🦴", "Кости пальца", "670 000 тыков", { it.totalClicks >= 670_000 }),
    GOLDEN_67("🌟", "Мешочник 67", "Поймать 67 золотых мешков", { it.goldenCaught >= 67 }),
    BUBBLES_670("🫧", "Пузырный король", "Поймать 670 пузырей", { it.bubblesPopped >= 670 }),
    BUBBLE_STREAK_67("🎯", "Снайпер пузырей", "Серия из 67 пузырей подряд", { it.bestBubbleStreak >= 67 }),
    ULTRA_67("⚡", "Ультра-зажим 67", "67 раз включить ультра-бабло", { it.ultraUses >= 67 }),
    HAMMAM_670("🧱", "Очень упрямый", "670 раз попытаться купить хаммам", { it.hammamAttempts >= 670 }),
    SKINS_ALL("🎨", "Коллекционер", "Купить все скины", { it.ownedSkins.size >= Skin.entries.size }),
    WITHDRAW_6("6️⃣", "Шесть выводов", "Вывести бабло 6 раз", { it.withdrawals >= 6 }),
    WITHDRAW_7("7️⃣", "Семь выводов", "Вывести бабло 7 раз", { it.withdrawals >= 7 }),
    TOKENS_67("🎟️", "67 жетонов", "Накопить 67 жетонов 67", { it.tokens >= 67 }),
    GEN_ALL("🏭", "Империя", "Купить хотя бы по одному генератору каждого типа", { g -> Gen.entries.all { g.count(it) >= 1 } }),
    GEN_670("🌯", "Монополия", "670 генераторов одного типа", { g -> Gen.entries.any { g.count(it) >= 670 } }),
    EARN_67("🔢", "67 нулей", "Заработать за всё время 10⁶⁷ бабла", { it.totalEarned >= 1e67 }),
}

data class GoldenBag(val xFrac: Float, val yFrac: Float, val expiresAt: Long)

/** Что DEP ID вернул в bablo67://oauth. */
data class DepCallback(val code: String?, val state: String?, val error: String?)

/** Входящий звонок от бабла: звенит, пока не ответишь или не сбросится. */
data class PhoneCall(val caller: String, val expiresAt: Long)

private val CALLERS = listOf("Бабло 67", "Бабушка", "Шаурмичная", "Офшор", "Центробанк", "Хаммам", "Неизвестный 6-7")

private val CALL_LINES = listOf(
    "Ало, это бабло. Выходи, я у подъезда 💸",
    "Ало? Тебе звонит банк. У вас слишком много бабла, держите ещё.",
    "Ало, брат, ты где? Тут бабло раздают 🤝",
    "Ало-ало! Шаурма с баблом готова 🌯",
    "Ало, это хаммам. Нас всё ещё нельзя купить. Но вот тебе на пар ♨️",
    "Ало, шестьдесят семь. Повторяю: шестьдесят семь 🤷",
    "Ало, это офшор. Мы тут немного намножили, забери 🏝️",
)

enum class CosmicMode(val title: String, val boost: Int, val durationMs: Long, val cooldownMs: Long) {
    FOUR_D("Ультра 4D", 67, 24_000L, 120_000L),
    GALACTIC("Межгалактический", 167, 16_000L, 240_000L),
}

/** Всё состояние игры. Хаммам купить нельзя — но его можно улучшать. Это философия. */
class BabloGame(context: Context) {
    private val prefs = context.getSharedPreferences("bablo", Context.MODE_PRIVATE)

    init {
        // v3: полный ребаланс экономики — старые сохранения с бешеными числами сбрасываем.
        if (prefs.getInt("version", 0) < SAVE_VERSION) {
            val sound = prefs.getBoolean("sound", true)
            val vibration = prefs.getBoolean("vibration", true)
            prefs.edit().clear()
                .putBoolean("sound", sound)
                .putBoolean("vibration", vibration)
                .putInt("version", SAVE_VERSION)
                .putLong("lastSeen", System.currentTimeMillis())
                .apply()
        }
    }

    private fun loadDouble(key: String) = Double.fromBits(prefs.getLong(key, 0L))

    var money by mutableDoubleStateOf(loadDouble("money"))
        private set
    var totalEarned by mutableDoubleStateOf(loadDouble("earned"))
        private set
    var totalClicks by mutableIntStateOf(prefs.getInt("clicks", 0))
        private set
    var maxCombo by mutableIntStateOf(prefs.getInt("maxCombo", 0))
        private set
    var combo by mutableIntStateOf(0)
        private set
    var hammamAttempts by mutableIntStateOf(prefs.getInt("hammam", 0))
        private set
    var hammamLevel by mutableIntStateOf(prefs.getInt("hammamLevel", 0))
        private set
    var tokens by mutableLongStateOf(prefs.getLong("tokens", 0L))
        private set
    var withdrawals by mutableIntStateOf(prefs.getInt("withdrawals", 0))
        private set
    var goldenCaught by mutableIntStateOf(prefs.getInt("golden", 0))
        private set
    var ultraUses by mutableIntStateOf(prefs.getInt("ultraUses", 0))
        private set
    var ultraSuperUses by mutableIntStateOf(prefs.getInt("ultraSuperUses", 0))
        private set
    var bubblesPopped by mutableIntStateOf(prefs.getInt("bubbles", 0))
        private set
    var bestBubbleStreak by mutableIntStateOf(prefs.getInt("bubbleStreak", 0))
        private set
    var callsAnswered by mutableIntStateOf(prefs.getInt("calls", 0))
        private set
    var depSpins by mutableIntStateOf(prefs.getInt("depSpins", 0))
        private set
    var depJackpots by mutableIntStateOf(prefs.getInt("depJackpots", 0))
        private set
    var slotSpins by mutableIntStateOf(prefs.getInt("slotSpins", 0))
        private set
    var slotSixSevens by mutableIntStateOf(prefs.getInt("slotSixSevens", 0))
        private set
    var slotThrees by mutableIntStateOf(prefs.getInt("slotThrees", 0))
        private set
    var slotCrowns by mutableIntStateOf(prefs.getInt("slotCrowns", 0))
        private set
    var cpuLevel by mutableIntStateOf(prefs.getInt("cpuLevel", 0))
        private set
    var blocksFound by mutableLongStateOf(prefs.getLong("blocks", 0L))
        private set
    var cpuCycles = prefs.getLong("cycles", 0L)
        private set
    var piSixSevens by mutableIntStateOf(prefs.getInt("piSixSevens", 0))
        private set
    var temperature by mutableFloatStateOf(prefs.getFloat("temp", 0f))
        private set

    var soundOn by mutableStateOf(prefs.getBoolean("sound", true))
    var vibrationOn by mutableStateOf(prefs.getBoolean("vibration", true))

    var winterMode by mutableStateOf(prefs.getBoolean("winterMode", false))
        private set
    private val arcadeBests = ArcadeGame.entries.associateWith {
        mutableIntStateOf(prefs.getInt("arcadeBest_${it.name}", 0))
    }
    var burmaldaQuestSolved by mutableIntStateOf(prefs.getInt("burmaldaQuestSolved", 0).coerceIn(0, BURMALDA_QUEST_LENGTH))
        private set
    val burmaldaHacked get() = burmaldaQuestSolved == BURMALDA_QUEST_LENGTH

    internal fun arcadeBest(mode: ArcadeGame) = arcadeBests.getValue(mode).intValue

    internal fun updateArcadeBest(mode: ArcadeGame, score: Int) {
        val best = arcadeBests.getValue(mode)
        if (score > best.intValue) best.intValue = score
    }

    internal fun solveBurmaldaStage(stage: Int, code: String): Boolean {
        if (burmaldaHacked || stage != burmaldaQuestSolved + 1) return false
        val challenge = BurmaldaChallenge.forStage(stage)
        if (arcadeBest(ArcadeGame.JUMP) < challenge.jump || arcadeBest(ArcadeGame.BIRD) < challenge.bird ||
            code.length != 4 || code.any { it.digitToIntOrNull(16) == null } || code.toIntOrNull(16) != challenge.answer
        ) return false
        burmaldaQuestSolved++
        save()
        return true
    }

    fun updateWinterMode(enabled: Boolean) {
        winterMode = enabled
        prefs.edit().putBoolean("winterMode", enabled).apply()
    }

    /** 1, 10 или 0 (= максимум) — сколько генераторов покупать за раз. */
    var buyAmount by mutableIntStateOf(1)

    private val souvenirs = Souvenir.entries.associateWith {
        mutableIntStateOf(prefs.getInt("souvenir_${it.name}", 0).coerceAtLeast(0))
    }
    fun quantity(item: Souvenir) = souvenirs.getValue(item).intValue
    var satellite by mutableStateOf(Souvenir.entries.firstOrNull {
        it.name == prefs.getString("satellite", null) && quantity(it) > 0
    })
        private set

    fun canBuy(item: Souvenir) = money >= item.price &&
        (quantity(item) == 0 || (item == Souvenir.BOTTLE && quantity(item) < Int.MAX_VALUE))

    fun buySouvenir(item: Souvenir): Boolean {
        if (!canBuy(item)) return false
        money -= item.price
        souvenirs.getValue(item).intValue++
        satellite = item
        return true
    }

    fun toggleSatellite(item: Souvenir) {
        if (quantity(item) > 0) satellite = if (satellite == item) null else item
    }

    var skin by mutableStateOf(Skin.entries.firstOrNull { it.name == prefs.getString("skin", null) } ?: Skin.CLASSIC)
    val ownedSkins = mutableStateListOf<Skin>().apply {
        add(Skin.CLASSIC)
        addAll(namesToEntries(prefs.getStringSet("skins", null), Skin.entries).filter { it != Skin.CLASSIC })
    }
    val ownedPerks = mutableStateListOf<Perk>().apply {
        addAll(namesToEntries(prefs.getStringSet("perks", null), Perk.entries))
    }
    val unlocked = mutableStateListOf<Achievement>().apply {
        addAll(namesToEntries(prefs.getStringSet("achievements", null), Achievement.entries))
    }
    /** Только что полученные достижения, UI показывает и убирает их. */
    val pendingAchievements = mutableStateListOf<Achievement>()

    private val gens = Gen.entries.associateWith { mutableIntStateOf(prefs.getInt("gen_${it.name}", 0)) }

    /** Часы игры: обновляются ~10 раз в секунду, от них зависят все таймеры. */
    var clock by mutableLongStateOf(System.currentTimeMillis())
        private set

    private var turboEnd by mutableLongStateOf(prefs.getLong("turboEnd", 0L))
    private var turboReady by mutableLongStateOf(prefs.getLong("turboReady", 0L))
    private var m67End by mutableLongStateOf(prefs.getLong("m67End", 0L))
    private var m67Ready by mutableLongStateOf(prefs.getLong("m67Ready", 0L))
    private var ultraEnd by mutableLongStateOf(prefs.getLong("ultraEnd", 0L))
    private var ultraStart = prefs.getLong("ultraStart", 0L)
    private var ultraReadyAt by mutableLongStateOf(prefs.getLong("ultraReady", 0L))
    private var superEnd by mutableLongStateOf(prefs.getLong("superEnd", 0L))
    private var superUsedThisUltra = prefs.getBoolean("superUsed", false)
    private var cosmicSelection by mutableStateOf(CosmicMode.entries.firstOrNull {
        it.name == prefs.getString("cosmicMode", null)
    })
    private var cosmicEnd by mutableLongStateOf(prefs.getLong("cosmicEnd", 0L))
    private val cosmicCooldowns = CosmicMode.entries.associateWith {
        mutableLongStateOf(prefs.getLong("cosmicReady_${it.name}", 0L))
    }
    private var feverEnd by mutableLongStateOf(0L)
    private var frenzyEnd by mutableLongStateOf(0L)

    var golden by mutableStateOf<GoldenBag?>(null)
        private set
    private var nextGoldenAt = System.currentTimeMillis() + 45_000

    var call by mutableStateOf<PhoneCall?>(null)
        private set
    private var nextCallAt = System.currentTimeMillis() + 90_000

    private val depCredentialStore = DepCredentialStore(prefs)
    private val depCredentialLoad = Mutex()
    var depCredentialsReady by mutableStateOf(false)
        private set

    /** Bearer-токен DEP: OAuth access-токен или API-ключ. */
    var depKey by mutableStateOf("")
        private set
    /** Пусто — вход по API-ключу, иначе OAuth и токен можно обновить. */
    var depRefresh by mutableStateOf("")
        private set
    var depExpiresAt = 0L
        private set
    /** state последнего OAuth-запроса; хранится, потому что пока юзер в браузере, процесс могут убить. */
    var depOAuthState = prefs.getString("depOAuthState", "") ?: ""
    var depCallback by mutableStateOf<DepCallback?>(null)

    suspend fun prepareDepCredentials() = depCredentialLoad.withLock {
        if (depCredentialsReady) return@withLock
        val credentials = withContext(Dispatchers.IO) { depCredentialStore.load() }
        depKey = credentials.access
        depRefresh = credentials.refresh
        depExpiresAt = credentials.expiresAt
        depCredentialsReady = true
    }

    fun setDepTokens(t: DepApi.Tokens) {
        updateDepCredentials(t.access, t.refresh, System.currentTimeMillis() + t.expiresInSec * 1000)
    }

    fun setDepApiKey(key: String) = updateDepCredentials(key, "", 0L)

    fun depLogout() = updateDepCredentials("", "", 0L)

    private fun updateDepCredentials(access: String, refresh: String, expiresAt: Long) {
        depCredentialStore.save(DepCredentials(access, refresh, expiresAt))
        depKey = access
        depRefresh = refresh
        depExpiresAt = expiresAt
    }

    /** Сколько накапало, пока игрок отсутствовал; UI показывает и обнуляет. */
    var offlineGain by mutableStateOf<Double?>(null)

    private var lastClickMs = 0L
    private var autoAcc = 0.0
    private var turboAcc = 0.0
    private var boilAcc = 0.0
    private var achievementAcc = 0.0

    init {
        val away = (System.currentTimeMillis() - prefs.getLong("lastSeen", System.currentTimeMillis())).coerceIn(0, 8 * 3_600_000L)
        if (away > 60_000) {
            val gain = genPerSecondBase() * baseMultiplier() * offlineRate * away / 1000.0
            if (gain >= 1) {
                earn(gain)
                offlineGain = gain
            }
        }
    }

    // ---------- Генераторы ----------

    fun count(g: Gen): Int = gens.getValue(g).intValue

    fun totalGens(): Int = gens.values.sumOf { it.intValue }

    fun genMilestoneMult(g: Gen): Double = 2.0.pow(GEN_MILESTONES.count { count(g) >= it })

    fun nextMilestone(g: Gen): Int? = GEN_MILESTONES.firstOrNull { count(g) < it }

    /** Генератор виден, если куплен предыдущий (первый виден всегда). */
    fun genVisible(g: Gen) = g.ordinal == 0 || count(Gen.entries[g.ordinal - 1]) > 0 || count(g) > 0

    private fun costOf(g: Gen, n: Int): Double {
        val first = g.baseCost * GEN_GROWTH.pow(count(g))
        return first * (GEN_GROWTH.pow(n) - 1) / (GEN_GROWTH - 1)
    }

    fun buyCount(g: Gen): Int = if (buyAmount > 0) buyAmount else {
        val first = g.baseCost * GEN_GROWTH.pow(count(g))
        floor(ln(money * (GEN_GROWTH - 1) / first + 1) / ln(GEN_GROWTH)).toInt().coerceAtLeast(1)
    }

    fun genCost(g: Gen): Double = costOf(g, buyCount(g))

    fun canBuyGen(g: Gen) = money >= genCost(g)

    fun buyGen(g: Gen): Boolean {
        val n = buyCount(g)
        val c = costOf(g, n)
        if (money < c) return false
        money -= c
        gens.getValue(g).intValue += n
        return true
    }

    /** Доход одного генератора в секунду с учётом всех множителей. */
    fun genEach(g: Gen): Double = g.baseOut * genMilestoneMult(g) * genMultiplier

    private fun genPerSecondBase(): Double = Gen.entries.sumOf { count(it) * it.baseOut * genMilestoneMult(it) }

    // ---------- Улучшения кнопки ----------

    fun has(p: Perk) = p in ownedPerks

    fun perkAvailable(p: Perk) = !has(p) && (p.requiresPerk?.let { has(it) } ?: true)

    fun canBuyPerk(p: Perk) = perkAvailable(p) && money >= p.cost

    fun buyPerk(p: Perk): Boolean {
        if (!canBuyPerk(p)) return false
        money -= p.cost
        ownedPerks += p
        return true
    }

    // ---------- Хаммам ----------

    /** Попытка купить хаммам. Всегда неудачная. */
    fun tryBuyHammam(): String {
        hammamAttempts++
        return HAMMAM_REFUSALS[(hammamAttempts - 1) % HAMMAM_REFUSALS.size]
    }

    fun hammamHas(stage: Int) = hammamLevel >= stage

    val hammamMaxed get() = hammamLevel >= HAMMAM_STAGES.size
    val hammamCost: Double get() = 1e4 * 100.0.pow(hammamLevel)
    fun canUpgradeHammam() = !hammamMaxed && money >= hammamCost

    fun upgradeHammam(): Boolean {
        if (!canUpgradeHammam()) return false
        money -= hammamCost
        hammamLevel++
        if (hammamHas(13)) temperature = temperature.coerceAtLeast(67f)
        return true
    }

    val maxTemperature: Float get() = when {
        hammamHas(14) -> 200f
        hammamHas(8) -> 150f
        else -> 100f
    }

    val tempMult: Double get() = if (hammamHas(1)) 1.0 + temperature / 100.0 else 1.0

    val offlineRate: Double get() = if (hammamHas(12)) 0.5 else 0.1

    // ---------- Скины ----------

    fun skinLockReason(s: Skin): String? = when {
        s == Skin.HAMMAM && hammamLevel < 5 -> "нужен хаммам ур. 5"
        s == Skin.ULTRA67 && withdrawals < 1 -> "нужен 1 вывод"
        else -> null
    }

    fun buySkin(s: Skin): Boolean {
        if (s in ownedSkins || skinLockReason(s) != null || money < s.price) return false
        money -= s.price
        ownedSkins += s
        skin = s
        return true
    }

    // ---------- Режимы с таймерами ----------

    val turbo: Boolean get() = clock < turboEnd
    val turboDurationMs: Long get() = if (has(Perk.LONG_BUL)) 35_000L else 20_000L
    val turboCooldownMs: Long get() = 90_000L
    val turboLeftMs: Long get() = (turboEnd - clock).coerceAtLeast(0)
    val turboReadyInMs: Long get() = (turboReady - clock).coerceAtLeast(0)

    fun activateTurbo(): Boolean {
        val now = System.currentTimeMillis()
        if (now < turboReady) return false
        turboEnd = now + turboDurationMs
        turboReady = turboEnd + turboCooldownMs
        clock = now
        return true
    }

    val mode67: Boolean get() = clock < m67End
    val mode67DurationMs: Long get() = if (has(Perk.SIXTH_SENSE)) 134_000L else 67_000L
    val mode67CooldownMs: Long get() = if (hammamHas(7)) 245_000L else 367_000L
    val mode67LeftMs: Long get() = (m67End - clock).coerceAtLeast(0)
    val mode67ReadyInMs: Long get() = (m67Ready - clock).coerceAtLeast(0)

    fun activate67(): Boolean {
        val now = System.currentTimeMillis()
        if (now < m67Ready) return false
        m67End = now + mode67DurationMs
        m67Ready = m67End + mode67CooldownMs
        clock = now
        return true
    }

    /**
     * Ультра-бабло нельзя включить кнопкой: оно включается само, если долго держать БАБЛО.
     * А если держать и дальше, пока оно работает — включается ультра супер бабло.
     */
    val ultraBablo: Boolean get() = clock < ultraEnd
    val ultraSuper: Boolean get() = clock < superEnd
    val ultraLeftMs: Long get() = (ultraEnd - clock).coerceAtLeast(0)
    val superLeftMs: Long get() = (superEnd - clock).coerceAtLeast(0)
    val ultraReadyInMs: Long get() = (ultraReadyAt - clock).coerceAtLeast(0)

    val cosmicMode: CosmicMode? get() = cosmicSelection.takeIf { clock < cosmicEnd }
    val cosmicLeftMs: Long get() = (cosmicEnd - clock).coerceAtLeast(0L)
    fun cosmicReadyInMs(mode: CosmicMode): Long = (cosmicCooldowns.getValue(mode).longValue - clock).coerceAtLeast(0L)

    fun activateCosmicMode(mode: CosmicMode): Boolean {
        val now = System.currentTimeMillis()
        val nextReady = cosmicCooldowns.getValue(mode)
        if (now < cosmicEnd || now < nextReady.longValue) return false
        cosmicSelection = mode
        cosmicEnd = now + mode.durationMs
        nextReady.longValue = cosmicEnd + mode.cooldownMs
        clock = now
        save()
        return true
    }

    private val holdSpeed: Int get() = (if (has(Perk.ACCU)) 2 else 1) * (if (hammamHas(10)) 2 else 1)
    val ultraHoldMs: Long get() = ULTRA_HOLD / holdSpeed
    val superHoldMs: Long get() = SUPER_HOLD / holdSpeed

    enum class HoldEvent { NONE, ULTRA, SUPER }

    /** Сколько осталось держать: 0..1 для шкалы на кнопке. */
    fun holdProgress(pressStart: Long, pressed: Boolean): Float {
        if (!pressed) return 0f
        val now = System.currentTimeMillis()
        return when {
            ultraBablo && !superUsedThisUltra ->
                (now - maxOf(pressStart, ultraStart)).toFloat() / superHoldMs
            !ultraBablo && now >= ultraReadyAt -> (now - pressStart).toFloat() / ultraHoldMs
            else -> 0f
        }.coerceIn(0f, 1f)
    }

    /** Вызывается каждый кадр, пока кнопка зажата. */
    fun onHold(pressStart: Long): HoldEvent {
        val now = System.currentTimeMillis()
        if (!ultraBablo && now >= ultraReadyAt && now - pressStart >= ultraHoldMs) {
            ultraStart = now
            ultraEnd = now + ULTRA_DURATION
            ultraReadyAt = ultraEnd + ULTRA_COOLDOWN
            superUsedThisUltra = false
            ultraUses++
            clock = now
            return HoldEvent.ULTRA
        }
        if (ultraBablo && !superUsedThisUltra && now - maxOf(pressStart, ultraStart) >= superHoldMs) {
            superUsedThisUltra = true
            superEnd = minOf(now + SUPER_DURATION, ultraEnd + SUPER_DURATION)
            ultraEnd = maxOf(ultraEnd, superEnd)
            ultraReadyAt = ultraEnd + ULTRA_COOLDOWN
            ultraSuperUses++
            clock = now
            return HoldEvent.SUPER
        }
        return HoldEvent.NONE
    }

    // ---------- Пузыри турбо-выбулькивателя ----------

    var bubbleStreak by mutableIntStateOf(0)
        private set

    /** Пойманный пузырь. Золотой — в 5 раз жирнее. */
    fun popBubble(goldenBubble: Boolean): Double {
        bubblesPopped++
        bubbleStreak++
        if (bubbleStreak > bestBubbleStreak) bestBubbleStreak = bubbleStreak
        var gain = perClick * 4 * (1.0 + 0.1 * bubbleStreak.coerceAtMost(30))
        if (has(Perk.RESONANCE)) gain += perSecond * 3
        if (goldenBubble) gain *= 5
        earn(gain)
        return gain
    }

    /** Пузырь улетел — серия сгорает. */
    fun missBubble() {
        bubbleStreak = 0
    }

    /** ULTRA 6-7 лихорадка: включается на каждом комбо, кратном 67. */
    val fever: Boolean get() = clock < feverEnd
    val feverLeftMs: Long get() = (feverEnd - clock).coerceAtLeast(0)
    private val feverMult: Double get() = if (has(Perk.ULTRA_FINGER)) 67.0 else 6.7

    /** Бабло-безумие от золотого мешка. */
    val frenzy: Boolean get() = clock < frenzyEnd

    // ---------- Экономика ----------

    /** Постоянные множители: жетоны, скин, ачивки, хаммам. */
    private fun baseMultiplier(): Double {
        var m = (1.0 + 0.67 * tokens) * skin.bonus * (1.0 + 0.01 * unlocked.size) * 1.5.pow(hammamLevel)
        if (hammamHas(15)) m *= 6.7
        return m
    }

    /** Все множители, включая временные режимы. */
    val multiplier: Double
        get() {
            var m = baseMultiplier()
            if (mode67) m *= 6.7
            m *= cosmicMode?.boost?.toDouble() ?: when {
                ultraSuper -> 25.0
                ultraBablo -> 5.0
                else -> 1.0
            }
            if (fever) m *= feverMult
            if (frenzy) m *= 7.0
            return m
        }

    private val genMultiplier: Double get() = multiplier * (if (hammamHas(4)) tempMult else 1.0)

    val perSecond: Double get() = genPerSecondBase() * genMultiplier

    private val clickBase: Double
        get() {
            var c = 1.0
            if (has(Perk.SAUSAGE)) c *= 2
            if (has(Perk.TITAN)) c *= 2
            if (has(Perk.SIZE)) c *= 2
            if (has(Perk.GOLD67)) c *= 6.7
            return c
        }

    private val clickPct: Double
        get() = (if (has(Perk.PCT1)) 0.01 else 0.0) + (if (has(Perk.PCT2)) 0.02 else 0.0) + (if (has(Perk.PCT3)) 0.03 else 0.0)

    val perClick: Double get() = clickBase * multiplier * tempMult + clickPct * perSecond

    val critChance: Float
        get() = (if (has(Perk.CRIT)) 0.05f else 0f) + (if (has(Perk.MANIA)) 0.07f else 0f) +
            (if (hammamHas(3) && temperature >= 67f) 0.10f else 0f)

    private val critMult: Double get() = if (has(Perk.SHARP)) 25.0 else 10.0

    val comboBonus: Double get() = combo.coerceAtMost(67) * (if (has(Perk.COMBO)) 0.02 else 0.01)

    private val comboWindowMs: Long get() = if (has(Perk.COMBO)) 700L else 450L
    private val comboGraceMs: Long get() = if (hammamHas(9)) 2_000L else 900L

    val holdRate: Double get() = if (has(Perk.HOLD)) 12.0 else 6.0

    val buttonScale: Float get() = if (has(Perk.SIZE)) 1.2f else 1f

    private fun earn(x: Double) {
        money += x
        totalEarned += x
    }

    data class ClickResult(
        val gain: Double,
        val crit: Boolean,
        val combo: Int,
        val fever: Boolean,
        val echo: Boolean,
        val prize: String?,
        val goldenSpawned: Boolean,
    )

    fun click(auto: Boolean = false): ClickResult {
        val now = System.currentTimeMillis()
        var feverStarted = false
        var prize: String? = null
        if (!auto) {
            combo = if (now - lastClickMs < comboWindowMs) (combo + 1).coerceAtMost(6767) else 1
            lastClickMs = now
            totalClicks++
            if (combo > maxCombo) maxCombo = combo
            if (combo % 67 == 0) {
                feverEnd = now + if (hammamHas(11)) FEVER_DURATION * 2 else FEVER_DURATION
                clock = now
                feverStarted = true
            }
            if (hammamHas(1)) temperature = (temperature + 0.7f).coerceAtMost(maxTemperature)
            if (has(Perk.ROULETTE) && totalClicks % 67 == 0) prize = spinRoulette()
        }
        val crit = !auto && Random.nextFloat() < critChance
        val echo = !auto && has(Perk.ECHO) && Random.nextFloat() < 0.1f
        var gain = perClick * (1.0 + comboBonus)
        if (crit) gain *= critMult
        if (echo) gain *= 3.0
        if (auto) gain *= 0.5
        earn(gain)
        var spawned = false
        if (crit && has(Perk.SHAWARMA_CRIT) && golden == null && Random.nextFloat() < 0.03f) {
            spawnGolden(now)
            spawned = true
        }
        return ClickResult(gain, crit, combo, feverStarted, echo, prize, spawned)
    }

    private fun spinRoulette(): String = when (Random.nextInt(3)) {
        0 -> {
            if (golden == null) spawnGolden(System.currentTimeMillis())
            "🎰 Золотой мешок!"
        }
        1 -> {
            combo += 20
            "🎰 Комбо +20!"
        }
        else -> {
            val x = perSecond * 60 + perClick * 67
            earn(x)
            "🎰 +${formatBablo(x)}"
        }
    }

    // ---------- Золотой мешок ----------

    data class GoldenReward(val text: String, val amount: Double)

    fun catchGolden(): GoldenReward? {
        golden ?: return null
        golden = null
        goldenCaught++
        scheduleGolden()
        return if (Random.nextBoolean()) {
            frenzyEnd = System.currentTimeMillis() + 30_000
            GoldenReward("БАБЛО-БЕЗУМИЕ x7 на 30 сек!", 0.0)
        } else {
            val amount = minOf(money * 0.15, (perSecond + perClick * 5) * 900) + 13
            earn(amount)
            GoldenReward("БАБЛО-ФОНТАН +${formatBablo(amount)}", amount)
        }
    }

    private fun spawnGolden(now: Long) {
        val life = if (has(Perk.MAGNET)) 15_000L else 9_000L
        golden = GoldenBag(0.1f + Random.nextFloat() * 0.75f, 0.25f + Random.nextFloat() * 0.5f, now + life)
    }

    private fun scheduleGolden() {
        var delay = 60_000.0 + Random.nextDouble(120_000.0)
        if (has(Perk.MAGNET)) delay /= 1.5
        if (hammamHas(5)) delay /= 2
        nextGoldenAt = System.currentTimeMillis() + delay.toLong()
    }

    // ---------- 📞 Ало ----------

    data class CallReward(val line: String, val amount: Double)

    fun answerCall(): CallReward? {
        call ?: return null
        call = null
        callsAnswered++
        scheduleCall()
        val amount = (perSecond * 120 + perClick * 67) * (if (Random.nextInt(67) == 0) 67 else 1) + 67
        earn(amount)
        return CallReward(CALL_LINES.random(), amount)
    }

    fun declineCall() {
        call = null
        scheduleCall()
    }

    private fun scheduleCall() {
        nextCallAt = System.currentTimeMillis() + 120_000 + Random.nextLong(180_000)
    }

    // ---------- 🎰 DEP ----------

    /** Награда в бабле за спин в DEP: чем жирнее выигрыш относительно ставки, тем больше. */
    fun depReward(result: String, bet: Long, win: Long): Double {
        depSpins++
        if (result == "jackpot") {
            depJackpots++
            frenzyEnd = System.currentTimeMillis() + 30_000
        }
        val ratio = if (bet > 0) win.toDouble() / bet else 0.0
        val amount = (perSecond * 60 + perClick * 10) * (0.5 + ratio) + 6.7
        earn(amount)
        return amount
    }

    // ---------- 🎲 Слоты бабла ----------

    data class SlotResult(val reels: List<String>, val bet: Double, val win: Double, val title: String, val big: Boolean)

    /** Ставка — доля текущего бабла. Матожидание чуть меньше 1: казино всегда в плюсе. */
    fun spinSlots(fraction: Double): SlotResult? {
        val bet = floor(money * fraction)
        if (bet < 1) return null
        money -= bet
        slotSpins++
        val r = List(3) { SLOT_SYMBOLS.random() }
        val three = r[0] == r[1] && r[1] == r[2]
        val sixSeven = (r[0] == "6️⃣" && r[1] == "7️⃣") || (r[1] == "6️⃣" && r[2] == "7️⃣")
        val pair = r[0] == r[1] || r[1] == r[2] || r[0] == r[2]
        val pairBack = if (has(Perk.SLOT_INSURANCE)) 0.8 else 0.67
        val (mult, title) = when {
            three && r[0] == "👑" -> {
                slotCrowns++
                67.0 to "👑 КОРОЛЕВСКИЙ ДЖЕКПОТ x67"
            }
            three -> {
                slotThrees++
                15.0 to "🍀 Три в ряд x15"
            }
            sixSeven -> {
                slotSixSevens++
                6.7 to "6️⃣7️⃣ SIX SEVEN x6.7"
            }
            pair -> pairBack to "Пара: вернули ${(pairBack * 100).toInt()}%"
            else -> 0.0 to "Мимо 💀"
        }
        val win = bet * mult
        money += win
        if (win > bet) totalEarned += win - bet
        return SlotResult(r, bet, win, title, mult >= 6.7)
    }

    // ---------- ⛏️ Майнер бабла БУРМАЛДА-67 ----------

    var cpu by mutableStateOf<BurmaldaCpu?>(null)
        private set
    var cpuReboots by mutableIntStateOf(0)
        private set
    private var cpuAcc = 0.0
    private var nextMiner = 0
    private var pendingBlocks = prefs.getInt("pendingBlocks", 0).coerceAtLeast(0)
    private val savedNonces = LongArray(MAX_MINERS) { index ->
        prefs.getLong(if (index == 0) "nonce" else "nonce_$index", index.toLong() shl 48)
    }
    private val extraMiners = mutableListOf<BurmaldaCpu>()
    private val minerPreparation = Mutex()

    internal var activityVisible by mutableStateOf(false)
    var mineInBackground by mutableStateOf(prefs.getBoolean("mineInBackground", false))
        private set
    var minerCount by mutableIntStateOf(prefs.getInt("minerCount", 1).coerceIn(1, MAX_MINERS))
        private set
    val nextMinerCost: Double get() = 6.7e15 * 67.0.pow(minerCount - 1)

    fun configureBackgroundMining(enabled: Boolean) {
        mineInBackground = enabled
        prefs.edit().putBoolean("mineInBackground", enabled).apply()
    }

    fun buyMiner(): Boolean {
        if (cpuLevel == 0 || minerCount == MAX_MINERS || money < nextMinerCost) return false
        money -= nextMinerCost
        cpu?.let { extraMiners += bootCpu(it.program, minerCount) }
        minerCount++
        save()
        return true
    }

    var minerEnabled by mutableStateOf(prefs.getBoolean("minerEnabled", true))
        private set
    var minerPower by mutableIntStateOf(prefs.getInt("minerPower", 100).coerceIn(5, 100))
        private set

    val minerRunning get() = minerEnabled && cpuLevel > 0
    private val ratedCpuHz: Double
        get() = 670.0 * 2.0.pow(cpuLevel - 1) * (if (has(Perk.CPU_CACHE)) 1.67 else 1.0)
    val cpuHz: Double get() = if (minerRunning) ratedCpuHz * minerCount * minerPower / 100 else 0.0
    val nextCpuHz: Double get() = ratedCpuHz * 2

    fun configureMiner(enabled: Boolean, power: Int = minerPower) {
        val limitedPower = power.coerceIn(5, 100)
        if (minerEnabled == enabled && minerPower == limitedPower) return
        minerEnabled = enabled
        minerPower = limitedPower
        prefs.edit().putBoolean("minerEnabled", enabled).putInt("minerPower", limitedPower).apply()
    }

    val cpuCost: Double get() = 6.7e3 * 20.0.pow(cpuLevel)
    val cpuMaxed get() = cpuLevel >= CPU_MAX_LEVEL
    fun canUpgradeCpu() = !cpuMaxed && money >= cpuCost

    fun upgradeCpu(): Boolean {
        if (!canUpgradeCpu()) return false
        money -= cpuCost
        cpuLevel++
        return true
    }

    private fun bootCpu(program: BurmaldaProgram, index: Int): BurmaldaCpu = BurmaldaCpu(program).also { c ->
        c.mem[BURMALDA_NONCE_ADDR] = savedNonces[index]
        c.onOut = { port, _ -> if (port == BURMALDA_PORT_BLOCK) pendingBlocks++ }
    }

    suspend fun prepareMiner() = minerPreparation.withLock {
        if (!minerRunning || cpu != null) return@withLock
        val program = withContext(Dispatchers.Default) {
            BurmaldaAsm.assemble(burmaldaSource()) { ensureActive() }
        }
        if (minerRunning) {
            for (index in 1 until minerCount) extraMiners += bootCpu(program, index)
            cpu = bootCpu(program, 0)
        }
    }

    data class MiningTick(val earned: Double, val blocks: Int, val piSixSeven: Boolean)

    fun tickMining(dtSec: Double): MiningTick {
        val now = System.currentTimeMillis()
        if (now - clock >= 100) clock = now
        val settled = settlePiWork()
        val firstMiner = cpu
        if (firstMiner != null && minerRunning && pendingBlocks < MAX_PENDING_BLOCKS) {
            runMinerCpus(firstMiner, dtSec)
        }
        startPiWork()
        return settled
    }

    private fun runMinerCpus(firstMiner: BurmaldaCpu, dtSec: Double) {
        cpuAcc += cpuHz * dtSec
        val requested = cpuAcc.toInt()
        val budget = requested.coerceAtMost(MAX_INSTR_PER_TICK * minerPower / 100)
        cpuAcc -= requested
        val perMiner = budget / minerCount
        val remainder = budget % minerCount
        for (offset in 0 until minerCount) {
            val cycles = perMiner + if (offset < remainder) 1 else 0
            if (cycles == 0) break
            val index = (nextMiner + offset) % minerCount
            val proc = if (index == 0) firstMiner else extraMiners[index - 1]
            proc.run(cycles)
            cpuCycles += cycles
            savedNonces[index] = proc.mem[BURMALDA_NONCE_ADDR]
            if (proc.halted) {
                cpuReboots++
                val restarted = bootCpu(proc.program, index)
                if (index == 0) cpu = restarted else extraMiners[index - 1] = restarted
            }
        }
        nextMiner = (nextMiner + remainder) % minerCount
    }

    /** Награда за блок: знак π решает множитель, «67» подряд в π — x67. */
    data class BlockReward(val amount: Double, val digit: Int, val sixSeven: Boolean)

    private fun mineBlock(digit: Int): BlockReward {
        blocksFound++
        val sixSeven = recordPiDigit(digit)
        var amount = (perSecond + perClick * 3 + 67) * (digit + 1) / 5.0
        if (has(Perk.MINER_HASH)) amount *= 3
        if (burmaldaHacked) amount *= 2
        if (sixSeven) amount *= if (has(Perk.PI_67)) 670.0 else 67.0
        earn(amount)
        return BlockReward(amount, digit, sixSeven)
    }

    // ---------- 🥧 Знаки π ----------

    var piCount by mutableLongStateOf(prefs.getLong(
        "piPosition", prefs.getString("pi", null)?.substringAfterLast(',')?.toLongOrNull() ?: 0L,
    ).coerceAtLeast(0L))
        private set
    /** Последние знаки π (не больше 670), для экрана. */
    var piDigits by mutableStateOf(prefs.getString("piDigits", "") ?: "")
        private set

    private fun recordPiDigit(digit: Int): Boolean {
        val sixSeven = digit == 7 && piDigits.endsWith("6")
        if (sixSeven) piSixSevens++
        piDigits = (piDigits + digit).takeLast(670)
        return sixSeven
    }

    private data class PiWork(val batch: Future<IntArray>, val manual: CompletableDeferred<BlockReward>?)
    private var piWork: PiWork? = null
    private var manualPi: CompletableDeferred<BlockReward>? = null

    private fun startPiWork() {
        if (piWork != null) return
        val manual = manualPi
        val count = when {
            manual != null -> 1
            minerRunning -> minOf(pendingBlocks, PI_BATCH_SIZE)
            else -> 0
        }
        if (count == 0) return
        val start = piCount
        piWork = PiWork(piExecutor.submit<IntArray> { piSource.read(start, count) }, manual)
    }

    private fun settlePiWork(): MiningTick {
        val work = piWork
        if (work == null || !work.batch.isDone) return EMPTY_MINING_TICK
        piWork = null
        if (work.manual == null && !minerRunning) return EMPTY_MINING_TICK

        val digits = work.batch.get()
        piCount += digits.size
        if (work.manual != null) {
            manualPi = null
            work.manual.complete(rewardManualPi(digits.single()))
            return EMPTY_MINING_TICK
        }

        var earned = 0.0
        var piSixSeven = false
        for (digit in digits) {
            val reward = mineBlock(digit)
            earned += reward.amount
            piSixSeven = piSixSeven || reward.sixSeven
        }
        pendingBlocks -= digits.size
        return MiningTick(earned, digits.size, piSixSeven)
    }

    suspend fun computePiDigit(): BlockReward {
        val request = manualPi ?: CompletableDeferred<BlockReward>().also { manualPi = it }
        startPiWork()
        return request.await()
    }

    private fun rewardManualPi(digit: Int): BlockReward {
        val sixSeven = recordPiDigit(digit)
        var amount = (perClick * 6.7 + 6.7) * (digit + 1)
        if (sixSeven) amount *= if (has(Perk.PI_67)) 670.0 else 67.0
        earn(amount)
        return BlockReward(amount, digit, sixSeven)
    }

    // ---------- Вывод (престиж) ----------

    val canWithdraw get() = money >= WITHDRAW_MIN
    val withdrawProgress: Float get() = (log10(money.coerceAtLeast(1.0)) / log10(WITHDRAW_MIN)).toFloat().coerceIn(0f, 1f)
    val tokensForWithdraw: Long get() = if (!canWithdraw) 0 else 1 + floor(log10(money / WITHDRAW_MIN)).toLong()

    /** Выводит всё бабло, сбрасывает генераторы и улучшения кнопки и выдаёт жетоны 67. Хаммам остаётся. */
    fun withdraw(): Long {
        if (!canWithdraw) return 0
        val gained = tokensForWithdraw
        tokens += gained
        withdrawals++
        money = 0.0
        gens.values.forEach { it.intValue = 0 }
        ownedPerks.clear()
        return gained
    }

    // ---------- Тик ----------

    /** bubbles — сколько пузырей выпустить в этом кадре. */
    data class TickResult(val bubbles: Int, val boiled: Double, val mined: Double = 0.0, val blocks: Int = 0, val piSixSeven: Boolean = false)

    fun tick(dtSec: Double): TickResult {
        val now = System.currentTimeMillis()
        if (now - clock >= 100) clock = now
        if (now - lastClickMs > comboGraceMs && combo > 0) combo = 0

        autoAcc += perSecond * dtSec
        if (autoAcc >= 1.0 || autoAcc > perSecond * 0.2) {
            earn(autoAcc)
            autoAcc = 0.0
        }

        if (hammamHas(1)) {
            val floorTemp = if (hammamHas(13)) 67f else 0f
            val decay = if (hammamHas(2)) 2f else 4f
            if (temperature > floorTemp) temperature = (temperature - decay * dtSec.toFloat()).coerceAtLeast(floorTemp)
        }

        var boiled = 0.0
        if (hammamHas(6) && temperature >= 90f) {
            boilAcc += dtSec
            if (boilAcc >= 10.0) {
                boilAcc = 0.0
                boiled = perSecond * 10
                earn(boiled)
            }
        } else {
            boilAcc = 0.0
        }

        val g = golden
        if (g == null && now >= nextGoldenAt) {
            spawnGolden(now)
        } else if (g != null && now > g.expiresAt) {
            golden = null
            scheduleGolden()
        }

        val c = call
        if (c == null && now >= nextCallAt && golden == null) {
            call = PhoneCall(CALLERS.random(), now + 12_000)
        } else if (c != null && now > c.expiresAt) {
            declineCall()
        }

        achievementAcc += dtSec
        if (achievementAcc > 0.5) {
            achievementAcc = 0.0
            Achievement.entries.forEach {
                if (it !in unlocked && it.check(this)) {
                    unlocked += it
                    pendingAchievements += it
                }
            }
        }

        val mining = tickMining(dtSec)

        var bubbles = 0
        if (turbo) {
            turboAcc += (if (has(Perk.LONG_BUL)) TURBO_RATE * 1.5 else TURBO_RATE) * dtSec
            bubbles = turboAcc.toInt()
            turboAcc -= bubbles
        }
        return TickResult(bubbles, boiled, mining.earned, mining.blocks, mining.piSixSeven)
    }

    fun save() {
        prefs.edit().apply {
            putInt("version", SAVE_VERSION)
            putInt("burmaldaQuestSolved", burmaldaQuestSolved)
            arcadeBests.forEach { (mode, best) -> putInt("arcadeBest_${mode.name}", best.intValue) }
            putLong("lastSeen", System.currentTimeMillis())
            putLong("money", money.toRawBits())
            putLong("earned", totalEarned.toRawBits())
            putInt("clicks", totalClicks)
            putInt("maxCombo", maxCombo)
            putInt("hammam", hammamAttempts)
            putInt("hammamLevel", hammamLevel)
            putLong("tokens", tokens)
            putInt("withdrawals", withdrawals)
            putInt("golden", goldenCaught)
            putInt("ultraUses", ultraUses)
            putInt("ultraSuperUses", ultraSuperUses)
            putInt("bubbles", bubblesPopped)
            putInt("bubbleStreak", bestBubbleStreak)
            putInt("calls", callsAnswered)
            putInt("depSpins", depSpins)
            putInt("depJackpots", depJackpots)
            putInt("slotSpins", slotSpins)
            putInt("slotSixSevens", slotSixSevens)
            putInt("slotThrees", slotThrees)
            putInt("slotCrowns", slotCrowns)
            putInt("cpuLevel", cpuLevel)
            putInt("minerCount", minerCount)
            putLong("blocks", blocksFound)
            putLong("cycles", cpuCycles)
            putLong("nonce", savedNonces[0])
            for (index in 1 until minerCount) putLong("nonce_$index", savedNonces[index])
            putInt("piSixSevens", piSixSevens)
            putLong("piPosition", piCount)
            putString("pi", null)
            putInt("pendingBlocks", pendingBlocks)
            putString("piDigits", piDigits)
            putString("depOAuthState", depOAuthState)
            putLong("ultraStart", ultraStart)
            putLong("ultraReady", ultraReadyAt)
            putLong("superEnd", superEnd)
            putBoolean("superUsed", superUsedThisUltra)
            putString("cosmicMode", cosmicSelection?.name)
            putLong("cosmicEnd", cosmicEnd)
            cosmicCooldowns.forEach { (mode, ready) -> putLong("cosmicReady_${mode.name}", ready.longValue) }
            putFloat("temp", temperature)
            putBoolean("sound", soundOn)
            putBoolean("vibration", vibrationOn)
            putString("skin", skin.name)
            souvenirs.forEach { (item, count) -> putInt("souvenir_${item.name}", count.intValue) }
            putString("satellite", satellite?.name)
            putStringSet("skins", ownedSkins.map { it.name }.toSet())
            putStringSet("perks", ownedPerks.map { it.name }.toSet())
            putStringSet("achievements", unlocked.map { it.name }.toSet())
            putLong("turboEnd", turboEnd)
            putLong("turboReady", turboReady)
            putLong("m67End", m67End)
            putLong("m67Ready", m67Ready)
            putLong("ultraEnd", ultraEnd)
            gens.forEach { (g, s) -> putInt("gen_${g.name}", s.intValue) }
        }.apply()
    }

    companion object {
        private const val PI_BATCH_SIZE = 64
        private val piSource = PiDigits()
        private const val MAX_PENDING_BLOCKS = 64
        private val EMPTY_MINING_TICK = MiningTick(0.0, 0, false)
        private val piExecutor = Executors.newSingleThreadExecutor { runnable ->
            Thread(runnable, "bablo-pi").apply { isDaemon = true }
        }
        const val SAVE_VERSION = 3
        const val CPU_MAX_LEVEL = 13
        const val MAX_MINERS = 8
        const val MAX_INSTR_PER_TICK = 250_000
        val SLOT_SYMBOLS = listOf("💸", "💰", "🌯", "🧖", "👑", "6️⃣", "7️⃣")
        const val GEN_GROWTH = 1.15
        const val TURBO_RATE = 2.5
        const val FEVER_DURATION = 6_700L
        const val ULTRA_HOLD = 6_700L
        const val SUPER_HOLD = 6_700L
        const val ULTRA_DURATION = 30_000L
        const val ULTRA_COOLDOWN = 60_000L
        const val SUPER_DURATION = 15_000L

        /** 68 квинтиллиардов = 68 × 10^33. */
        const val WITHDRAW_MIN = 6.8e34

        val HAMMAM_REFUSALS = listOf(
            "Хаммам нельзя купить. Хаммам можно только заслужить.",
            "Бабла много, а пара — нет. Хаммам не продаётся.",
            "Брат, хаммам не для продажи 🤝",
            "Ошибка 67: хаммам слишком ультимативен.",
            "Даже ультра-бабло не открывает двери хаммама.",
            "Турбо-выбулькиватель тоже пытался. Не вышло.",
            "Хаммам смотрит на тебя. Хаммам говорит «нет».",
            "Купить нельзя. Улучшить — можно. Чувствуешь разницу?",
        )
    }
}

private fun <T : Enum<T>> namesToEntries(names: Set<String>?, entries: List<T>): List<T> =
    names.orEmpty().mapNotNull { n -> entries.firstOrNull { it.name == n } }

private val UNITS = listOf(
    "К", "М", "Млрд", "Трлн", "Квдрлн", "Квнтлн", "Скстлн", "Сптлн", "Октлн", "Нонлн", "Квнтлрд",
)

fun formatBablo(v: Double): String {
    if (v < 1_000) return if (v < 10 && v % 1.0 != 0.0) "%.1f".format(v) else v.toLong().toString()
    var x = v
    var i = -1
    while (x >= 1_000 && i < UNITS.lastIndex) {
        x /= 1_000
        i++
    }
    if (x >= 1_000) return "%.2e".format(v)
    return (if (x < 100) "%.2f" else "%.0f").format(x) + " " + UNITS[i]
}

fun formatTime(ms: Long): String {
    val s = (ms + 999) / 1000
    return if (s >= 60) "%d:%02d".format(s / 60, s % 60) else "${s}с"
}
