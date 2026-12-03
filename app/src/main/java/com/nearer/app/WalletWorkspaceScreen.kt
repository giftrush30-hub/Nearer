package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * First NeaRer Wallet workspace shell.
 *
 * It intentionally displays no invented balance, demo transaction or working
 * payment action. Live-money features remain unavailable until the operating
 * entity, licensed partner, backend controls and regulatory approvals are ready.
 */
@Composable
internal fun WalletWorkspaceScreen(onBack: () -> Unit) {
    val palette = NeaRerPalette

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    "NEARER WALLET",
                    color = palette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                )
                Text(
                    "Your money space",
                    color = palette.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(onClick = onBack) {
                Text("Back", color = palette.Mint)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.Panel,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, palette.Border)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    "WALLET BALANCE",
                    color = palette.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Text(
                    "Not available yet",
                    color = palette.TextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "A verified wallet account and approved payment connection are not active. NeaRer will never invent a balance or show an unconfirmed payment as completed.",
                    color = palette.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Surface(
                    color = palette.RaisedPanel,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "FOUNDATION IN DEVELOPMENT",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        color = palette.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(
                "PAYMENTS AND SERVICES",
                color = palette.Gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.1.sp
            )
            WalletCapabilityRow("Add money", "Fund a verified wallet through an approved provider.", palette)
            WalletCapabilityRow("Send and receive", "Move money only after secure account and recipient verification.", palette)
            WalletCapabilityRow("Airtime and bills", "Pay supported Nigerian services after provider approval.", palette)
            WalletCapabilityRow("Savings", "Future savings products require a suitable licensed partner.", palette)
            WalletCapabilityRow("Business payments", "Separate customer payments, seller proceeds and refunds.", palette)
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.Panel,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, palette.Border)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Text(
                    "YOUR NEARER REWARDS",
                    color = palette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    "Points stay separate from real money.",
                    color = palette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Game points, loyalty rewards and departmental credits will not be presented as naira or treated as spendable bank funds.",
                    color = palette.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.RaisedPanel,
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                "Offline access: this Wallet area can open without internet. Actual deposits, transfers, bills and settlement will require a verified online connection when those services are approved and enabled.",
                modifier = Modifier.padding(15.dp),
                color = palette.TextPrimary,
                fontSize = 11.sp,
                lineHeight = 17.sp
            )
        }
    }
}

@Composable
private fun WalletCapabilityRow(
    title: String,
    description: String,
    palette: NeaRerPalette
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = palette.Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.Border)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(title, color = palette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(description, color = palette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
            }
            Text(
                "SOON",
                color = palette.Gold,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
