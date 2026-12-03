package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object WalletComingSoonCopy {
    const val TITLE = "Your NeaRer Wallet"
    const val STATUS = "COMING SOON"
    const val HEADLINE = "A little more is on the way."
    const val MESSAGE = "We’re carefully preparing a new way to enjoy more of NeaRer. Your Wallet is taking shape behind the scenes, and we’ll let you know when it’s ready."
    const val FOOTNOTE = "For now, keep connecting, creating and sharing. The Wallet will open in a future update."
}

/**
 * A deliberately read-only holding screen. No balance, deposit, transfer,
 * purchase or withdrawal controls are exposed while Wallet is paused.
 */
@Composable
internal fun WalletComingSoonScreen(onBack: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Midnight
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(horizontal = 22.dp, vertical = 26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                color = Panel,
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, Gold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 30.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        "N",
                        color = Gold,
                        fontSize = 42.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        WalletComingSoonCopy.TITLE,
                        color = White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Surface(
                        color = Gold.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(50.dp)
                    ) {
                        Text(
                            WalletComingSoonCopy.STATUS,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            color = Gold,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.5.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        WalletComingSoonCopy.HEADLINE,
                        color = White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        WalletComingSoonCopy.MESSAGE,
                        color = Muted,
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        WalletComingSoonCopy.FOOTNOTE,
                        color = Gold,
                        fontSize = 11.sp,
                        lineHeight = 17.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(modifier = Modifier.height(22.dp))
            Button(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Gold,
                    contentColor = Midnight
                )
            ) {
                Text("Back to NeaRer", fontWeight = FontWeight.Bold)
            }
        }
    }
}
