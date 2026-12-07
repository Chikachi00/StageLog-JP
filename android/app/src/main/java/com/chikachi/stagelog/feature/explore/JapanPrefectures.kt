package com.chikachi.stagelog.feature.explore

import kotlin.math.hypot

data class JapanPrefecture(
    val code: String,
    val nameJa: String,
    val nameZh: String,
    val nameEn: String,
    val col: Int, // 0..13
    val row: Int, // 0..11
    val lat: Double,
    val lon: Double,
    val keywords: List<String> = emptyList(),
)

object JapanPrefectureCatalog {
    // Classic 14x12 Japanese tile cartogram (カラム地図) covering all 47 prefectures cleanly
    val all: List<JapanPrefecture> = listOf(
        // Hokkaido (top-right)
        JapanPrefecture("JP-01", "北海道", "北海道", "Hokkaido", 12, 0, 43.06, 141.35, listOf("sapporo", "札幌", "真駒内", "hakodate", "asahikawa")),

        // Tohoku
        JapanPrefecture("JP-02", "青森", "青森", "Aomori", 12, 2, 40.82, 140.74, listOf("aomori")),
        JapanPrefecture("JP-05", "秋田", "秋田", "Akita", 11, 3, 39.72, 140.10, listOf("akita")),
        JapanPrefecture("JP-03", "岩手", "岩手", "Iwate", 12, 3, 39.70, 141.15, listOf("iwate", "morioka", "盛岡")),
        JapanPrefecture("JP-06", "山形", "山形", "Yamagata", 11, 4, 38.24, 140.36, listOf("yamagata")),
        JapanPrefecture("JP-04", "宮城", "宫城", "Miyagi", 12, 4, 38.27, 140.87, listOf("miyagi", "sendai", "仙台")),
        JapanPrefecture("JP-07", "福島", "福岛", "Fukushima", 12, 5, 37.75, 140.47, listOf("fukushima", "koriyama", "郡山")),

        // Kanto
        JapanPrefecture("JP-10", "群馬", "群马", "Gunma", 10, 6, 36.39, 139.06, listOf("gunma", "takasaki", "高崎")),
        JapanPrefecture("JP-09", "栃木", "栃木", "Tochigi", 11, 6, 36.57, 139.88, listOf("tochigi", "utsunomiya", "宇都宮")),
        JapanPrefecture("JP-08", "茨城", "茨城", "Ibaraki", 12, 6, 36.34, 140.45, listOf("ibaraki", "mito", "水戸")),
        JapanPrefecture("JP-11", "埼玉", "埼玉", "Saitama", 10, 7, 35.86, 139.65, listOf("saitama", "tokorozawa", "所沢", "所泽", "大宮", "omiya", "belluna", "さいたま")),
        JapanPrefecture("JP-13", "東京", "东京", "Tokyo", 11, 7, 35.68, 139.76, listOf("tokyo", "shinjuku", "shibuya", "odaiba", "ariake", "roppongi", "tachikawa", "新宿", "渋谷", "涩谷", "池袋", "台场", "有明", "品川", "立川", "羽田")),
        JapanPrefecture("JP-12", "千葉", "千叶", "Chiba", 12, 7, 35.61, 140.12, listOf("chiba", "makuhari", "funabashi", "幕張", "幕张", "船橋", "舞浜", "浦安")),
        JapanPrefecture("JP-14", "神奈川", "神奈川", "Kanagawa", 11, 8, 35.45, 139.64, listOf("kanagawa", "yokohama", "kawasaki", "横浜", "横滨", "川崎", "みなとみらい")),

        // Chubu
        JapanPrefecture("JP-15", "新潟", "新泻", "Niigata", 10, 5, 37.90, 139.02, listOf("niigata")),
        JapanPrefecture("JP-16", "富山", "富山", "Toyama", 9, 5, 36.70, 137.21, listOf("toyama")),
        JapanPrefecture("JP-17", "石川", "石川", "Ishikawa", 8, 5, 36.59, 136.63, listOf("ishikawa", "kanazawa", "金沢", "金泽")),
        JapanPrefecture("JP-18", "福井", "福井", "Fukui", 8, 6, 36.07, 136.22, listOf("fukui")),
        JapanPrefecture("JP-20", "長野", "长野", "Nagano", 9, 6, 36.65, 138.18, listOf("nagano", "matsumoto", "松本")),
        JapanPrefecture("JP-19", "山梨", "山梨", "Yamanashi", 10, 8, 35.66, 138.57, listOf("yamanashi", "kofu", "甲府", "富士急", "河口湖")),
        JapanPrefecture("JP-21", "岐阜", "岐阜", "Gifu", 8, 7, 35.39, 136.72, listOf("gifu")),
        JapanPrefecture("JP-22", "静岡", "静冈", "Shizuoka", 9, 8, 34.98, 138.38, listOf("shizuoka", "numazu", "hamamatsu", "沼津", "浜松", "エコパ")),
        JapanPrefecture("JP-23", "愛知", "爱知", "Aichi", 8, 8, 35.18, 136.91, listOf("aichi", "nagoya", "名古屋", "常滑", "tokoname", "豊田")),

        // Kansai
        JapanPrefecture("JP-25", "滋賀", "滋贺", "Shiga", 7, 7, 35.00, 135.87, listOf("shiga", "otsu", "大津")),
        JapanPrefecture("JP-26", "京都", "京都", "Kyoto", 6, 7, 35.01, 135.77, listOf("kyoto", "京都")),
        JapanPrefecture("JP-28", "兵庫", "兵库", "Hyogo", 5, 7, 34.69, 135.18, listOf("hyogo", "kobe", "神戸", "神户", "西宮", "甲子園")),
        JapanPrefecture("JP-27", "大阪", "大阪", "Osaka", 6, 8, 34.69, 135.50, listOf("osaka", "namba", "umeda", "難波", "梅田", "京セラ", "桜島")),
        JapanPrefecture("JP-29", "奈良", "奈良", "Nara", 7, 8, 34.69, 135.83, listOf("nara")),
        JapanPrefecture("JP-24", "三重", "三重", "Mie", 8, 9, 34.73, 136.51, listOf("mie", "tsu", "鈴鹿")),
        JapanPrefecture("JP-30", "和歌山", "和歌山", "Wakayama", 6, 9, 34.23, 135.17, listOf("wakayama")),

        // Chugoku
        JapanPrefecture("JP-31", "鳥取", "鸟取", "Tottori", 4, 7, 35.50, 134.24, listOf("tottori")),
        JapanPrefecture("JP-32", "島根", "岛根", "Shimane", 3, 7, 35.47, 133.05, listOf("shimane", "matsue", "松江")),
        JapanPrefecture("JP-33", "岡山", "冈山", "Okayama", 4, 8, 34.66, 133.93, listOf("okayama")),
        JapanPrefecture("JP-34", "広島", "广岛", "Hiroshima", 3, 8, 34.40, 132.46, listOf("hiroshima", "広島", "广岛")),
        JapanPrefecture("JP-35", "山口", "山口", "Yamaguchi", 2, 8, 34.19, 131.47, listOf("yamaguchi")),

        // Shikoku
        JapanPrefecture("JP-37", "香川", "香川", "Kagawa", 4, 9, 34.34, 134.04, listOf("kagawa", "takamatsu", "高松")),
        JapanPrefecture("JP-36", "徳島", "德岛", "Tokushima", 5, 9, 34.07, 134.56, listOf("tokushima")),
        JapanPrefecture("JP-38", "愛媛", "爱媛", "Ehime", 3, 9, 33.84, 132.77, listOf("ehime", "matsuyama", "松山")),
        JapanPrefecture("JP-39", "高知", "高知", "Kochi", 4, 10, 33.56, 133.53, listOf("kochi")),

        // Kyushu & Okinawa
        JapanPrefecture("JP-40", "福岡", "福冈", "Fukuoka", 1, 7, 33.61, 130.42, listOf("fukuoka", "hakata", "博多", "北九州", "kitakyushu", "paypay")),
        JapanPrefecture("JP-41", "佐賀", "佐贺", "Saga", 0, 7, 33.25, 130.30, listOf("saga")),
        JapanPrefecture("JP-42", "長崎", "长崎", "Nagasaki", 0, 8, 32.75, 129.87, listOf("nagasaki")),
        JapanPrefecture("JP-44", "大分", "大分", "Oita", 1, 8, 33.24, 131.61, listOf("oita", "beppu", "別府")),
        JapanPrefecture("JP-43", "熊本", "熊本", "Kumamoto", 1, 9, 32.79, 130.74, listOf("kumamoto")),
        JapanPrefecture("JP-45", "宮崎", "宫崎", "Miyazaki", 1, 10, 31.91, 131.42, listOf("miyazaki")),
        JapanPrefecture("JP-46", "鹿児島", "鹿儿岛", "Kagoshima", 0, 10, 31.56, 130.56, listOf("kagoshima")),
        JapanPrefecture("JP-47", "沖縄", "冲绳", "Okinawa", 0, 11, 26.21, 127.68, listOf("okinawa", "naha", "那覇", "那霸")),
    )

    val byCode: Map<String, JapanPrefecture> = all.associateBy { it.code }

    fun resolvePrefectureCode(
        city: String,
        prefecture: String?,
        country: String,
        lat: Double?,
        lon: Double?,
    ): String? {
        val combined = listOfNotNull(prefecture, city).joinToString(" ").lowercase()
        if (combined.isNotBlank()) {
            all.firstOrNull { pref ->
                combined.contains(pref.nameJa.lowercase()) ||
                    combined.contains(pref.nameZh.lowercase()) ||
                    combined.contains(pref.nameEn.lowercase()) ||
                    pref.keywords.any { kw -> combined.contains(kw) }
            }?.let { return it.code }
        }

        // Only fall back to nearest Japanese prefecture if coordinates are inside Japan bounds
        if (lat != null && lon != null && lat in 24.0..46.0 && lon in 122.5..146.5) {
            val isJapanCountry = country.isBlank() ||
                country.contains("japan", ignoreCase = true) ||
                country.contains("日本")
            if (isJapanCountry) {
                return all.minByOrNull { hypot(it.lat - lat, it.lon - lon) }?.code
            }
        }
        return null
    }
}
