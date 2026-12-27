package com.phoneuse.ui.cards

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.phoneuse.cards.CardAction
import com.phoneuse.cards.CardActions
import com.phoneuse.cards.PlacesCard

/** AgentSetu does not expose upstream map cards. Retain a text-only fallback for
 * the dormant upstream result screen; no embedded tile fetches or map SDK. */
@Composable
fun PlacesCardView(card: PlacesCard, onAction: (CardAction) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(card.title)
        card.items.forEach { place ->
            Text(place.name)
            place.address?.takeIf { it.isNotBlank() }?.let { Text(it) }
            CardActions.forPlace(place).forEach { action ->
                TextButton(onClick = { onAction(action) }) {
                    Text(if (action is CardAction.Dial) "Call" else "Open directions")
                }
            }
        }
    }
}
