package com.scamshield.app.ui.history

import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.scamshield.app.Events
import com.scamshield.app.G
import com.scamshield.app.R
import com.scamshield.app.db.SpamTable
import com.scamshield.app.def.Def.RESULT_BLOCKED_BY_SPAM_DB
import com.scamshield.app.ui.M
import com.scamshield.app.ui.history.HistoryOptions.showHistoryIndicator
import com.scamshield.app.ui.widgets.ResIcon
import com.scamshield.app.ui.widgets.RowVCenterSpaced
import com.scamshield.app.util.spf

data class Indicator(
    val type: Int,
    val priority: Int,
)

typealias Indicators = List<Indicator>

@Composable
fun IndicatorIcons(indicators: Indicators) {
    val C = G.palette

    RowVCenterSpaced(2) {
        indicators.forEach { indicator ->
            if (indicator.type == RESULT_BLOCKED_BY_SPAM_DB) {
                ResIcon(
                    iconId = R.drawable.ic_db,
                    color = C.error,
                    modifier = M.size(16.dp),
                )
            }
        }
    }
}

@Composable
fun IndicatorsWrapper(
    vm: HistoryViewModel,
    content: @Composable (
            (number: String, cnap: String?, smsContent: String?, simSlot: Int?) -> Indicators,
            Boolean,
    ) -> Unit,
) {
    val ctx = LocalContext.current
    var onRefresh by remember { mutableStateOf(false) }

    Events.spamDbUpdated.Listen {
        onRefresh = !onRefresh
    }

    fun check(number: String, cnap: String?, smsContent: String?, simSlot: Int?): Indicators {
        if (!showHistoryIndicator.value) return emptyList()
        return buildList {
            if (SpamTable.findByNumber(ctx, number) != null) {
                add(Indicator(type = RESULT_BLOCKED_BY_SPAM_DB, priority = spf.SpamDB(ctx).priority))
            }
        }
    }

    content(::check, onRefresh)
}
