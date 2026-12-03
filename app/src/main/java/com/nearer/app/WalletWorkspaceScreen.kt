package com.nearer.app

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.UUID

/**
 * Offline-first Wallet workspace.
 *
 * The only locally actionable money-related operation is creating or deleting an
 * unsent draft. This screen cannot submit payments, create balances, or mark a
 * transaction as settled. Recipient references are opaque local tokens, never
 * account numbers, card details, PINs, OTPs, or provider credentials.
 */
@Composable
internal fun WalletWorkspaceScreen(ownerId: String?, onBack: () -> Unit) {
    val palette = NeaRerPalette
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOwnerId by rememberUpdatedState(ownerId)
    var drafts by remember(ownerId) { mutableStateOf<List<WalletPaymentDraft>>(emptyList()) }
    var isLoading by remember(ownerId) { mutableStateOf(true) }
    var isSaving by remember(ownerId) { mutableStateOf(false) }
    var recipientReference by remember(ownerId) { mutableStateOf("") }
    var amountText by remember(ownerId) { mutableStateOf("") }
    var feedback by remember(ownerId) { mutableStateOf<String?>(null) }
    var feedbackIsError by remember(ownerId) { mutableStateOf(false) }

    fun refreshDrafts() {
        scope.launch {
            isLoading = true
            val result: Result<List<WalletPaymentDraft>> = if (ownerId == null) {
                Result.success(emptyList())
            } else {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val database = WalletLocalDatabase(context)
                        try {
                            database.listDrafts(ownerId)
                        } finally {
                            database.close()
                        }
                    }
                }
            }
            if (latestOwnerId != ownerId) return@launch
            result.fold(
                onSuccess = {
                    drafts = it
                    if (ownerId != null) feedback = null
                },
                onFailure = {
                    feedback = "Your local drafts could not be opened. Your saved records have not been changed."
                    feedbackIsError = true
                }
            )
            isLoading = false
        }
    }

    LaunchedEffect(ownerId) {
        refreshDrafts()
    }

    fun saveOfflineDraft() {
        val currentOwner = ownerId ?: run {
            feedback = "Your NeaRer profile is not ready. Set up your profile before saving a Wallet draft."
            feedbackIsError = true
            return
        }
        if (isSaving) return
        isSaving = true
        feedback = null
        val enteredRecipientReference = recipientReference.trim()
        val enteredAmountText = amountText
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val now = System.currentTimeMillis()
                    val terms = WalletDraftTerms(
                        recipientReference = enteredRecipientReference,
                        amount = WalletMoney.parseDecimal(enteredAmountText, WalletCurrency.NGN),
                        fee = WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN)
                    )
                    val draft = WalletPaymentDraft(
                        draftId = UUID.randomUUID().toString(),
                        ownerId = currentOwner,
                        terms = terms,
                        createdAtEpochMillis = now,
                        expiresAtEpochMillis = Math.addExact(now, 24L * 60L * 60L * 1000L)
                    )
                    val database = WalletLocalDatabase(context)
                    try {
                        database.saveDraft(draft)
                        database.listDrafts(currentOwner)
                    } finally {
                        database.close()
                    }
                }
            }
            if (latestOwnerId != currentOwner) return@launch
            result.fold(
                onSuccess = {
                    drafts = it
                    recipientReference = ""
                    amountText = ""
                    feedback = "Draft saved on this device. It has NOT been sent and no money has moved."
                    feedbackIsError = false
                },
                onFailure = {
                    feedback = it.message ?: "The draft could not be saved. Check the recipient reference and amount."
                    feedbackIsError = true
                }
            )
            isSaving = false
        }
    }

    fun deleteOfflineDraft(draftId: String) {
        val currentOwner = ownerId ?: return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val database = WalletLocalDatabase(context)
                    try {
                        database.deleteDraft(currentOwner, draftId)
                        database.listDrafts(currentOwner)
                    } finally {
                        database.close()
                    }
                }
            }
            if (latestOwnerId != currentOwner) return@launch
            result.fold(
                onSuccess = {
                    drafts = it
                    feedback = "Local draft deleted. No payment was sent."
                    feedbackIsError = false
                },
                onFailure = {
                    feedback = "The draft could not be deleted. Your other Wallet records were left untouched."
                    feedbackIsError = true
                }
            )
        }
    }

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
                    "WALLET",
                    color = NeaRerPalette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                )
                Text(
                    "Your money",
                    color = NeaRerPalette.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            TextButton(onClick = onBack) {
                Text("Back", color = NeaRerPalette.Mint)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = NeaRerPalette.Panel,
            shape = RoundedCornerShape(22.dp),
            border = BorderStroke(1.dp, NeaRerPalette.Border)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Text(
                    "YOUR BALANCE",
                    color = NeaRerPalette.TextMuted,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Text(
                    "Not ready yet",
                    color = palette.TextPrimary,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Wallet payments are not ready yet. No money is being held or moved.",
                    color = palette.TextMuted,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Surface(
                    color = NeaRerPalette.RaisedPanel,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        "NOT READY YET",
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        color = palette.Gold,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.7.sp
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.RaisedPanel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.Border)
        ) {
            Column(
                modifier = Modifier.padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "SAVE FOR LATER",
                    color = palette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp
                )
                Text(
                    "Save these details on this phone. Nothing is sent and no money moves.",
                    color = palette.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                OutlinedTextField(
                    value = recipientReference,
                    onValueChange = { recipientReference = it.take(129) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Recipient code") },
                    placeholder = { Text("Enter recipient code") }
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.take(24) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Amount (NGN)") },
                    placeholder = { Text("0.00") }
                )
                Button(
                    onClick = { saveOfflineDraft() },
                    enabled = ownerId != null && !isSaving &&
                        recipientReference.isNotBlank() && amountText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isSaving) "Saving draft…" else "Save on this phone")
                }
                Text(
                    "This draft form is NGN-only. USD, GBP and EUR are domain groundwork, not enabled payment rails.",
                    color = palette.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
                Text(
                    "Selected draft fields are encrypted with an Android Keystore key. This is not whole-database encryption. Use only an opaque reference; never enter bank/card details, PINs, OTPs, passwords or sensitive identity data.",
                    color = palette.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
                if (feedback != null) {
                    Text(
                        feedback!!,
                        color = if (feedbackIsError) palette.Gold else palette.Mint,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                }
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.Panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.Border)
        ) {
            Column(
                modifier = Modifier.padding(15.dp),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "SAVED ITEMS · NOT SENT",
                        color = palette.Gold,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.9.sp
                    )
                    Text(
                        drafts.size.toString(),
                        color = palette.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                when {
                    ownerId == null -> Text(
                        "Your NeaRer profile identity is not ready on this device.",
                        color = palette.TextMuted,
                        fontSize = 11.sp
                    )
                    isLoading -> Text("Loading local drafts…", color = palette.TextMuted, fontSize = 11.sp)
                    drafts.isEmpty() -> Text(
                        "Nothing saved yet. Anything saved here stays on this phone and is not sent.",
                        color = palette.TextMuted,
                        fontSize = 11.sp,
                        lineHeight = 16.sp
                    )
                    else -> drafts.take(20).forEach { draft ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = palette.RaisedPanel,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "NGN ${draft.terms.amount.toDecimalString()}",
                                    color = palette.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Recipient reference: ${draft.terms.recipientReference}",
                                    color = palette.TextMuted,
                                    fontSize = 10.sp
                                )
                                Text(
                                    if (draft.expiresAtEpochMillis <= System.currentTimeMillis()) "EXPIRED · not sent" else "UNSENT · expires ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(draft.expiresAtEpochMillis))}",
                                    color = palette.Gold,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                TextButton(
                                    onClick = { deleteOfflineDraft(draft.draftId) },
                                    modifier = Modifier.align(Alignment.End)
                                ) {
                                    Text("Delete draft", color = palette.Mint)
                                }
                            }
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text(
                "MORE WALLET SERVICES",
                color = palette.Gold,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.1.sp
            )
            WalletCapabilityRow("Add money", "Not available yet.")
            WalletCapabilityRow("Send money", "Check the person and amount before any future payment.")
            WalletCapabilityRow("Receive money", "Money will show here only after it is confirmed.")
            WalletCapabilityRow("Request money", "Ask someone to pay you. They must check and confirm it themselves.")
            WalletCapabilityRow("Airtime and data", "Coming later.")
            WalletCapabilityRow("Pay bills", "Coming later.")
            WalletCapabilityRow("Save money", "Coming later.")
            WalletCapabilityRow("Business payments", "Coming later.")
            WalletCapabilityRow("Pay in NeaRer", "Coming later.")
            WalletCapabilityRow("Game rewards", "Your game rewards will be shown separately from cash.")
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
                    "YOUR ACTIVITY",
                    color = palette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    "No payments yet.",
                    color = palette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Only confirmed payments will appear here. Saved items are not payments.",
                    color = palette.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
            }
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
                    "YOUR REWARDS",
                    color = palette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    "Points are not money.",
                    color = palette.TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Game points and rewards are kept separate from your cash balance.",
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
                "You can open Wallet without internet. Sending or receiving money will only work when approved payment services are ready and connected.",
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
    description: String
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = NeaRerPalette.Panel,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, NeaRerPalette.Border)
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
                Text(title, color = NeaRerPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Text(description, color = NeaRerPalette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
            }
            Text(
                "SOON",
                color = NeaRerPalette.Gold,
                fontSize = 9.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}
