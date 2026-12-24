package com.example.data.geo

import kotlin.math.abs

data class GeoGazetteerEntry(
    val canonicalName: String,
    val kind: GeoObjectKind,
    val lon: Float,
    val lat: Float,
    val preferredMap: GeoMapId,
    val aliases: List<String> = emptyList(),
    val countryId: String? = null
)

object GeoGazetteer {

    val entries: List<GeoGazetteerEntry> = listOf(
        // === ОКЕАНЫ ===
        GeoGazetteerEntry("Тихий океан", GeoObjectKind.OCEAN, -155.0f, 0.0f, GeoMapId.WORLD),
        GeoGazetteerEntry("Атлантический океан", GeoObjectKind.OCEAN, -35.0f, 15.0f, GeoMapId.WORLD),
        GeoGazetteerEntry("Индийский океан", GeoObjectKind.OCEAN, 78.0f, -18.0f, GeoMapId.WORLD),
        GeoGazetteerEntry("Северный Ледовитый океан", GeoObjectKind.OCEAN, 60.0f, 80.5f, GeoMapId.WORLD, listOf("Ледовитый океан")),
        GeoGazetteerEntry("Южный океан", GeoObjectKind.OCEAN, 10.0f, -63.0f, GeoMapId.ANTARCTICA),

        // === МАТЕРИКИ ===
        GeoGazetteerEntry("Евразия", GeoObjectKind.PLAIN, 82.0f, 52.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Африка", GeoObjectKind.PLAIN, 21.0f, 6.0f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Северная Америка", GeoObjectKind.PLAIN, -100.0f, 46.0f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Южная Америка", GeoObjectKind.PLAIN, -60.0f, -14.0f, GeoMapId.SOUTH_AMERICA),
        GeoGazetteerEntry("Антарктида", GeoObjectKind.PLAIN, 15.0f, -80.0f, GeoMapId.ANTARCTICA),
        GeoGazetteerEntry("Австралия", GeoObjectKind.COUNTRY, 134.0f, -25.0f, GeoMapId.AUSTRALIA, countryId = "AUS"),

        // === МОРЯ ===
        GeoGazetteerEntry("Средиземное море", GeoObjectKind.SEA, 18.0f, 35.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Чёрное море", GeoObjectKind.SEA, 34.0f, 43.4f, GeoMapId.EURASIA, listOf("Черное море")),
        GeoGazetteerEntry("Азовское море", GeoObjectKind.SEA, 36.8f, 46.1f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Балтийское море", GeoObjectKind.SEA, 19.6f, 57.8f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Белое море", GeoObjectKind.SEA, 37.8f, 65.8f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Баренцево море", GeoObjectKind.SEA, 42.0f, 74.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Карское море", GeoObjectKind.SEA, 72.0f, 75.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("море Лаптевых", GeoObjectKind.SEA, 125.0f, 75.5f, GeoMapId.EURASIA, listOf("Лаптевых")),
        GeoGazetteerEntry("Восточно-Сибирское море", GeoObjectKind.SEA, 162.0f, 72.5f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Чукотское море", GeoObjectKind.SEA, -171.5f, 69.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Берингово море", GeoObjectKind.SEA, -176.0f, 58.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Охотское море", GeoObjectKind.SEA, 149.0f, 54.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Японское море", GeoObjectKind.SEA, 135.0f, 40.5f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Жёлтое море", GeoObjectKind.SEA, 123.0f, 35.5f, GeoMapId.EURASIA, listOf("Желтое море")),
        GeoGazetteerEntry("Восточно-Китайское море", GeoObjectKind.SEA, 125.0f, 29.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Южно-Китайское море", GeoObjectKind.SEA, 114.0f, 14.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Филиппинское море", GeoObjectKind.SEA, 132.0f, 19.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Аравийское море", GeoObjectKind.SEA, 65.0f, 15.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Красное море", GeoObjectKind.SEA, 38.5f, 20.5f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Северное море", GeoObjectKind.SEA, 3.5f, 56.5f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Норвежское море", GeoObjectKind.SEA, 4.0f, 67.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Гренландское море", GeoObjectKind.SEA, -8.0f, 75.5f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Карибское море", GeoObjectKind.SEA, -75.0f, 15.0f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Саргассово море", GeoObjectKind.SEA, -62.0f, 27.0f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Коралловое море", GeoObjectKind.SEA, 154.0f, -18.0f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("Тасманово море", GeoObjectKind.SEA, 160.0f, -38.0f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("море Уэдделла", GeoObjectKind.SEA, -42.0f, -72.0f, GeoMapId.ANTARCTICA, listOf("Уэдделла")),
        GeoGazetteerEntry("море Росса", GeoObjectKind.SEA, 176.0f, -75.0f, GeoMapId.ANTARCTICA, listOf("Росса")),
        GeoGazetteerEntry("море Беллинсгаузена", GeoObjectKind.SEA, -85.0f, -71.0f, GeoMapId.ANTARCTICA, listOf("Беллинсгаузена")),
        GeoGazetteerEntry("море Амундсена", GeoObjectKind.SEA, -114.0f, -72.5f, GeoMapId.ANTARCTICA, listOf("Амундсена")),
        GeoGazetteerEntry("Каспийское море", GeoObjectKind.LAKE, 50.6f, 41.8f, GeoMapId.EURASIA, listOf("Каспий")),

        // === ПРОЛИВЫ ===
        GeoGazetteerEntry("Берингов пролив", GeoObjectKind.STRAIT, -169.0f, 65.8f, GeoMapId.EURASIA, listOf("Берингов")),
        GeoGazetteerEntry("Гибралтарский пролив", GeoObjectKind.STRAIT, -5.6f, 35.97f, GeoMapId.EURASIA, listOf("Гибралтар")),
        GeoGazetteerEntry("Ла-Манш", GeoObjectKind.STRAIT, -2.0f, 50.0f, GeoMapId.EURASIA, listOf("пролив Ла-Манш")),
        GeoGazetteerEntry("Босфор", GeoObjectKind.STRAIT, 29.07f, 41.12f, GeoMapId.EURASIA, listOf("пролив Босфор")),
        GeoGazetteerEntry("Дарданеллы", GeoObjectKind.STRAIT, 26.4f, 40.2f, GeoMapId.EURASIA, listOf("пролив Дарданеллы")),
        GeoGazetteerEntry("Керченский пролив", GeoObjectKind.STRAIT, 36.6f, 45.3f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Магелланов пролив", GeoObjectKind.STRAIT, -70.8f, -53.2f, GeoMapId.SOUTH_AMERICA, listOf("Магелланов")),
        GeoGazetteerEntry("пролив Дрейка", GeoObjectKind.STRAIT, -64.0f, -59.0f, GeoMapId.SOUTH_AMERICA, listOf("Дрейка")),
        GeoGazetteerEntry("Малаккский пролив", GeoObjectKind.STRAIT, 100.8f, 2.5f, GeoMapId.EURASIA, listOf("Малаккский")),
        GeoGazetteerEntry("Зондский пролив", GeoObjectKind.STRAIT, 105.75f, -6.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Мозамбикский пролив", GeoObjectKind.STRAIT, 41.5f, -19.0f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Баб-эль-Мандебский пролив", GeoObjectKind.STRAIT, 43.35f, 12.6f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Ормузский пролив", GeoObjectKind.STRAIT, 56.45f, 26.55f, GeoMapId.EURASIA, listOf("Ормуз")),
        GeoGazetteerEntry("Татарский пролив", GeoObjectKind.STRAIT, 141.3f, 50.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("пролив Лаперуза", GeoObjectKind.STRAIT, 142.1f, 45.75f, GeoMapId.EURASIA, listOf("Лаперуза")),
        GeoGazetteerEntry("Торресов пролив", GeoObjectKind.STRAIT, 142.3f, -10.5f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("Бассов пролив", GeoObjectKind.STRAIT, 146.5f, -39.8f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("Девисов пролив", GeoObjectKind.STRAIT, -56.0f, 66.5f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Корейский пролив", GeoObjectKind.STRAIT, 129.8f, 34.5f, GeoMapId.EURASIA),

        // === ЗАЛИВЫ ===
        GeoGazetteerEntry("Персидский залив", GeoObjectKind.GULF, 51.5f, 26.8f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Бенгальский залив", GeoObjectKind.GULF, 88.0f, 15.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Мексиканский залив", GeoObjectKind.GULF, -90.0f, 25.0f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Гудзонов залив", GeoObjectKind.GULF, -85.0f, 59.5f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Гвинейский залив", GeoObjectKind.GULF, 3.0f, 2.0f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Бискайский залив", GeoObjectKind.GULF, -4.5f, 45.5f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Аденский залив", GeoObjectKind.GULF, 48.0f, 12.5f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Финский залив", GeoObjectKind.GULF, 27.0f, 59.9f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Большой Австралийский залив", GeoObjectKind.GULF, 130.0f, -33.5f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("залив Карпентария", GeoObjectKind.GULF, 139.0f, -14.0f, GeoMapId.AUSTRALIA, listOf("Карпентария")),
        GeoGazetteerEntry("Калифорнийский залив", GeoObjectKind.GULF, -110.5f, 26.5f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("залив Аляска", GeoObjectKind.GULF, -145.0f, 57.5f, GeoMapId.NORTH_AMERICA),

        // === ОСТРОВА И АРХИПЕЛАГИ ===
        GeoGazetteerEntry("Гренландия", GeoObjectKind.ISLAND, -42.0f, 72.0f, GeoMapId.NORTH_AMERICA, countryId = "GRL"),
        GeoGazetteerEntry("Мадагаскар", GeoObjectKind.ISLAND, 46.8f, -19.2f, GeoMapId.AFRICA, countryId = "MDG"),
        GeoGazetteerEntry("Великобритания", GeoObjectKind.ISLAND, -2.5f, 54.0f, GeoMapId.EURASIA, listOf("остров Великобритания"), countryId = "GBR"),
        GeoGazetteerEntry("Ирландия", GeoObjectKind.ISLAND, -8.0f, 53.3f, GeoMapId.EURASIA, countryId = "IRL"),
        GeoGazetteerEntry("Исландия", GeoObjectKind.ISLAND, -19.0f, 65.0f, GeoMapId.EURASIA, countryId = "ISL"),
        GeoGazetteerEntry("Шпицберген", GeoObjectKind.ISLAND, 18.0f, 78.2f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Новая Земля", GeoObjectKind.ISLAND, 56.0f, 74.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Сахалин", GeoObjectKind.ISLAND, 142.8f, 50.5f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Японские острова", GeoObjectKind.ISLAND, 138.0f, 36.2f, GeoMapId.EURASIA, listOf("Хонсю", "Хоккайдо")),
        GeoGazetteerEntry("Курильские острова", GeoObjectKind.ISLAND, 150.0f, 46.5f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Тайвань", GeoObjectKind.ISLAND, 121.0f, 23.7f, GeoMapId.EURASIA, countryId = "TWN"),
        GeoGazetteerEntry("Шри-Ланка", GeoObjectKind.ISLAND, 80.7f, 7.8f, GeoMapId.EURASIA, countryId = "LKA"),
        GeoGazetteerEntry("Суматра", GeoObjectKind.ISLAND, 101.5f, 0.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Ява", GeoObjectKind.ISLAND, 110.0f, -7.4f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Калимантан", GeoObjectKind.ISLAND, 114.5f, 0.5f, GeoMapId.EURASIA, listOf("Борнео")),
        GeoGazetteerEntry("Новая Гвинея", GeoObjectKind.ISLAND, 141.0f, -5.0f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("Тасмания", GeoObjectKind.ISLAND, 146.6f, -42.0f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("Новая Зеландия", GeoObjectKind.ISLAND, 172.5f, -41.5f, GeoMapId.AUSTRALIA, countryId = "NZL"),
        GeoGazetteerEntry("Куба", GeoObjectKind.ISLAND, -79.0f, 22.0f, GeoMapId.NORTH_AMERICA, countryId = "CUB"),
        GeoGazetteerEntry("Огненная Земля", GeoObjectKind.ISLAND, -68.5f, -54.0f, GeoMapId.SOUTH_AMERICA),
        GeoGazetteerEntry("Сицилия", GeoObjectKind.ISLAND, 14.2f, 37.6f, GeoMapId.EURASIA),

        // === ПОЛУОСТРОВА ===
        GeoGazetteerEntry("Аравийский полуостров", GeoObjectKind.PENINSULA, 45.0f, 23.0f, GeoMapId.EURASIA, listOf("Аравия")),
        GeoGazetteerEntry("полуостров Индостан", GeoObjectKind.PENINSULA, 78.5f, 20.0f, GeoMapId.EURASIA, listOf("Индостан")),
        GeoGazetteerEntry("полуостров Индокитай", GeoObjectKind.PENINSULA, 102.0f, 15.0f, GeoMapId.EURASIA, listOf("Индокитай")),
        GeoGazetteerEntry("Скандинавский полуостров", GeoObjectKind.PENINSULA, 15.0f, 63.0f, GeoMapId.EURASIA, listOf("Скандинавия")),
        GeoGazetteerEntry("Пиренейский полуостров", GeoObjectKind.PENINSULA, -4.0f, 40.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Апеннинский полуостров", GeoObjectKind.PENINSULA, 13.5f, 42.2f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Балканский полуостров", GeoObjectKind.PENINSULA, 22.0f, 42.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("полуостров Малая Азия", GeoObjectKind.PENINSULA, 34.0f, 39.0f, GeoMapId.EURASIA, listOf("Малая Азия")),
        GeoGazetteerEntry("Кольский полуостров", GeoObjectKind.PENINSULA, 36.0f, 67.5f, GeoMapId.EURASIA),
        GeoGazetteerEntry("полуостров Таймыр", GeoObjectKind.PENINSULA, 100.0f, 74.5f, GeoMapId.EURASIA, listOf("Таймыр")),
        GeoGazetteerEntry("полуостров Камчатка", GeoObjectKind.PENINSULA, 160.0f, 56.0f, GeoMapId.EURASIA, listOf("Камчатка")),
        GeoGazetteerEntry("Чукотский полуостров", GeoObjectKind.PENINSULA, -174.0f, 66.0f, GeoMapId.EURASIA, listOf("Чукотка")),
        GeoGazetteerEntry("Крымский полуостров", GeoObjectKind.PENINSULA, 34.3f, 45.2f, GeoMapId.EURASIA, listOf("Крым")),
        GeoGazetteerEntry("Корейский полуостров", GeoObjectKind.PENINSULA, 127.5f, 38.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("полуостров Сомали", GeoObjectKind.PENINSULA, 47.0f, 8.0f, GeoMapId.AFRICA, listOf("Сомали полуостров")),
        GeoGazetteerEntry("полуостров Лабрадор", GeoObjectKind.PENINSULA, -64.0f, 55.0f, GeoMapId.NORTH_AMERICA, listOf("Лабрадор")),
        GeoGazetteerEntry("полуостров Флорида", GeoObjectKind.PENINSULA, -81.5f, 28.0f, GeoMapId.NORTH_AMERICA, listOf("Флорида")),
        GeoGazetteerEntry("полуостров Калифорния", GeoObjectKind.PENINSULA, -113.0f, 27.5f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("полуостров Юкатан", GeoObjectKind.PENINSULA, -89.0f, 19.8f, GeoMapId.NORTH_AMERICA, listOf("Юкатан")),
        GeoGazetteerEntry("полуостров Аляска", GeoObjectKind.PENINSULA, -158.0f, 56.5f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Антарктический полуостров", GeoObjectKind.PENINSULA, -63.0f, -67.5f, GeoMapId.ANTARCTICA),

        // === СТРАНЫ ===
        GeoGazetteerEntry("Россия", GeoObjectKind.COUNTRY, 95.0f, 62.0f, GeoMapId.EURASIA, listOf("Российская Федерация", "РФ"), countryId = "RUS"),
        GeoGazetteerEntry("Казахстан", GeoObjectKind.COUNTRY, 67.0f, 48.0f, GeoMapId.EURASIA, countryId = "KAZ"),
        GeoGazetteerEntry("Китай", GeoObjectKind.COUNTRY, 104.0f, 35.0f, GeoMapId.EURASIA, listOf("КНР"), countryId = "CHN"),
        GeoGazetteerEntry("Индия", GeoObjectKind.COUNTRY, 79.0f, 22.0f, GeoMapId.EURASIA, countryId = "IND"),
        GeoGazetteerEntry("Япония", GeoObjectKind.COUNTRY, 138.2f, 36.2f, GeoMapId.EURASIA, countryId = "JPN"),
        GeoGazetteerEntry("Турция", GeoObjectKind.COUNTRY, 35.2f, 39.0f, GeoMapId.EURASIA, countryId = "TUR"),
        GeoGazetteerEntry("Германия", GeoObjectKind.COUNTRY, 10.4f, 51.1f, GeoMapId.EURASIA, countryId = "DEU"),
        GeoGazetteerEntry("Франция", GeoObjectKind.COUNTRY, 2.2f, 46.2f, GeoMapId.EURASIA, countryId = "FRA"),
        GeoGazetteerEntry("Италия", GeoObjectKind.COUNTRY, 12.5f, 42.8f, GeoMapId.EURASIA, countryId = "ITA"),
        GeoGazetteerEntry("Испания", GeoObjectKind.COUNTRY, -3.7f, 40.4f, GeoMapId.EURASIA, countryId = "ESP"),
        GeoGazetteerEntry("Польша", GeoObjectKind.COUNTRY, 19.1f, 52.0f, GeoMapId.EURASIA, countryId = "POL"),
        GeoGazetteerEntry("Беларусь", GeoObjectKind.COUNTRY, 28.0f, 53.7f, GeoMapId.EURASIA, listOf("Белоруссия"), countryId = "BLR"),
        GeoGazetteerEntry("Украина", GeoObjectKind.COUNTRY, 31.2f, 48.4f, GeoMapId.EURASIA, countryId = "UKR"),
        GeoGazetteerEntry("Египет", GeoObjectKind.COUNTRY, 30.8f, 26.8f, GeoMapId.AFRICA, countryId = "EGY"),
        GeoGazetteerEntry("ЮАР", GeoObjectKind.COUNTRY, 24.5f, -29.0f, GeoMapId.AFRICA, listOf("Южно-Африканская Республика"), countryId = "ZAF"),
        GeoGazetteerEntry("Нигерия", GeoObjectKind.COUNTRY, 8.6f, 9.1f, GeoMapId.AFRICA, countryId = "NGA"),
        GeoGazetteerEntry("Алжир", GeoObjectKind.COUNTRY, 2.6f, 28.0f, GeoMapId.AFRICA, countryId = "DZA"),
        GeoGazetteerEntry("США", GeoObjectKind.COUNTRY, -98.5f, 39.8f, GeoMapId.NORTH_AMERICA, listOf("Соединённые Штаты Америки"), countryId = "USA"),
        GeoGazetteerEntry("Канада", GeoObjectKind.COUNTRY, -106.3f, 56.1f, GeoMapId.NORTH_AMERICA, countryId = "CAN"),
        GeoGazetteerEntry("Мексика", GeoObjectKind.COUNTRY, -102.5f, 23.6f, GeoMapId.NORTH_AMERICA, countryId = "MEX"),
        GeoGazetteerEntry("Бразилия", GeoObjectKind.COUNTRY, -51.9f, -14.2f, GeoMapId.SOUTH_AMERICA, countryId = "BRA"),
        GeoGazetteerEntry("Аргентина", GeoObjectKind.COUNTRY, -63.6f, -38.4f, GeoMapId.SOUTH_AMERICA, countryId = "ARG"),
        GeoGazetteerEntry("Чили", GeoObjectKind.COUNTRY, -71.5f, -35.6f, GeoMapId.SOUTH_AMERICA, countryId = "CHL"),
        GeoGazetteerEntry("Перу", GeoObjectKind.COUNTRY, -75.0f, -9.2f, GeoMapId.SOUTH_AMERICA, countryId = "PER"),

        // === ГОРОДА И СТОЛИЦЫ ===
        GeoGazetteerEntry("Москва", GeoObjectKind.CITY, 37.62f, 55.75f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Санкт-Петербург", GeoObjectKind.CITY, 30.31f, 59.93f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Новосибирск", GeoObjectKind.CITY, 82.93f, 55.01f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Екатеринбург", GeoObjectKind.CITY, 60.60f, 56.83f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Владивосток", GeoObjectKind.CITY, 131.88f, 43.12f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Мурманск", GeoObjectKind.CITY, 33.08f, 68.97f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Лондон", GeoObjectKind.CITY, -0.13f, 51.51f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Париж", GeoObjectKind.CITY, 2.35f, 48.86f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Берлин", GeoObjectKind.CITY, 13.40f, 52.52f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Рим", GeoObjectKind.CITY, 12.50f, 41.90f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Мадрид", GeoObjectKind.CITY, -3.70f, 40.42f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Стамбул", GeoObjectKind.CITY, 28.98f, 41.01f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Пекин", GeoObjectKind.CITY, 116.41f, 39.90f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Токио", GeoObjectKind.CITY, 139.69f, 35.69f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Нью-Дели", GeoObjectKind.CITY, 77.21f, 28.61f, GeoMapId.EURASIA, listOf("Дели")),
        GeoGazetteerEntry("Каир", GeoObjectKind.CITY, 31.24f, 30.04f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Кейптаун", GeoObjectKind.CITY, 18.42f, -33.92f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Найроби", GeoObjectKind.CITY, 36.82f, -1.29f, GeoMapId.AFRICA),
        GeoGazetteerEntry("Вашингтон", GeoObjectKind.CITY, -77.04f, 38.91f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Нью-Йорк", GeoObjectKind.CITY, -74.01f, 40.71f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Оттава", GeoObjectKind.CITY, -75.70f, 45.42f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Мехико", GeoObjectKind.CITY, -99.13f, 19.43f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("Бразилиа", GeoObjectKind.CITY, -47.93f, -15.79f, GeoMapId.SOUTH_AMERICA),
        GeoGazetteerEntry("Рио-де-Жанейро", GeoObjectKind.CITY, -43.17f, -22.91f, GeoMapId.SOUTH_AMERICA),
        GeoGazetteerEntry("Буэнос-Айрес", GeoObjectKind.CITY, -58.38f, -34.60f, GeoMapId.SOUTH_AMERICA),
        GeoGazetteerEntry("Сантьяго", GeoObjectKind.CITY, -70.67f, -33.45f, GeoMapId.SOUTH_AMERICA),
        GeoGazetteerEntry("Канберра", GeoObjectKind.CITY, 149.13f, -35.28f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("Сидней", GeoObjectKind.CITY, 151.21f, -33.87f, GeoMapId.AUSTRALIA),

        // === ГОРЫ, РАВНИНЫ, РЕКИ, ОЗЁРА, МЫСЫ, СТАНЦИИ ===
        GeoGazetteerEntry("Джомолунгма", GeoObjectKind.MOUNTAIN, 86.93f, 27.99f, GeoMapId.EURASIA, listOf("Эверест", "Гималаи")),
        GeoGazetteerEntry("Альпы", GeoObjectKind.MOUNTAIN, 10.0f, 46.6f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Кавказ", GeoObjectKind.MOUNTAIN, 42.44f, 43.35f, GeoMapId.EURASIA, listOf("Эльбрус")),
        GeoGazetteerEntry("Уральские горы", GeoObjectKind.MOUNTAIN, 59.5f, 60.0f, GeoMapId.EURASIA, listOf("Урал")),
        GeoGazetteerEntry("Анды", GeoObjectKind.MOUNTAIN, -69.5f, -20.0f, GeoMapId.SOUTH_AMERICA, listOf("Аконкагуа")),
        GeoGazetteerEntry("Кордильеры", GeoObjectKind.MOUNTAIN, -118.0f, 48.0f, GeoMapId.NORTH_AMERICA, listOf("Скалистые горы", "Денали")),
        GeoGazetteerEntry("Килиманджаро", GeoObjectKind.MOUNTAIN, 37.35f, -3.07f, GeoMapId.AFRICA),
        GeoGazetteerEntry("горы Атлас", GeoObjectKind.MOUNTAIN, -4.0f, 32.0f, GeoMapId.AFRICA, listOf("Атлас")),
        GeoGazetteerEntry("Восточно-Европейская равнина", GeoObjectKind.PLAIN, 40.0f, 55.0f, GeoMapId.EURASIA, listOf("Русская равнина")),
        GeoGazetteerEntry("Западно-Сибирская равнина", GeoObjectKind.PLAIN, 73.0f, 61.0f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Амазонская низменность", GeoObjectKind.PLAIN, -63.0f, -4.0f, GeoMapId.SOUTH_AMERICA),
        GeoGazetteerEntry("Сахара", GeoObjectKind.PLAIN, 13.0f, 23.0f, GeoMapId.AFRICA, listOf("пустыня Сахара")),
        GeoGazetteerEntry("Волга", GeoObjectKind.RIVER, 46.5f, 52.0f, GeoMapId.EURASIA, listOf("река Волга")),
        GeoGazetteerEntry("Обь", GeoObjectKind.RIVER, 69.0f, 62.0f, GeoMapId.EURASIA, listOf("река Обь")),
        GeoGazetteerEntry("Енисей", GeoObjectKind.RIVER, 90.0f, 61.0f, GeoMapId.EURASIA, listOf("река Енисей")),
        GeoGazetteerEntry("Лена", GeoObjectKind.RIVER, 127.0f, 63.0f, GeoMapId.EURASIA, listOf("река Лена")),
        GeoGazetteerEntry("Янцзы", GeoObjectKind.RIVER, 114.0f, 30.5f, GeoMapId.EURASIA),
        GeoGazetteerEntry("Нил", GeoObjectKind.RIVER, 32.6f, 24.0f, GeoMapId.AFRICA, listOf("река Нил")),
        GeoGazetteerEntry("Конго", GeoObjectKind.RIVER, 21.0f, 0.5f, GeoMapId.AFRICA, listOf("река Конго")),
        GeoGazetteerEntry("Амазонка", GeoObjectKind.RIVER, -60.0f, -3.1f, GeoMapId.SOUTH_AMERICA, listOf("река Амазонка")),
        GeoGazetteerEntry("Миссисипи", GeoObjectKind.RIVER, -91.0f, 33.0f, GeoMapId.NORTH_AMERICA, listOf("река Миссисипи")),
        GeoGazetteerEntry("Муррей", GeoObjectKind.RIVER, 142.0f, -34.2f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("озеро Байкал", GeoObjectKind.LAKE, 108.15f, 53.5f, GeoMapId.EURASIA, listOf("Байкал")),
        GeoGazetteerEntry("Ладожское озеро", GeoObjectKind.LAKE, 31.5f, 60.85f, GeoMapId.EURASIA, listOf("Ладога")),
        GeoGazetteerEntry("озеро Виктория", GeoObjectKind.LAKE, 33.0f, -1.2f, GeoMapId.AFRICA, listOf("Виктория")),
        GeoGazetteerEntry("Великие озёра", GeoObjectKind.LAKE, -84.5f, 45.5f, GeoMapId.NORTH_AMERICA, listOf("озеро Верхнее")),
        GeoGazetteerEntry("мыс Челюскин", GeoObjectKind.CAPE, 104.28f, 77.72f, GeoMapId.EURASIA),
        GeoGazetteerEntry("мыс Дежнёва", GeoObjectKind.CAPE, -169.65f, 66.08f, GeoMapId.EURASIA, listOf("мыс Дежнева")),
        GeoGazetteerEntry("мыс Рока", GeoObjectKind.CAPE, -9.50f, 38.78f, GeoMapId.EURASIA),
        GeoGazetteerEntry("мыс Пиай", GeoObjectKind.CAPE, 103.51f, 1.26f, GeoMapId.EURASIA),
        GeoGazetteerEntry("мыс Игольный", GeoObjectKind.CAPE, 20.00f, -34.83f, GeoMapId.AFRICA),
        GeoGazetteerEntry("мыс Альмади", GeoObjectKind.CAPE, -17.53f, 14.74f, GeoMapId.AFRICA),
        GeoGazetteerEntry("мыс Принца Уэльского", GeoObjectKind.CAPE, -168.08f, 65.60f, GeoMapId.NORTH_AMERICA),
        GeoGazetteerEntry("мыс Горн", GeoObjectKind.CAPE, -67.27f, -55.98f, GeoMapId.SOUTH_AMERICA),
        GeoGazetteerEntry("мыс Йорк", GeoObjectKind.CAPE, 142.53f, -10.69f, GeoMapId.AUSTRALIA),
        GeoGazetteerEntry("станция Восток", GeoObjectKind.STATION, 106.83f, -78.46f, GeoMapId.ANTARCTICA, listOf("Восток")),
        GeoGazetteerEntry("Южный полюс", GeoObjectKind.STATION, 0.0f, -90.0f, GeoMapId.ANTARCTICA),
        GeoGazetteerEntry("Мак-Мердо", GeoObjectKind.STATION, 166.67f, -77.85f, GeoMapId.ANTARCTICA),
        GeoGazetteerEntry("вулкан Эребус", GeoObjectKind.MOUNTAIN, 167.15f, -77.53f, GeoMapId.ANTARCTICA, listOf("Эребус"))
    )

    private fun normalizeKey(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace('ё', 'е')
            .replace(Regex("^(г\\.|о\\.|о-ва|п-ов|м\\.|оз\\.|р\\.|пр\\.|зал\\.|прол\\.)\\s*"), "")
            .replace(Regex("\\s+"), " ")
    }

    private val lookupMap: Map<String, GeoGazetteerEntry> by lazy {
        val map = LinkedHashMap<String, GeoGazetteerEntry>()
        for (entry in entries) {
            map[normalizeKey(entry.canonicalName)] = entry
            entry.aliases.forEach { alias ->
                map[normalizeKey(alias)] = entry
            }
        }
        map
    }

    fun findByName(rawName: String): GeoGazetteerEntry? {
        val key = normalizeKey(rawName)
        if (key.isEmpty()) return null
        lookupMap[key]?.let { return it }
        return entries.firstOrNull { entry ->
            val canon = normalizeKey(entry.canonicalName)
            canon == key || (key.length >= 4 && canon.endsWith(" $key"))
        }
    }

    /**
     * Resolves final geographic (lon, lat):
     * - If rawLon/rawLat is missing or clearly invalid (NaN), uses GeoGazetteer exact coordinates.
     * - If GeoGazetteer has this named object AND the supplied coords are reasonably near (or omitted),
     *   snaps to the verified gazetteer position so pins land with millimeter precision on coastlines/straits!
     */
    fun resolveCoordinates(
        name: String,
        rawLon: Float?,
        rawLat: Float?
    ): GeoPoint? {
        val matched = findByName(name)
        if (rawLon == null || rawLat == null || !rawLon.isFinite() || !rawLat.isFinite()) {
            return matched?.let { GeoPoint(it.lon, it.lat) }
        }
        if (matched != null) {
            val dLon = abs(matched.lon - rawLon)
            val dLat = abs(matched.lat - rawLat)
            if ((dLon <= 18f && dLat <= 15f) || (abs(rawLon) < 0.01f && abs(rawLat) < 0.01f)) {
                return GeoPoint(matched.lon, matched.lat)
            }
        }
        return GeoPoint(rawLon.coerceIn(-180f, 180f), rawLat.coerceIn(-90f, 90f))
    }

    /**
     * Ultra-compact coordinate reference injected ONLY when the Geography prompt module is active.
     * ~110 core school objects as Name(lon,lat) grouped cleanly so the LLM generates exact pins effortlessly.
     */
    fun compactPromptReference(): String = buildString {
        appendLine("ПРОВЕРЕННАЯ БАЗА КООРДИНАТ (формат `Название(долгота, широта)` — можешь брать прямо отсюда или указывать точные `долгота | широта` для любых других объектов Земли):")
        appendLine("• Океаны: Тихий(-155,0), Атлантический(-35,15), Индийский(78,-18), Северный Ледовитый(60,80.5), Южный(10,-63).")
        appendLine("• Моря: Средиземное(18,35), Чёрное(34,43.4), Азовское(36.8,46.1), Балтийское(19.6,57.8), Белое(37.8,65.8), Баренцево(42,74), Карское(72,75), Лаптевых(125,75.5), Восточно-Сибирское(162,72.5), Чукотское(-171.5,69), Берингово(-176,58), Охотское(149,54), Японское(135,40.5), Жёлтое(123,35.5), Южно-Китайское(114,14), Аравийское(65,15), Красное(38.5,20.5), Северное(3.5,56.5), Норвежское(4,67), Карибское(-75,15), Саргассово(-62,27), Коралловое(154,-18), Тасманово(160,-38), Уэдделла(-42,-72), Росса(176,-75), Беллинсгаузена(-85,-71), Амундсена(-114,-72.5).")
        appendLine("• Проливы: Берингов(-169,65.8), Гибралтарский(-5.6,36.0), Ла-Манш(-2,50), Босфор(29.07,41.12), Дарданеллы(26.4,40.2), Керченский(36.6,45.3), Магелланов(-70.8,-53.2), Дрейка(-64,-59), Малаккский(100.8,2.5), Зондский(105.75,-6), Мозамбикский(41.5,-19), Баб-эль-Мандебский(43.35,12.6), Ормузский(56.45,26.55), Татарский(141.3,50), Лаперуза(142.1,45.75), Торресов(142.3,-10.5), Бассов(146.5,-39.8), Девисов(-56,66.5).")
        appendLine("• Заливы: Персидский(51.5,26.8), Бенгальский(88,15), Мексиканский(-90,25), Гудзонов(-85,59.5), Гвинейский(3,2), Бискайский(-4.5,45.5), Аденский(48,12.5), Финский(27,59.9), Большой Австралийский(130,-33.5), Карпентария(139,-14), Калифорнийский(-110.5,26.5).")
        appendLine("• Острова и полуострова: Гренландия(-42,72), Мадагаскар(46.8,-19.2), Великобритания(-2.5,54), Ирландия(-8,53.3), Исландия(-19,65), Новая Земля(56,74), Сахалин(142.8,50.5), Шри-Ланка(80.7,7.8), Суматра(101.5,0), Калимантан(114.5,0.5), Новая Гвинея(141,-5), Тасмания(146.6,-42), Новая Зеландия(172.5,-41.5), Куба(-79,22), Огненная Земля(-68.5,-54); п-ова Аравийский(45,23), Индостан(78.5,20), Индокитай(102,15), Скандинавский(15,63), Пиренейский(-4,40), Апеннинский(13.5,42.2), Кольский(36,67.5), Таймыр(100,74.5), Камчатка(160,56), Чукотский(-174,66), Крым(34.3,45.2), Сомали(47,8), Лабрадор(-64,55), Флорида(-81.5,28), Юкатан(-89,19.8), Антарктический(-63,-67.5).")
        appendLine("• Рельеф, воды, мысы, города: Джомолунгма/Эверест(86.93,27.99), Альпы(10,46.6), Кавказ(42.44,43.35), Уральские горы(59.5,60), Анды(-69.5,-20), Кордильеры(-118,48), Килиманджаро(37.35,-3.07), Байкал(108.15,53.5), Ладожское(31.5,60.85), Каспийское(50.6,41.8), Виктория(33,-1.2), Волга(46.5,52), Обь(69,62), Енисей(90,61), Лена(127,63), Нил(32.6,24), Амазонка(-60,-3.1), Миссисипи(-91,33), мыс Челюскин(104.28,77.72), м. Дежнёва(-169.65,66.08), м. Игольный(20,-34.83), м. Горн(-67.27,-55.98), м. Йорк(142.53,-10.69), ст. Восток(106.83,-78.46), Москва(37.62,55.75), СПб(30.31,59.93), Лондон(-0.13,51.51), Париж(2.35,48.86), Пекин(116.41,39.9), Токио(139.69,35.69), Каир(31.24,30.04), Вашингтон(-77.04,38.91), Бразилиа(-47.93,-15.79), Канберра(149.13,-35.28).")
    }
}
