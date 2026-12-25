@file:OptIn(ExperimentalMaterial3Api::class)

package com.scamshield.app.ui.setting.misc

import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import com.scamshield.app.BuildConfig
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.ui.widgets.FileChooser
import com.scamshield.app.ui.widgets.GreyLabel
import com.scamshield.app.ui.widgets.HtmlText
import com.scamshield.app.ui.widgets.InitFile
import com.scamshield.app.ui.widgets.MIME_TEXT
import com.scamshield.app.ui.widgets.PopupDialog
import com.scamshield.app.ui.widgets.Str
import com.scamshield.app.ui.widgets.StrokeButton
import com.scamshield.app.util.FileUtils.writeDataToUri

const val REPO = "https://github.com/aj3423/SpamBlocker"


@Composable
fun About() {
    val C = G.palette
    val ctx = LocalContext.current

    val popupTrigger = rememberSaveable { mutableStateOf(false) }

    if (popupTrigger.value) {
        PopupDialog(
            trigger = popupTrigger,
            content = {

                val msg =
                    "${ctx.resources.getString(R.string.version)}:<br>&emsp;${BuildConfig.VERSION_NAME}<br><br>" +
                            "${ctx.resources.getString(R.string.source_code)}:<br>&emsp;<a href=\"$REPO\">$REPO</a><br>"

                HtmlText(html = msg)
            }
        )
    }

    StrokeButton(
        label = Str(R.string.about),
        color = C.infoBlue,
        onClick = {
            popupTrigger.value = true
        },
        onLongClick = {
            FileChooser.popupWrite(
                init = InitFile(
                    filename = "SpamBlocker.log",
                    mimeType = MIME_TEXT,
                ),
                onResult = { uri ->
                    uri?.let{
                        writeDataToUri(ctx, uri, Logcat.collect().toByteArray())
                    }
                }
            )
        }
    )
}

@Composable
fun VersionSummary() {
    GreyLabel("v${BuildConfig.VERSION_NAME}")
}