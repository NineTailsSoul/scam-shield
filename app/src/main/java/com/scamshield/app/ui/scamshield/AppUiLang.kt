package com.scamshield.app.ui.scamshield

import androidx.compose.runtime.mutableStateOf

object AppUiLang {
    val isHindi = mutableStateOf(false)

    fun t(en: String, hi: String): String = if (isHindi.value) hi else en
}
