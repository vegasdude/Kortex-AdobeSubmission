package test1.example.finalapp.utils

import android.content.Context
import android.graphics.Typeface

// Manages all the fonts - both system and custom ones from assets
object FontManager {
    private val fontCache = mutableMapOf<String, Typeface>()

    // System fonts that are always available
    private val systemFonts = listOf(
        "Default",
        "Sans Serif",
        "Sans Serif Light",
        "Sans Serif Thin",
        "Sans Serif Condensed",
        "Sans Serif Medium",
        "Sans Serif Black",
        "Serif",
        "Monospace",
        "Cursive",
        "Casual"
    )

    // Get list of all available fonts (system + custom from assets)
    fun getAvailableFonts(context: Context): List<String> {
        return try {
            val customFonts = mutableListOf<String>()
            val fontAssets = context.assets.list("fonts")

            if (fontAssets != null && fontAssets.isNotEmpty()) {
                customFonts.addAll(
                    fontAssets.filter {
                        it.endsWith(".ttf") || it.endsWith(".otf")
                    }.map {
                        it.substringBeforeLast(".")
                    }
                )
            }

            // Mix system and custom fonts together
            val allFonts = mutableListOf<String>()
            allFonts.addAll(systemFonts)
            allFonts.addAll(customFonts)

            allFonts.distinct()
        } catch (e: Exception) {
            e.printStackTrace()
            // Just give them system fonts if something breaks
            systemFonts
        }
    }

    // Load the actual Typeface for a given font name

    fun getTypeface(context: Context, fontName: String?): Typeface {
        if (fontName == null || fontName == "Default") {
            return Typeface.DEFAULT
        }

        // Check cache first
        fontCache[fontName]?.let { return it }

        // Try to load system fonts first (they're free and don't require files)
        return try {
            when (fontName) {
                "Sans Serif" -> Typeface.SANS_SERIF
                "Sans Serif Light" -> Typeface.create("sans-serif-light", Typeface.NORMAL)
                "Sans Serif Thin" -> Typeface.create("sans-serif-thin", Typeface.NORMAL)
                "Sans Serif Condensed" -> Typeface.create("sans-serif-condensed", Typeface.NORMAL)
                "Sans Serif Medium" -> Typeface.create("sans-serif-medium", Typeface.NORMAL)
                "Sans Serif Black" -> Typeface.create("sans-serif-black", Typeface.NORMAL)
                "Serif" -> Typeface.SERIF
                "Monospace" -> Typeface.MONOSPACE
                "Cursive" -> Typeface.create("cursive", Typeface.NORMAL)
                "Casual" -> Typeface.create("casual", Typeface.NORMAL)
                else -> {
                    // Try to load from assets/fonts/
                    val typeface = Typeface.createFromAsset(
                        context.assets,
                        "fonts/$fontName.ttf"
                    )
                    fontCache[fontName] = typeface
                    typeface
                }
            }
        } catch (e: Exception) {
            try {
                // Try .otf extension
                val typeface = Typeface.createFromAsset(
                    context.assets,
                    "fonts/$fontName.otf"
                )
                fontCache[fontName] = typeface
                typeface
            } catch (e2: Exception) {
                e2.printStackTrace()
                // Fallback to default
                Typeface.DEFAULT
            }
        }
    }

    /**
     * Clear the font cache
     */
    fun clearCache() {
        fontCache.clear()
    }
}

