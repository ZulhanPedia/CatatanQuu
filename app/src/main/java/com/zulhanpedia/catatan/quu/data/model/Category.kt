package com.zulhanpedia.catatan.quu.data.model

data class NoteCategory(
    val name: String,
    val colorHex: String,
    val bgTintHex: String
)

object CategoryCatalog {
    val ALL = listOf(
        NoteCategory("Pribadi", "#2563EB", "#EFF6FF"),
        NoteCategory("Kerja", "#0284C7", "#F0F9FF"),
        NoteCategory("Kuliah", "#4F46E5", "#EEF2FF"),
        NoteCategory("Belanja", "#059669", "#ECFDF5"),
        NoteCategory("Ide", "#D97706", "#FFFBEB"),
        NoteCategory("Keuangan", "#DC2626", "#FEF2F2")
    )

    fun colorFor(name: String): String {
        return ALL.firstOrNull { it.name.equals(name, ignoreCase = true) }?.colorHex ?: "#2563EB"
    }
}
