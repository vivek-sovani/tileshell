package com.tileshell.feature.livetiles.money

import com.tileshell.core.design.hubBackground
import com.tileshell.core.design.HubPanorama
import com.tileshell.core.design.HubAppBarAction
import com.tileshell.core.design.HubAppBar
import com.tileshell.core.design.rightScreenActions
import com.tileshell.core.design.rememberRightScreenPage
import com.tileshell.core.design.HubFilter
import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Switch
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tileshell.core.design.ColorTokens
import com.tileshell.core.design.SheetStage
import com.tileshell.core.design.hubReveal
import com.tileshell.core.design.rememberHubOrigin
import com.tileshell.core.design.TileAccents
import com.tileshell.core.design.colorTokens
import com.tileshell.feature.livetiles.HubAppsPage
import com.tileshell.feature.livetiles.HubKind
import com.tileshell.feature.livetiles.HubPageApp
import com.tileshell.feature.livetiles.NotificationAccess
import com.tileshell.feature.livetiles.openApp
import com.tileshell.feature.livetiles.rememberAppIconBitmap
import com.tileshell.feature.livetiles.rememberNotificationAccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val MONEY_PIVOTS = listOf("transactions", "apps")
private val DEBIT = Color(0xFFE5645A)
private val CREDIT = Color(0xFF3FB871)
private val DUE = Color(0xFFE2A200)

/**
 * The money hub: "transactions" (read from bank SMS and payment-app
 * notifications, locked behind biometrics / screen lock when set) and "apps"
 * (installed payment and banking apps, most used first). The app bar holds
 * back, settings and pin.
 */
@Composable
fun MoneyHubScreen(
    visible: Boolean,
    dark: Boolean,
    accentId: String,
    onDismiss: () -> Unit,
    onPinHub: () -> Unit,
    rightHalf: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val progress by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(300, easing = CubicBezierEasing(0.22f, 0.61f, 0.36f, 1f)),
        label = "moneyHubProgress",
    )
    // Locked again every time the hub closes — but only once it has fully
    // slid away: re-locking at the start of the close showed the locked page
    // during the exit animation, which asked for biometrics again.
    var unlocked by remember { mutableStateOf(false) }
    if (!visible && progress == 0f) {
        LaunchedEffect(Unit) { unlocked = false }
        return
    }
    val hubOrigin = rememberHubOrigin()

    val tokens = colorTokens(dark)
    val accent = TileAccents.forId(accentId)
    val context = LocalContext.current
    LaunchedEffect(Unit) { MoneyStore.ensureLoaded(context) }
    val settings by MoneyPrefs.settings(context).collectAsStateWithLifecycle()
    var settingsOpen by remember { mutableStateOf(false) }

    BackHandler(enabled = visible) { if (settingsOpen) settingsOpen = false else onDismiss() }
    val pagerState = rememberPagerState(pageCount = { MONEY_PIVOTS.size })
    var appsEditing by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState.currentPage) { if (pagerState.currentPage != 1) appsEditing = false }
    val pagerScope = rememberCoroutineScope()

    SheetStage(rightHalf = rightHalf, spanHinge = true, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hubReveal(hubOrigin) { progress }
                .hubBackground(tokens.bg)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = {})
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            if (settingsOpen) {
                // Settings as their own page, the way Lumia apps showed them:
                // the app name in small capitals over a large light title.
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "MONEY",
                        color = tokens.fg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        modifier = Modifier.padding(start = 18.dp, top = 18.dp),
                    )
                    Text(
                        "settings",
                        color = tokens.fg,
                        fontSize = 56.sp,
                        fontWeight = FontWeight.Light,
                        modifier = Modifier.padding(start = 16.dp, bottom = 8.dp),
                    )
                    MoneySettingsPage(settings ?: MoneySettings(), tokens, accent)
                }
            } else {
                HubPanorama(
                    title = "money",
                    sections = MONEY_PIVOTS,
                    pagerState = pagerState,
                    tokens = tokens,
                    modifier = Modifier.weight(1f),
                ) { page ->
                    when (page) {
                        0 -> {
                            val locked = (settings?.lockTransactions ?: true) && !unlocked && MoneyLock.isDeviceSecure(context)
                            if (locked) MoneyLockedPage(tokens, accent, autoPrompt = visible) { unlocked = true } else MoneyTransactionsPage(tokens, accent)
                        }
                        else -> MoneyAppsPage(tokens, accent, appsEditing)
                    }
                }
            }
            // The bar's buttons for a section; the second screen of a split window gets the ones for its own section.
            val barActions: (Int) -> List<HubAppBarAction> = { forPage ->
                buildList {
                    add(HubAppBarAction("back", "back") { if (settingsOpen) settingsOpen = false else onDismiss() })
                    if (!settingsOpen && forPage == 1) {
                        add(HubAppBarAction(if (appsEditing) "check" else "edit", "edit apps", if (appsEditing) "done" else "edit apps") { appsEditing = !appsEditing })
                    } else {
                        add(HubAppBarAction("settings", "money settings", "settings") { settingsOpen = !settingsOpen })
                    }
                    add(HubAppBarAction("pin", "pin money to start", "pin to start", onPinHub))
                }
            }
            val leftBar = barActions(pagerState.currentPage)
            val rightBar = rightScreenActions(leftBar, rememberRightScreenPage(pagerState)?.let(barActions))
            HubAppBar(
                tokens = tokens,
                actions = leftBar,
                rightActions = rightBar,
            )
        }
    }
}

@Composable
private fun MoneyLockedPage(tokens: ColorTokens, accent: Color, autoPrompt: Boolean, onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val credentialLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) onUnlocked()
    }
    fun unlock() {
        if (MoneyLock.usesPrompt()) {
            MoneyLock.prompt(context, onSuccess = onUnlocked, onFail = {})
        } else {
            MoneyLock.confirmIntent(context)?.let { credentialLauncher.launch(it) } ?: onUnlocked()
        }
    }
    // Ask straight away while the hub is open (never while it's closing); the
    // button is there if they cancel.
    LaunchedEffect(autoPrompt) { if (autoPrompt) unlock() }
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier = Modifier.size(64.dp).clip(RoundedCornerShape(32.dp)).border(2.dp, accent, RoundedCornerShape(32.dp)),
            contentAlignment = Alignment.Center,
        ) { Text("🔒", fontSize = 26.sp) }
        Spacer(Modifier.height(16.dp))
        Text("unlock to see your transactions", color = tokens.fg, fontSize = 16.sp)
        Text("fingerprint, face or your screen lock", color = tokens.fgDim, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Text(
            "unlock",
            color = Color.White,
            fontSize = 15.sp,
            modifier = Modifier.background(accent).clickable { unlock() }
                .padding(horizontal = 28.dp, vertical = 10.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text("the apps page stays open without unlocking", color = tokens.fgDim, fontSize = 12.sp)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MoneyTransactionsPage(tokens: ColorTokens, accent: Color) {
    val context = LocalContext.current
    val txns by MoneyStore.transactions.collectAsStateWithLifecycle()
    val access = rememberNotificationAccess()
    var filter by remember { mutableStateOf<String?>(null) }
    // "accounts & upi" or "cards": card transactions and card alerts get their
    // own section, in three parts — spends, bills due, bills paid.
    var cards by remember { mutableStateOf(false) }
    var cardTab by remember { mutableStateOf(CardKind.SPEND) }
    val cardTxns = remember(txns) { txns.filter(::isCardTxn) }
    val hasCards = cardTxns.isNotEmpty()
    val section = remember(txns, cardTxns, cards, cardTab) {
        when {
            !hasCards -> txns
            !cards -> txns.filterNot(::isCardTxn)
            else -> cardTxns.filter { cardKind(it) == cardTab }
        }
    }
    val filters = remember(section) { moneyFilters(section) }
    val shown = remember(section, filter) { section.filter { filter == null || moneyFilterKey(it, filter!!) } }
    // A card bill payment moves your own money: never "spent".
    val month = remember(shown) { monthTotals(shown.filterNot { it.alert || isCardBillPayment(it) }) }
    // Bills due, statement and reminders as one, soonest first; paid ones last.
    val bills = remember(cardTxns) { dueBills(groupCardMessages(cardTxns)) }
    val nextBill = bills.firstOrNull { !it.paid }
    val showCards = hasCards && cards
    val payments = remember(shown, showCards, cardTab) {
        if (showCards && cardTab == CardKind.PAYMENT) groupCardMessages(shown) else emptyList()
    }
    val shownBills = remember(bills, filter) { bills.filter { filter == null || moneyFilterKey(it.group.latest, filter!!) } }
    var expanded by remember { mutableStateOf<MoneyTxn?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    // The last swiped-away row (a bill or payment may be several messages), offered back for a few seconds.
    var removed by remember { mutableStateOf<List<MoneyTxn>?>(null) }
    LaunchedEffect(removed) {
        if (removed != null) {
            delay(5_000)
            removed = null
        }
    }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("clear all transactions?") },
            text = { Text("this deletes every transaction tileshell has recorded on this phone.") },
            confirmButton = {
                TextButton(onClick = { MoneyStore.clear(context); confirmClear = false; removed = null }) { Text("clear all") }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("cancel") } },
        )
    }

    LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 4.dp)) {
        if (!access) {
            item {
                Text(
                    "turn on notification access so tileshell can read bank messages and payment notifications ›",
                    color = accent,
                    fontSize = 14.sp,
                    modifier = Modifier.padding(vertical = 8.dp).clickable {
                        runCatching { context.startActivity(NotificationAccess.settingsIntent()) }
                    },
                )
            }
        }
        if (hasCards) {
            item(key = "sections") {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    listOf(false to "accounts & upi", true to "cards").forEach { (value, label) ->
                        HubFilter(label, cards == value, tokens, accent) { cards = value; filter = null; expanded = null }
                    }
                }
            }
        }
        if (showCards) {
            item(key = "card-parts") {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                    listOf(CardKind.SPEND to "spends", CardKind.DUE to "due", CardKind.PAYMENT to "payments").forEach { (value, label) ->
                        HubFilter(label, cardTab == value, tokens, accent) { cardTab = value; filter = null; expanded = null }
                    }
                }
            }
        }
        // The next bill to pay, on the other card parts; tap for the bills.
        if (showCards && cardTab != CardKind.DUE) nextBill?.let { bill ->
            item(key = "due") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(DUE.copy(alpha = 0.14f))
                        .clickable { cardTab = CardKind.DUE; filter = null; expanded = null }
                        .padding(10.dp),
                ) {
                    Text("next bill · ${cardName(bill.group.latest)}", color = tokens.fgDim, fontSize = 12.sp)
                    Text(formatRupees(bill.amountPaise), color = DUE, fontSize = 20.sp)
                    Text(dueLabel(bill), color = tokens.fgDim, fontSize = 11.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                when {
                    !showCards -> {
                        TotalCard("spent · ${month.label}", formatRupees(month.spent), DEBIT, tokens, Modifier.weight(1f))
                        TotalCard("received · ${month.label}", formatRupees(month.received), CREDIT, tokens, Modifier.weight(1f))
                    }
                    cardTab == CardKind.SPEND -> {
                        TotalCard("spent on cards · ${month.label}", formatRupees(month.spent), DEBIT, tokens, Modifier.weight(1f))
                        TotalCard("refunds · ${month.label}", formatRupees(month.received), CREDIT, tokens, Modifier.weight(1f))
                    }
                    cardTab == CardKind.DUE -> TotalCard(
                        "to pay",
                        formatRupees(shownBills.filterNot { it.paid }.sumOf { it.amountPaise }),
                        DUE,
                        tokens,
                        Modifier.weight(1f),
                    )
                    else -> TotalCard(
                        "bills paid · ${month.label}",
                        formatRupees(paidThisMonth(payments)),
                        CREDIT,
                        tokens,
                        Modifier.weight(1f),
                    )
                }
            }
        }
        if (removed != null) {
            item(key = "undo") {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .background(tokens.fg.copy(alpha = 0.06f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                ) {
                    Text(
                        if ((removed?.size ?: 0) > 1) "${removed!!.size} messages removed" else "transaction removed",
                        color = tokens.fgDim,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "undo",
                        color = accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.clickable {
                            removed?.forEach { MoneyStore.restore(context, it) }
                            removed = null
                        },
                    )
                }
            }
        }
        if (txns.isNotEmpty()) {
            item(key = "summary") {
                val rows = when {
                    showCards && cardTab == CardKind.DUE -> shownBills.size
                    showCards && cardTab == CardKind.PAYMENT -> payments.size
                    else -> shown.size
                }
                val noun = if (showCards && cardTab == CardKind.DUE) "bill" else if (showCards && cardTab == CardKind.PAYMENT) "payment" else "transaction"
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(top = 4.dp)) {
                    Text(
                        "$rows $noun${if (rows == 1) "" else "s"} · swipe to remove, tap for the message",
                        color = tokens.fgDim,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "clear all",
                        color = accent,
                        fontSize = 13.sp,
                        modifier = Modifier.clickable { confirmClear = true }.padding(start = 12.dp, top = 6.dp, bottom = 6.dp),
                    )
                }
            }
        }
        if (filters.size > 1) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 6.dp)) {
                    Chip("all", filter == null, accent, tokens) { filter = null }
                    filters.forEach { f -> Chip(f, filter == f, accent, tokens) { filter = if (filter == f) null else f } }
                }
            }
        }
        if (showCards && cardTab == CardKind.DUE) {
            if (shownBills.isEmpty()) {
                item {
                    Text(
                        "no bills due yet. card statements and payment reminders show up here, one row per bill.",
                        color = tokens.fgDim,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(vertical = 12.dp),
                    )
                }
            }
            shownBills.forEach { bill ->
                val txn = bill.group.latest
                item(key = "b-${txn.time}-${txn.amountPaise}") {
                    SwipeableTxnRow(
                        txn = txn,
                        expanded = expanded == txn,
                        tokens = tokens,
                        onTap = { expanded = if (expanded == txn) null else txn },
                        onDismiss = {
                            if (expanded == txn) expanded = null
                            removed = bill.group.members
                            bill.group.members.forEach { MoneyStore.remove(context, it) }
                        },
                        row = { BillRow(bill, tokens) },
                        details = bill.group.members.sortedBy { it.time },
                    )
                }
            }
        } else if (showCards && cardTab == CardKind.PAYMENT) {
            var lastPayDay = ""
            payments.forEach { group ->
                val txn = group.latest
                val day = dayLabel(txn.time)
                if (day != lastPayDay) {
                    lastPayDay = day
                    item(key = "pd-$day-${txn.time}") { Text(day, color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) }
                }
                item(key = "p-${txn.time}-${txn.amountPaise}") {
                    SwipeableTxnRow(
                        txn = txn,
                        expanded = expanded == txn,
                        tokens = tokens,
                        onTap = { expanded = if (expanded == txn) null else txn },
                        onDismiss = {
                            if (expanded == txn) expanded = null
                            removed = group.members
                            group.members.forEach { MoneyStore.remove(context, it) }
                        },
                        row = { PaymentRow(group, tokens) },
                        details = group.members.sortedBy { it.time },
                    )
                }
            }
        }
        if (shown.isEmpty() && !(showCards && cardTab == CardKind.DUE)) {
            item {
                Text(
                    "no transactions yet. new bank messages and payment notifications show up here as they arrive — older messages can't be read.",
                    color = tokens.fgDim,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
        var lastDay = ""
        if (!showCards || cardTab == CardKind.SPEND) shown.forEach { txn ->
            val day = dayLabel(txn.time)
            if (day != lastDay) {
                lastDay = day
                item(key = "d-$day-${txn.time}") { Text(day, color = tokens.fgDim, fontSize = 12.sp, modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)) }
            }
            item(key = "t-${txn.time}-${txn.amountPaise}-${txn.counterparty}") {
                SwipeableTxnRow(
                    txn = txn,
                    expanded = expanded == txn,
                    tokens = tokens,
                    onTap = { expanded = if (expanded == txn) null else txn },
                    onDismiss = {
                        if (expanded == txn) expanded = null
                        removed = listOf(txn)
                        MoneyStore.remove(context, txn)
                    },
                )
            }
        }
        shown.firstOrNull { it.balancePaise != null }?.let { withBal ->
            item {
                Text(
                    "balance ${listOfNotNull(withBal.bank, withBal.account?.let { "·$it" }).joinToString(" ")}: ${formatRupees(withBal.balancePaise!!)} (from the last message)",
                    color = tokens.fgDim,
                    fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}

@Composable
private fun TotalCard(label: String, value: String, color: Color, tokens: ColorTokens, modifier: Modifier) {
    // Flat: a grey label over a large thin figure, as Lumia's data sense
    // showed its totals.
    Column(modifier = modifier.padding(vertical = 4.dp)) {
        Text(label, color = tokens.fgDim, fontSize = 13.sp)
        Text(value, color = color, fontSize = 30.sp, fontWeight = FontWeight.ExtraLight, maxLines = 1)
    }
}

@Composable
private fun Chip(label: String, on: Boolean, accent: Color, tokens: ColorTokens, onClick: () -> Unit) {
    HubFilter(label, on, tokens, accent, onClick = onClick)
}

/** A transaction row: swipe either way to remove it, tap to show the full message. */
@Composable
private fun SwipeableTxnRow(
    txn: MoneyTxn,
    expanded: Boolean,
    tokens: ColorTokens,
    onTap: () -> Unit,
    onDismiss: () -> Unit,
    row: @Composable () -> Unit = { TxnRow(txn, tokens) },
    /** The messages shown when tapped (a bill: its statement and reminders, oldest first). */
    details: List<MoneyTxn> = listOf(txn),
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value != SwipeToDismissBoxValue.Settled) onDismiss()
            value != SwipeToDismissBoxValue.Settled
        },
    )
    SwipeToDismissBox(
        state = state,
        backgroundContent = {
            if (state.dismissDirection == SwipeToDismissBoxValue.Settled) return@SwipeToDismissBox
            val alignment = if (state.dismissDirection == SwipeToDismissBoxValue.EndToStart) Alignment.CenterEnd else Alignment.CenterStart
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(DEBIT.copy(alpha = 0.18f))
                    .padding(horizontal = 16.dp),
                contentAlignment = alignment,
            ) {
                Text("remove", color = tokens.fg, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .hubBackground(tokens.bg)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onTap,
                ),
        ) {
            row()
            if (expanded) details.forEach { TxnDetails(it, tokens) }
        }
    }
}

/** The full message a transaction was read from, plus what was read out of it. */
@Composable
private fun TxnDetails(txn: MoneyTxn, tokens: ColorTokens) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .background(tokens.fg.copy(alpha = 0.06f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val from = txn.sender.ifBlank { null }
        Text(
            listOfNotNull(from, SimpleDateFormat("d MMM yyyy, h:mm a", Locale.ENGLISH).format(Date(txn.time)).lowercase())
                .joinToString(" · "),
            color = tokens.fgDim,
            fontSize = 12.sp,
        )
        Text(
            txn.message.ifBlank { "the full message wasn't kept for this transaction (recorded before this version)." },
            color = if (txn.message.isBlank()) tokens.fgDim else tokens.fg,
            fontSize = 14.sp,
        )
        txn.balancePaise?.let { Text("balance after: ${formatRupees(it)}", color = tokens.fgDim, fontSize = 12.sp) }
    }
}

@Composable
private fun TxnRow(txn: MoneyTxn, tokens: ColorTokens) {
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(txn.counterparty, color = tokens.fg, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                listOfNotNull(txn.method, listOfNotNull(txn.bank, txn.account?.let { "·$it" }).joinToString(" ").ifBlank { null }, clock(txn.time))
                    .joinToString(" · "),
                color = tokens.fgDim,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
        if (txn.alert) {
            // A card alert isn't money moving: the amount due or paid, uncoloured by direction.
            Text(formatRupees(txn.amountPaise), color = if (txn.credit) CREDIT else DUE, fontSize = 15.sp)
        } else {
            Text(
                (if (txn.credit) "+" else "−") + formatRupees(txn.amountPaise),
                color = if (txn.credit) CREDIT else DEBIT,
                fontSize = 15.sp,
            )
        }
    }
}

/** A bill: the card, its due date, the statement and reminders it was read from, the amount. */
@Composable
private fun BillRow(bill: DueBill, tokens: ColorTokens) {
    val t = bill.group.latest
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(cardName(t), color = tokens.fg, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(dueLabel(bill), color = if (bill.paid) tokens.fgDim else DUE, fontSize = 12.sp, maxLines = 1)
            Text(billSources(bill), color = tokens.fgDim, fontSize = 12.sp, maxLines = 1)
        }
        Text(
            formatRupees(bill.amountPaise),
            color = if (bill.paid) tokens.fgDim else DUE,
            fontSize = 15.sp,
        )
    }
}

/** A card bill paid: the card or bank, how many messages told of it, the amount. */
@Composable
private fun PaymentRow(group: CardGroup, tokens: ColorTokens) {
    val t = group.latest
    Row(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text("card bill paid", color = tokens.fg, fontSize = 15.sp, maxLines = 1)
            Text(
                listOfNotNull(
                    listOfNotNull(t.bank, t.account?.let { "·$it" }).joinToString(" ").ifBlank { null },
                    clock(t.time),
                    if (group.members.size > 1) "${group.members.size} messages" else null,
                ).joinToString(" · "),
                color = tokens.fgDim,
                fontSize = 12.sp,
                maxLines = 1,
            )
        }
        Text(formatRupees(t.amountPaise), color = CREDIT, fontSize = 15.sp)
    }
}

private fun cardName(t: MoneyTxn): String =
    listOfNotNull(t.bank, t.account?.let { "·$it" }).joinToString(" ").ifBlank { "card" } + " card"

/** "statement 3 oct · 2 reminders" — the messages a bill was read from. */
internal fun billSources(bill: DueBill): String = listOfNotNull(
    bill.statement?.let { "statement ${SimpleDateFormat("d MMM", Locale.ENGLISH).format(Date(it.time)).lowercase()}" },
    when (bill.reminders) {
        0 -> null
        1 -> "1 reminder"
        else -> "${bill.reminders} reminders"
    },
).joinToString(" · ")

/** "due 15 oct · in 3 days", "due today", "overdue by 2 days", "paid". Pure, unit-tested. */
internal fun dueLabel(bill: DueBill, today: java.time.LocalDate = java.time.LocalDate.now()): String {
    val date = bill.dueDate
    val day = date?.let { "due ${it.dayOfMonth} ${it.month.name.take(3).lowercase()}" }
    if (bill.paid) return listOfNotNull("paid", day).joinToString(" · ")
    if (date == null) return "due date not in the message"
    val days = java.time.temporal.ChronoUnit.DAYS.between(today, date)
    return when {
        days == 0L -> "due today"
        days == 1L -> "$day · tomorrow"
        days > 1 -> "$day · in $days days"
        days == -1L -> "overdue by 1 day · $day"
        else -> "overdue by ${-days} days · $day"
    }
}

/** This month's card bill payments, each payment once. Pure, unit-tested. */
internal fun paidThisMonth(payments: List<CardGroup>, now: Long = System.currentTimeMillis()): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    return payments.filter {
        val c = Calendar.getInstance().apply { timeInMillis = it.latest.time }
        c.get(Calendar.YEAR) == cal.get(Calendar.YEAR) && c.get(Calendar.MONTH) == cal.get(Calendar.MONTH)
    }.sumOf { it.latest.amountPaise }
}

@Composable
private fun MoneyAppsPage(tokens: ColorTokens, accent: Color, editing: Boolean) {
    val context = LocalContext.current
    val apps = rememberMoneyApps() ?: return
    HubAppsPage(
        kind = HubKind.MONEY,
        sectionDefs = listOf(
            MoneyAppKind.PAYMENT.name to "payment & wallets",
            MoneyAppKind.BANK.name to "banking",
            MoneyAppKind.CARD.name to "credit & debit cards",
        ),
        apps = apps.map { HubPageApp(it.packageName, it.label, it.kind.name) },
        editing = editing,
        tokens = tokens,
        accent = accent,
        emptyText = "no payment, banking or card apps found",
        onOpen = { openApp(context, it) },
        header = {},
    )
}

@Composable
private fun MoneySettingsPage(settings: MoneySettings, tokens: ColorTokens, accent: Color) {
    val context = LocalContext.current
    var confirmClear by remember { mutableStateOf(false) }
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("clear transaction history?") },
            text = { Text("this deletes every transaction tileshell has recorded on this phone.") },
            confirmButton = { TextButton(onClick = { MoneyStore.clear(context); confirmClear = false }) { Text("clear") } },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("cancel") } },
        )
    }
    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column {
            Text("show on tile", color = tokens.fg, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth().border(1.dp, tokens.tileLine)) {
                listOf(
                    MoneyTileDetails.NOTHING to "nothing",
                    MoneyTileDetails.LAST_PAYMENT_AND_RECEIPT to "payments",
                    MoneyTileDetails.BILLS_DUE to "bills due",
                ).forEach { (value, label) ->
                    val on = settings.tileDetails == value
                    Text(
                        label,
                        color = if (on) Color.White else tokens.fg,
                        fontSize = 13.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f).background(if (on) accent else Color.Transparent)
                            .clickable { MoneyPrefs.update(context) { it.copy(tileDetails = value) } }
                            .padding(vertical = 8.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    )
                }
            }
        }
        SettingSwitch("lock transactions", "fingerprint, face or your screen lock", settings.lockTransactions, accent, tokens) { on ->
            MoneyPrefs.update(context) { it.copy(lockTransactions = on) }
        }
        SettingSwitch("read bank messages", "from new notifications only, kept on this phone", settings.readBankMessages, accent, tokens) { on ->
            MoneyPrefs.update(context) { it.copy(readBankMessages = on) }
        }
        Text("clear transaction history", color = DEBIT, fontSize = 15.sp, modifier = Modifier.clickable { confirmClear = true }.padding(vertical = 4.dp))
        Text(
            "transactions are read from your bank's sms and payment apps' notifications as they arrive, and kept for a year. nothing is uploaded.",
            color = tokens.fgDim,
            fontSize = 12.sp,
        )
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, checked: Boolean, accent: Color, tokens: ColorTokens, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = tokens.fg, fontSize = 15.sp)
            Text(subtitle, color = tokens.fgDim, fontSize = 12.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange, colors = SwitchDefaults.colors(checkedTrackColor = accent))
    }
}

internal data class MonthTotals(val label: String, val spent: Long, val received: Long)

/** This calendar month's spent/received totals. Pure, unit-tested. */
internal fun monthTotals(txns: List<MoneyTxn>, now: Long = System.currentTimeMillis()): MonthTotals {
    val cal = Calendar.getInstance().apply { timeInMillis = now }
    val y = cal.get(Calendar.YEAR)
    val m = cal.get(Calendar.MONTH)
    val inMonth = txns.filter {
        val c = Calendar.getInstance().apply { timeInMillis = it.time }
        c.get(Calendar.YEAR) == y && c.get(Calendar.MONTH) == m
    }
    return MonthTotals(
        label = SimpleDateFormat("MMM", Locale.ENGLISH).format(Date(now)).lowercase(),
        spent = inMonth.filter { !it.credit }.sumOf { it.amountPaise },
        received = inMonth.filter { it.credit }.sumOf { it.amountPaise },
    )
}

/** Filter chips: each bank account or card ("hdfc ·1234"), then "upi" when used — cards have their own section. Pure, unit-tested. */
internal fun moneyFilters(txns: List<MoneyTxn>): List<String> {
    val accounts = txns.mapNotNull { accountLabel(it) }.distinct()
    val methods = buildList {
        if (txns.any { it.method == "upi" }) add("upi")
    }
    return accounts + methods
}

internal fun moneyFilterKey(txn: MoneyTxn, filter: String): Boolean = when (filter) {
    "upi" -> txn.method == "upi"
    else -> accountLabel(txn) == filter
}

private fun accountLabel(t: MoneyTxn): String? =
    t.account?.let { acct -> listOfNotNull(t.bank, "·$acct").joinToString(" ") }

private fun dayLabel(time: Long, now: Long = System.currentTimeMillis()): String {
    val start = Calendar.getInstance().apply {
        timeInMillis = now
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    return when {
        time >= start -> "today"
        time >= start - 86_400_000L -> "yesterday"
        else -> SimpleDateFormat("EEE d MMM", Locale.ENGLISH).format(Date(time)).lowercase()
    }
}

private fun clock(time: Long): String = SimpleDateFormat("h:mm a", Locale.ENGLISH).format(Date(time)).lowercase()
