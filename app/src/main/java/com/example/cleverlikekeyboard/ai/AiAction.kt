package com.example.cleverlikekeyboard.ai

enum class AiAction(val display: String, val instruction: String) {
    REWRITE("Rewrite", "Rewrite the text to be clearer and more natural."),
    SHORTEN("Shorten", "Shorten the text while preserving meaning."),
    EXPAND("Expand", "Expand the text with a bit more detail."),
    FIX_GRAMMAR("Fix", "Fix grammar and spelling while keeping the same meaning."),
    TRANSLATE_EN("Translate", "Translate the text into natural English.");

    companion object {
        fun fromMenuId(id: Int): AiAction? = when (id) {
            1 -> REWRITE
            2 -> SHORTEN
            3 -> EXPAND
            4 -> FIX_GRAMMAR
            5 -> TRANSLATE_EN
            else -> null
        }
    }
}
