package com.finalexam.snapvocab.utils

import com.finalexam.snapvocab.data.local.entity.DeckEntity
import java.text.Normalizer

/**
 * Đích lưu của một từ: bộ thẻ có sẵn (deckId != null) hoặc bộ thẻ mới sẽ được tạo (deckId == null).
 */
data class AlbumTarget(
    val deckId: Int?,
    val name: String,
    val icon: String = DeckEntity.DEFAULT_ICON
) {
    val isNew: Boolean get() = deckId == null
    val display: String get() = "$icon  $name" + if (isNew) " (mới)" else ""
}

/**
 * Tự phân loại từ vựng vào bộ thẻ (album).
 * - Online: Gemini gợi ý tên album (ưu tiên album có sẵn).
 * - Offline: dùng bảng từ khóa bên dưới.
 * Sau đó [resolve] tìm bộ thẻ có sẵn trùng tên, nếu không có thì đề xuất tạo mới.
 */
object WordCategorizer {

    const val FALLBACK_ALBUM = "Đồ vật quanh tôi"

    private data class Category(val name: String, val icon: String, val words: Set<String>)

    private val CATEGORIES = listOf(
        Category(
            "Đồ điện tử", "💻", setOf(
                "laptop", "computer", "desktop computer", "phone", "mobile phone", "smartphone",
                "keyboard", "mouse", "monitor", "screen", "television", "tv", "remote control",
                "camera", "headphones", "earphones", "speaker", "charger", "cable", "fan",
                "electric fan", "tablet", "printer", "router", "gadget", "electronic device"
            )
        ),
        Category(
            "Nhà bếp & ăn uống", "🍜", setOf(
                "cup", "mug", "glass", "bottle", "plate", "bowl", "spoon", "fork", "knife",
                "chopsticks", "kettle", "pot", "pan", "food", "fruit", "coffee", "tea", "drink",
                "tableware", "dishware", "jar", "can", "refrigerator", "fridge", "microwave", "stove"
            )
        ),
        Category(
            "Nội thất", "🏠", setOf(
                "chair", "table", "desk", "sofa", "couch", "bed", "shelf", "bookcase", "cabinet",
                "drawer", "lamp", "curtain", "door", "window", "stairs", "mirror", "clock",
                "pillow", "cushion", "furniture", "carpet", "rug", "wardrobe"
            )
        ),
        Category(
            "Đồ dùng học tập", "📚", setOf(
                "book", "notebook", "pen", "pencil", "paper", "ruler", "eraser", "bag", "backpack",
                "scissors", "calculator", "marker", "stapler", "folder", "whiteboard", "textbook"
            )
        ),
        Category(
            "Quần áo & phụ kiện", "👕", setOf(
                "shirt", "t-shirt", "pants", "jeans", "shoe", "shoes", "sneakers", "hat", "cap",
                "glasses", "sunglasses", "watch", "jacket", "dress", "sock", "socks", "belt", "outerwear"
            )
        ),
        Category("Động vật", "🐶", setOf("dog", "cat", "bird", "fish", "pet", "animal", "insect")),
        Category(
            "Thiên nhiên", "🌿", setOf(
                "tree", "flower", "plant", "houseplant", "grass", "leaf", "sky", "cloud",
                "sea", "river", "mountain", "beach", "sun"
            )
        ),
        Category(
            "Phương tiện", "🚗", setOf(
                "car", "motorcycle", "motorbike", "bicycle", "bike", "bus", "truck", "vehicle", "wheel", "helmet"
            )
        ),
        Category(
            "Đồ cá nhân", "👜", setOf(
                "cigarette", "cigarette pack", "lighter", "wallet", "key", "keys", "umbrella",
                "towel", "toothbrush", "comb", "handbag", "purse", "mask"
            )
        )
    )

    /** Phân loại offline theo từ khóa. Trả về (tên album, icon) hoặc null nếu không biết */
    fun categoryOf(english: String): Pair<String, String>? {
        val word = english.trim().lowercase()
        val lastWord = word.substringAfterLast(' ')
        val category = CATEGORIES.firstOrNull { word in it.words } ?: CATEGORIES.firstOrNull { lastWord in it.words }
        return category?.let { it.name to it.icon }
    }

    fun iconFor(albumName: String): String =
        CATEGORIES.firstOrNull { normalize(it.name) == normalize(albumName) }?.icon ?: DeckEntity.DEFAULT_ICON

    /**
     * Tìm bộ thẻ có sẵn khớp với tên album gợi ý (không phân biệt hoa thường / dấu).
     * Không có thì trả về AlbumTarget mới (deckId = null).
     */
    fun resolve(suggestedName: String?, decks: List<DeckEntity>): AlbumTarget {
        val name = suggestedName?.trim().takeUnless { it.isNullOrEmpty() } ?: FALLBACK_ALBUM
        val key = normalize(name)
        val match = decks.firstOrNull { normalize(it.name) == key }
            ?: decks.firstOrNull { normalize(it.name).contains(key) || key.contains(normalize(it.name)) }
        return if (match != null) {
            AlbumTarget(match.id, match.name, match.icon)
        } else {
            AlbumTarget(null, name, iconFor(name))
        }
    }

    /** Bỏ dấu tiếng Việt + chữ thường để so sánh tên */
    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase().trim(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace('đ', 'd')
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
