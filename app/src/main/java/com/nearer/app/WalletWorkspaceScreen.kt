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
 * This screen can save/delete local payment drafts and payment requests only.
 * It cannot submit payments, create balances, notify another person, or mark a
 * transaction as settled. Recipient references are opaque local tokens, never
 * account numbers, card details, PINs, OTPs, or provider credentials.
 */
@Composable
internal fun WalletWorkspaceScreen(ownerId: String?, requesterPublicId: String?, onBack: () -> Unit) {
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
    var requestTargetId by remember(ownerId) { mutableStateOf("") }
    var requestAmountText by remember(ownerId) { mutableStateOf("") }
    var requestNote by remember(ownerId) { mutableStateOf("") }
    var paymentRequests by remember(ownerId) { mutableStateOf<List<WalletPaymentRequestDraft>>(emptyList()) }
    var isSavingRequest by remember(ownerId) { mutableStateOf(false) }

    fun refreshDrafts() {
        scope.launch {
            isLoading = true
            val result: Result<Pair<List<WalletPaymentRequestDraft>, List<WalletPaymentDraft>>> = if (ownerId == null) {
                Result.success(emptyList<WalletPaymentRequestDraft>() to emptyList())
            } else {
                withContext(Dispatchers.IO) {
                    runCatching {
                        val database = WalletLocalDatabase(context)
                        try {
                            database.listPaymentRequests(ownerId) to database.listDrafts(ownerId)
                        } finally {
                            database.close()
                        }
                    }
                }
            }
            if (latestOwnerId != ownerId) return@launch
            result.fold(
                onSuccess = {
                    paymentRequests = it.first
                    drafts = it.second
                    if (ownerId != null) feedback = null
                },
                onFailure = {
                    feedback = "We could not open your saved items. Nothing was changed."
                    feedbackIsError = true
                }
            )
            isLoading = false
        }
    }

    LaunchedEffect(ownerId) {
        refreshDrafts()
    }


    fun savePaymentRequest() {
        val currentOwner = ownerId ?: return
        val requesterId = NeaRerIdentity.normalize(requesterPublicId) ?: run {
            feedback = "Your NeaRer ID is not ready yet."
            feedbackIsError = true
            return
        }
        if (isSavingRequest) return
        val targetId = requestTargetId.trim().takeIf { it.isNotEmpty() }?.let(NeaRerIdentity::normalize)
        if (requestTargetId.isNotBlank() && targetId == null) {
            feedback = "Enter a valid NeaRer ID, or leave this blank."
            feedbackIsError = true
            return
        }
        isSavingRequest = true
        feedback = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val now = System.currentTimeMillis()
                    val request = WalletPaymentRequestDraft(
                        requestId = "request-" + UUID.randomUUID().toString(),
                        ownerId = currentOwner,
                        terms = WalletPaymentRequestTerms(
                            requesterPublicId = requesterId,
                            targetPublicId = targetId,
                            amount = requestAmountText.trim().takeIf { it.isNotEmpty() }?.let {
                                WalletMoney.parseDecimal(it, WalletCurrency.NGN)
                            },
                            currency = WalletCurrency.NGN,
                            note = requestNote.trim()
                        ),
                        createdAtEpochMillis = now,
                        expiresAtEpochMillis = Math.addExact(now, 7L * 24L * 60L * 60L * 1000L)
                    )
                    val database = WalletLocalDatabase(context)
                    try {
                        database.savePaymentRequest(request)
                        database.listPaymentRequests(currentOwner)
                    } finally { database.close() }
                }
            }
            if (latestOwnerId != currentOwner) return@launch
            result.fold(
                onSuccess = {
                    paymentRequests = it
                    requestTargetId = ""
                    requestAmountText = ""
                    requestNote = ""
                    feedback = "Request saved on this phone. It has NOT been sent. No money has moved."
                    feedbackIsError = false
                },
                onFailure = {
                    feedback = it.message ?: "The request could not be saved. Check the details."
                    feedbackIsError = true
                }
            )
            isSavingRequest = false
        }
    }

    fun deletePaymentRequest(requestId: String) {
        val currentOwner = ownerId ?: return
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val database = WalletLocalDatabase(context)
                    try {
                        database.deletePaymentRequest(currentOwner, requestId)
                        database.listPaymentRequests(currentOwner)
                    } finally { database.close() }
                }
            }
            if (latestOwnerId != currentOwner) return@launch
            result.onSuccess {
                paymentRequests = it
                feedback = "Saved request deleted. Nothing was sent."
                feedbackIsError = false
            }.onFailure {
                feedback = "We could not delete this request."
                feedbackIsError = true
            }
        }
    }

    fun saveOfflineDraft() {
        val currentOwner = ownerId ?: run {
            feedback = "Set up your NeaRer profile before saving."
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
                    val senderId = NeaRerIdentity.normalize(requesterPublicId)
                        ?: throw IllegalArgumentException("Your NeaRer ID is not ready yet.")
                    val recipientId = NeaRerIdentity.normalize(enteredRecipientReference)
                        ?: throw IllegalArgumentException("Enter a valid NeaRer ID.")
                    val terms = WalletDraftTerms(
                        recipientReference = recipientId,
                        amount = WalletMoney.parseDecimal(enteredAmountText, WalletCurrency.NGN),
                        fee = WalletMoney.ofMinorUnits(0L, WalletCurrency.NGN)
                    )
                    WalletInternalTransferIntent(
                        transferId = UUID.randomUUID().toString(),
                        senderNeaRerId = senderId,
                        recipientNeaRerId = recipientId,
                        amount = terms.amount,
                        fee = terms.fee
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
                    feedback = "Transfer details saved on this phone. They have NOT been sent; no money has moved."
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
                    feedback = "We could not delete this item. Your other items are safe."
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
                    "SEND TO A NEARER",
                    color = palette.Gold,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.9.sp
                )
                Text(
                    "Enter the other person’s NeaRer ID and amount. You can save the details now; sending is not connected yet.",
                    color = palette.TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
                OutlinedTextField(
                    value = recipientReference,
                    onValueChange = { recipientReference = it.take(20) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Recipient NeaRer ID") },
                    placeholder = { Text("Enter their NeaRer ID") }
                )
                Text(
                    "Check the ID carefully. A saved draft does not find or verify the person.",
                    color = palette.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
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
                    enabled = ownerId != null && requesterPublicId != null && !isSaving &&
                        NeaRerIdentity.normalize(recipientReference) != null && amountText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (isSaving) "Saving…" else "Save transfer details")
                }
                Text(
                    "Enter the amount in Nigerian naira (₦).",
                    color = palette.TextMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
                Text(
                    "For your safety, never enter bank details, card details, PINs, passwords, OTPs, BVN or NIN here.",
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
            color = palette.RaisedPanel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.Border)
        ) {
            Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("REQUEST MONEY", color = palette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                Text("Ask someone to pay you. This only saves a request on this phone.", color = palette.TextMuted, fontSize = 11.sp, lineHeight = 16.sp)
                OutlinedTextField(
                    value = requestTargetId,
                    onValueChange = { requestTargetId = it.take(20) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Their NeaRer ID (optional)") },
                    placeholder = { Text("Leave blank if anyone can respond") }
                )
                OutlinedTextField(
                    value = requestAmountText,
                    onValueChange = { requestAmountText = it.take(24) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Amount in naira (optional)") },
                    placeholder = { Text("Leave blank for any amount") }
                )
                OutlinedTextField(
                    value = requestNote,
                    onValueChange = { requestNote = it.take(WalletPaymentRequestTerms.MAX_NOTE_LENGTH) },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("What is it for? (optional)") },
                    minLines = 2
                )
                Button(
                    onClick = { savePaymentRequest() },
                    enabled = ownerId != null && requesterPublicId != null && !isSavingRequest &&
                        (requestTargetId.isBlank() || NeaRerIdentity.normalize(requestTargetId.trim()) != null),
                    modifier = Modifier.fillMaxWidth()
                ) { Text(if (isSavingRequest) "Saving…" else "Save request") }
                Text("Saved requests are NOT SENT. Request sharing is not connected yet.", color = palette.TextMuted, fontSize = 10.sp, lineHeight = 15.sp)
            }
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = palette.Panel,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, palette.Border)
        ) {
            Column(modifier = Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("YOUR REQUESTS · NOT SENT", color = palette.Gold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    Text(paymentRequests.size.toString(), color = palette.TextPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                if (paymentRequests.isEmpty()) {
                    Text("No saved requests yet.", color = palette.TextMuted, fontSize = 11.sp)
                } else {
                    paymentRequests.take(20).forEach { request ->
                        Surface(modifier = Modifier.fillMaxWidth(), color = palette.RaisedPanel, shape = RoundedCornerShape(12.dp)) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(request.terms.amount?.let { "₦" + it.toDecimalString() } ?: "Any amount", color = palette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                Text(request.terms.targetPublicId?.let { "For NeaRer ID: " + it } ?: "No person chosen yet", color = palette.TextMuted, fontSize = 10.sp)
                                if (request.terms.note.isNotBlank()) Text(request.terms.note, color = palette.TextMuted, fontSize = 11.sp)
                                Text(if (request.evaluate(System.currentTimeMillis()) == WalletPaymentRequestDecision.EXPIRED) "EXPIRED · NOT SENT" else "NOT SENT", color = palette.Gold, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { deletePaymentRequest(request.requestId) }, modifier = Modifier.align(Alignment.End)) {
                                    Text("Delete request", color = palette.Mint)
                                }
                            }
                        }
                    }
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
                        "Finish setting up your NeaRer profile first.",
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
                                    "For: ${draft.terms.recipientReference}",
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
            WalletCapabilityRow("Add money", "Add money from your bank or card when the approved payment service is connected.")
            WalletCapabilityRow("Send to a NeaRer", "Send to another verified NeaRer Wallet, after checking their ID and the amount.")
            WalletCapabilityRow("Receive from a NeaRer", "Money appears only after the other NeaRer Wallet transfer is confirmed.")
            WalletCapabilityRow("Request money", "Ask another NeaRer to pay you. Request sharing is not connected yet.")
            WalletCapabilityRow("Airtime and data", "Coming later.")
            WalletCapabilityRow("Pay bills", "Coming later.")
            WalletCapabilityRow("Save money", "Coming later.")
            WalletCapabilityRow("Business payments", "Coming later.")
            WalletCapabilityRow("Pay in NeaRer", "Use your balance for eligible NeaRer services.")
            WalletCapabilityRow("Withdraw to bank", "Not available. Your balance is for use inside NeaRer.")\n            WalletCapabilityRow("Game rewards", "Your game rewards will be shown separately from cash.")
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
