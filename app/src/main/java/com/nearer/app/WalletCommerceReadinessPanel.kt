package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Explains the planned Wallet commerce experience without pretending that
 * checkout, entitlements, creator earnings or payouts are live.
 *
 * This panel is deliberately read-only. A purchase button must not be shown
 * until an authorised Wallet service can quote, debit, issue a receipt and
 * return a server-issued entitlement.
 */
@Composable
internal fun WalletCommerceReadinessPanel() {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            "BUY EXTRA TOOLS IN NEARER",
            color = NeaRerPalette.Gold,
            fontSize = 10.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 1.1.sp
        )

        WalletCommerceInfoCard(
            title = "How buying a tool will work",
            body = "1. Choose a feature, such as a Studio editing tool.\n" +
                "2. NeaRer shows the full price and whether it is a one-time or monthly payment.\n" +
                "3. Review and confirm. The Wallet service checks your balance and records the payment.\n" +
                "4. NeaRer unlocks the feature only after it receives a confirmed receipt."
        )
        WalletCommerceInfoCard(
            title = "Pay once or every month",
            body = "A one-time purchase gives the access described on its product page. " +
                "A monthly feature shows its renewal date and cancellation terms before you agree. " +
                "NeaRer must never renew a plan silently."
        )
        WalletCommerceInfoCard(
            title = "Money you earn as a creator",
            body = "You earn from NeaRer's eligible share of completed feature sales—not from " +
                "customers adding money to their wallets or sending money to one another. " +
                "Refunds, payment fees, taxes and any agreed content-owner share are shown separately."
        )
        WalletCommerceInfoCard(
            title = "Getting your earnings",
            body = "Your eligible creator earnings will be shown separately from customer wallet " +
                "balances. Bank payout will be enabled only after the approved payout arrangement, " +
                "business verification and payment checks are ready."
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = NeaRerPalette.RaisedPanel,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Border)
        ) {
            Row(
                modifier = Modifier.padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        "Buying tools and paying creators are not ready yet",
                        color = NeaRerPalette.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "This page explains how it should work later. You cannot pay or take out earnings here yet.",
                        color = NeaRerPalette.TextMuted,
                        fontSize = 10.sp,
                        lineHeight = 15.sp
                    )
                }
                Text(
                    "BEING PREPARED",
                    color = NeaRerPalette.Gold,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
private fun WalletCommerceInfoCard(title: String, body: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Text(
                title,
                color = NeaRerPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                body,
                color = NeaRerPalette.TextMuted,
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
        }
    }
}
