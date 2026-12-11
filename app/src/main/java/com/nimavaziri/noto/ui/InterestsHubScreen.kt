package com.nimavaziri.noto.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import com.nimavaziri.noto.data.preferences.UserPreferences
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.nimavaziri.noto.data.local.FinanceTransactionEntity
import com.nimavaziri.noto.data.local.InterestItemEntity
import com.nimavaziri.noto.domain.text.PersianNormalizer
import com.nimavaziri.noto.domain.time.JalaliCalendar
import java.text.NumberFormat
import java.util.Locale

enum class InterestSection {
    FINANCE,
    MOVIES,
    SPORTS,
    READING,
    GAMING
}

private fun formatToman(amount: Long, isPersian: Boolean): String {
    val grouped = NumberFormat.getNumberInstance(Locale.US).format(amount)
    return if (isPersian) {
        "${PersianNormalizer.toPersianDigits(grouped)} تومان"
    } else {
        "$grouped Toman"
    }
}

private fun parseDigitsToLong(raw: String): Long {
    val normalized = PersianNormalizer.normalizeForSearch(raw).filter { it.isDigit() }
    return normalized.toLongOrNull() ?: 0L
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InterestsHubScreen(
    prefs: UserPreferences,
    todayIso: String,
    isPersian: Boolean,
    interests: List<InterestItemEntity>,
    transactions: List<FinanceTransactionEntity>,
    onEditProfile: () -> Unit,
    onAddInterest: (
        category: String,
        title: String,
        subtitle: String,
        status: String,
        rating: Int,
        metricMinutes: Int
    ) -> Unit,
    onCycleStatus: (InterestItemEntity) -> Unit,
    onUpdateRating: (InterestItemEntity, Int) -> Unit,
    onDeleteInterest: (Long) -> Unit,
    onAddTransaction: (type: String, amountToman: Long, category: String, title: String) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    var activeSection by rememberSaveable { mutableStateOf(InterestSection.FINANCE) }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        // Section Selector Chips
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            FilterChip(
                selected = activeSection == InterestSection.FINANCE,
                onClick = { activeSection = InterestSection.FINANCE },
                leadingIcon = { Icon(Icons.Rounded.AccountBalanceWallet, null, Modifier.size(18.dp)) },
                label = { Text(if (isPersian) "دخل و خرج" else "Finance") }
            )
            FilterChip(
                selected = activeSection == InterestSection.MOVIES,
                onClick = { activeSection = InterestSection.MOVIES },
                leadingIcon = { Icon(Icons.Rounded.Movie, null, Modifier.size(18.dp)) },
                label = { Text(if (isPersian) "فیلم و سریال" else "Movies & TV") }
            )
            FilterChip(
                selected = activeSection == InterestSection.SPORTS,
                onClick = { activeSection = InterestSection.SPORTS },
                leadingIcon = { Icon(Icons.Rounded.FitnessCenter, null, Modifier.size(18.dp)) },
                label = { Text(if (isPersian) "ورزش" else "Sports") }
            )
            FilterChip(
                selected = activeSection == InterestSection.READING,
                onClick = { activeSection = InterestSection.READING },
                leadingIcon = { Icon(Icons.Rounded.AutoStories, null, Modifier.size(18.dp)) },
                label = { Text(if (isPersian) "خواندنی‌ها" else "Reading") }
            )
            FilterChip(
                selected = activeSection == InterestSection.GAMING,
                onClick = { activeSection = InterestSection.GAMING },
                leadingIcon = { Icon(Icons.Rounded.SportsEsports, null, Modifier.size(18.dp)) },
                label = { Text(if (isPersian) "گیم" else "Gaming") }
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (activeSection) {
                InterestSection.FINANCE -> SimpleFinanceManagerSection(
                    prefs = prefs,
                    isPersian = isPersian,
                    transactions = transactions,
                    onEditProfile = onEditProfile,
                    onAddTransaction = onAddTransaction,
                    onDeleteTransaction = onDeleteTransaction
                )
                InterestSection.MOVIES -> CategoryItemsSection(
                    prefs = prefs,
                    categoryCode = "MOVIE_SERIES",
                    isPersian = isPersian,
                    todayIso = todayIso,
                    items = interests.filter { it.category == "MOVIE_SERIES" },
                    onEditProfile = onEditProfile,
                    onAdd = onAddInterest,
                    onCycleStatus = onCycleStatus,
                    onUpdateRating = onUpdateRating,
                    onDelete = onDeleteInterest
                )
                InterestSection.SPORTS -> CategoryItemsSection(
                    prefs = prefs,
                    categoryCode = "SPORTS",
                    isPersian = isPersian,
                    todayIso = todayIso,
                    items = interests.filter { it.category == "SPORTS" },
                    onEditProfile = onEditProfile,
                    onAdd = onAddInterest,
                    onCycleStatus = onCycleStatus,
                    onUpdateRating = onUpdateRating,
                    onDelete = onDeleteInterest
                )
                InterestSection.READING -> CategoryItemsSection(
                    prefs = prefs,
                    categoryCode = "READING",
                    isPersian = isPersian,
                    todayIso = todayIso,
                    items = interests.filter { it.category == "READING" },
                    onEditProfile = onEditProfile,
                    onAdd = onAddInterest,
                    onCycleStatus = onCycleStatus,
                    onUpdateRating = onUpdateRating,
                    onDelete = onDeleteInterest
                )
                InterestSection.GAMING -> CategoryItemsSection(
                    prefs = prefs,
                    categoryCode = "GAMING",
                    isPersian = isPersian,
                    todayIso = todayIso,
                    items = interests.filter { it.category == "GAMING" },
                    onEditProfile = onEditProfile,
                    onAdd = onAddInterest,
                    onCycleStatus = onCycleStatus,
                    onUpdateRating = onUpdateRating,
                    onDelete = onDeleteInterest
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SimpleFinanceManagerSection(
    prefs: UserPreferences,
    isPersian: Boolean,
    transactions: List<FinanceTransactionEntity>,
    onEditProfile: () -> Unit,
    onAddTransaction: (type: String, amountToman: Long, category: String, title: String) -> Unit,
    onDeleteTransaction: (Long) -> Unit
) {
    var txType by rememberSaveable { mutableStateOf("EXPENSE") }
    var amountInput by rememberSaveable { mutableStateOf("") }
    val expenseCategories = if (isPersian) {
        listOf("خوراک و خرید", "حمل‌ونقل", "قبض و اجاره", "تفریح و کافه", "سلامت و ورزش", "سایر")
    } else {
        listOf("Groceries", "Transport", "Bills & Rent", "Leisure", "Health", "Other")
    }
    val incomeCategories = if (isPersian) {
        listOf("حقوق و دستمزد", "پروژه و کار آزاد", "هدیه و واریزی", "سایر")
    } else {
        listOf("Salary", "Freelance", "Gift", "Other")
    }
    val activeCategories = if (txType == "INCOME") incomeCategories else expenseCategories
    var selectedCat by rememberSaveable(txType, isPersian) { mutableStateOf(activeCategories.first()) }
    var noteTitle by rememberSaveable { mutableStateOf("") }
    var historyFilter by rememberSaveable { mutableStateOf("ALL") }

    val totalIncome = remember(transactions) {
        transactions.filter { it.type == "INCOME" }.sumOf { it.amountToman }
    }
    val totalExpense = remember(transactions) {
        transactions.filter { it.type == "EXPENSE" }.sumOf { it.amountToman }
    }
    val balance = totalIncome - totalExpense
    val parsedAmount = parseDigitsToLong(amountInput)

    val visibleTransactions = remember(transactions, historyFilter) {
        when (historyFilter) {
            "INCOME" -> transactions.filter { it.type == "INCOME" }
            "EXPENSE" -> transactions.filter { it.type == "EXPENSE" }
            else -> transactions
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            UserProfileBannerCard(
                prefs = prefs,
                isPersian = isPersian,
                pageContextLabel = if (isPersian) "دخل و خرجِ" else "Finances of",
                onEditClick = onEditProfile
            )
        }

        // 1. Clean Balance & Ratio Summary Card
        item {
            OutlinedCard(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (isPersian) "خلاصه دخل و خرج (ذخیره کاملاً آفلاین روی گوشی)" else "Offline Balance Summary",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = (if (balance < 0) "− " else "") + formatToman(kotlin.math.abs(balance), isPersian),
                        style = MaterialTheme.typography.headlineSmall,
                        color = if (balance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (isPersian) "جمع دریافتی (دخل)" else "Total Income",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "+ " + formatToman(totalIncome, isPersian),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                        Surface(
                            modifier = Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = if (isPersian) "جمع پرداختی (خرج)" else "Total Expense",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "− " + formatToman(totalExpense, isPersian),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }

                    if (totalIncome > 0L || totalExpense > 0L) {
                        val totalFlow = (totalIncome + totalExpense).coerceAtLeast(1L)
                        val incomeRatio = (totalIncome.toFloat() / totalFlow.toFloat()).coerceIn(0.05f, 0.95f)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(MaterialTheme.colorScheme.error.copy(alpha = 0.75f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth(incomeRatio)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }
                }
            }
        }

        // 2. Quick Entry Form
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = txType == "EXPENSE",
                            onClick = { txType = "EXPENSE" },
                            label = { Text(if (isPersian) "پرداختی (خرج −)" else "Expense (−)") }
                        )
                        FilterChip(
                            selected = txType == "INCOME",
                            onClick = { txType = "INCOME" },
                            label = { Text(if (isPersian) "دریافتی (دخل +)" else "Income (+)") }
                        )
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (isPersian) "مبلغ (تومان)" else "Amount (Toman)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    if (parsedAmount > 0L) {
                        Text(
                            text = formatToman(parsedAmount, isPersian),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    // Quick Amount Adder Chips
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            50_000L to (if (isPersian) "+۵۰ هزار" else "+50k"),
                            100_000L to (if (isPersian) "+۱۰۰ هزار" else "+100k"),
                            500_000L to (if (isPersian) "+۵۰۰ هزار" else "+500k"),
                            1_000_000L to (if (isPersian) "+۱ میلیون" else "+1M")
                        ).forEach { (inc, label) ->
                            FilterChip(
                                selected = false,
                                onClick = { amountInput = (parsedAmount + inc).toString() },
                                label = { Text(label) }
                            )
                        }
                    }

                    Text(
                        text = if (isPersian) "دسته‌بندی" else "Category",
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        activeCategories.forEach { cat ->
                            FilterChip(
                                selected = selectedCat == cat,
                                onClick = { selectedCat = cat },
                                label = { Text(cat) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(if (isPersian) "توضیح کوتاه (اختیاری)" else "Short note (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    Button(
                        onClick = {
                            if (parsedAmount > 0L) {
                                onAddTransaction(txType, parsedAmount, selectedCat, noteTitle)
                                amountInput = ""
                                noteTitle = ""
                            }
                        },
                        enabled = parsedAmount > 0L,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (txType == "INCOME") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 50.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (isPersian) {
                                if (txType == "INCOME") "ثبت دریافتی" else "ثبت هزینه"
                            } else {
                                if (txType == "INCOME") "Save Income" else "Save Expense"
                            }
                        )
                    }
                }
            }
        }

        // 3. Filter & Transactions List
        item {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = historyFilter == "ALL",
                    onClick = { historyFilter = "ALL" },
                    label = { Text(if (isPersian) "همه تراکنش‌ها" else "All") }
                )
                FilterChip(
                    selected = historyFilter == "INCOME",
                    onClick = { historyFilter = "INCOME" },
                    label = { Text(if (isPersian) "فقط دریافتی‌ها" else "Income") }
                )
                FilterChip(
                    selected = historyFilter == "EXPENSE",
                    onClick = { historyFilter = "EXPENSE" },
                    label = { Text(if (isPersian) "فقط پرداختی‌ها" else "Expenses") }
                )
            }
        }

        if (visibleTransactions.isEmpty()) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = if (isPersian) "هنوز موردی در دخل و خرج ثبت نشده است." else "No transactions recorded yet.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(visibleTransactions, key = { "tx_${it.id}" }) { tx ->
                val isInc = tx.type == "INCOME"
                OutlinedCard(shape = RoundedCornerShape(14.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(tx.title, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "${tx.category} • ${JalaliCalendar.formatShort(tx.dateIso, isPersian)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = (if (isInc) "+ " else "− ") + formatToman(tx.amountToman, isPersian),
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (isInc) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                        )
                        IconButton(
                            onClick = { onDeleteTransaction(tx.id) },
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = if (isPersian) "حذف" else "Delete",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryItemsSection(
    prefs: UserPreferences,
    categoryCode: String,
    isPersian: Boolean,
    todayIso: String,
    items: List<InterestItemEntity>,
    onEditProfile: () -> Unit,
    onAdd: (
        category: String,
        title: String,
        subtitle: String,
        status: String,
        rating: Int,
        metricMinutes: Int
    ) -> Unit,
    onCycleStatus: (InterestItemEntity) -> Unit,
    onUpdateRating: (InterestItemEntity, Int) -> Unit,
    onDelete: (Long) -> Unit
) {
    var title by rememberSaveable(categoryCode) { mutableStateOf("") }
    var subtitle by rememberSaveable(categoryCode) { mutableStateOf("") }
    var status by rememberSaveable(categoryCode) { mutableStateOf(if (categoryCode == "SPORTS") "DONE" else "PLANNED") }
    var rating by rememberSaveable(categoryCode) { mutableIntStateOf(0) }
    var minutes by rememberSaveable(categoryCode) { mutableLongStateOf(30L) }

    val statusLabels = remember(categoryCode, isPersian) {
        when (categoryCode) {
            "MOVIE_SERIES" -> if (isPersian) {
                mapOf("PLANNED" to "لیست تماشا", "ACTIVE" to "در حال تماشا", "DONE" to "دیده‌شده")
            } else {
                mapOf("PLANNED" to "Watchlist", "ACTIVE" to "Watching", "DONE" to "Watched")
            }
            "SPORTS" -> if (isPersian) {
                mapOf("PLANNED" to "برنامه تمرین", "ACTIVE" to "در حال تمرین", "DONE" to "انجام‌شده")
            } else {
                mapOf("PLANNED" to "Planned", "ACTIVE" to "In Progress", "DONE" to "Completed")
            }
            "READING" -> if (isPersian) {
                mapOf("PLANNED" to "نوبت مطالعه", "ACTIVE" to "در حال خواندن", "DONE" to "خوانده‌شده")
            } else {
                mapOf("PLANNED" to "To Read", "ACTIVE" to "Reading", "DONE" to "Finished")
            }
            else -> if (isPersian) {
                mapOf("PLANNED" to "در صف بازی", "ACTIVE" to "در حال بازی", "DONE" to "تمام‌شده")
            } else {
                mapOf("PLANNED" to "Backlog", "ACTIVE" to "Playing", "DONE" to "Completed")
            }
        }
    }

    val quickPresets = remember(categoryCode, isPersian) {
        when (categoryCode) {
            "MOVIE_SERIES" -> if (isPersian) listOf("فیلم سینمایی", "سریال", "مستند", "انیمه") else listOf("Movie", "Series", "Doc", "Anime")
            "SPORTS" -> if (isPersian) listOf("پیاده‌روی", "باشگاه بدنسازی", "دویدن", "فوتبال", "شنا") else listOf("Walking", "Gym", "Running", "Football", "Swim")
            "READING" -> if (isPersian) listOf("کتاب", "مقاله", "کتاب صوتی") else listOf("Book", "Article", "Audiobook")
            else -> if (isPersian) listOf("موبایل", "PC", "PlayStation", "Xbox", "Switch") else listOf("Mobile", "PC", "PlayStation", "Xbox", "Switch")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            UserProfileBannerCard(
                prefs = prefs,
                isPersian = isPersian,
                pageContextLabel = if (isPersian) "علاقه‌مندی‌های" else "Favorites of",
                onEditClick = onEditProfile
            )
        }

        if (categoryCode == "SPORTS" && items.isNotEmpty()) {
            val totalMins = items.sumOf { it.metricMinutes }
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (isPersian) "تعداد جلسات ورزش: ${PersianNormalizer.toPersianDigits(items.size.toString())}" else "Workouts: ${items.size}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = if (isPersian) "مجموع: ${PersianNormalizer.toPersianDigits(totalMins.toString())} دقیقه" else "Total: $totalMins min",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        }

        // Quick Add Card for this Interest Category
        item {
            OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val titleHint = when (categoryCode) {
                        "MOVIE_SERIES" -> if (isPersian) "نام فیلم یا سریال" else "Movie or Series title"
                        "SPORTS" -> if (isPersian) "نوع حرکت یا ورزش (مثلاً پیاده‌روی)" else "Workout or Sport"
                        "READING" -> if (isPersian) "عنوان کتاب یا خواندنی" else "Book or Article title"
                        else -> if (isPersian) "نام بازی" else "Game title"
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(titleHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp)
                    )

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        quickPresets.forEach { preset ->
                            FilterChip(
                                selected = if (categoryCode == "SPORTS") title == preset else subtitle == preset,
                                onClick = {
                                    if (categoryCode == "SPORTS") title = preset else subtitle = preset
                                },
                                label = { Text(preset) }
                            )
                        }
                    }

                    if (categoryCode == "SPORTS") {
                        Text(
                            text = if (isPersian) "مدت زمان (دقیقه)" else "Duration (minutes)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(15L, 30L, 45L, 60L, 90L).forEach { m ->
                                FilterChip(
                                    selected = minutes == m,
                                    onClick = { minutes = m },
                                    label = {
                                        Text(
                                            if (isPersian) "${PersianNormalizer.toPersianDigits(m.toString())} دقیقه"
                                            else "$m min"
                                        )
                                    }
                                )
                            }
                        }
                    } else {
                        val subHint = when (categoryCode) {
                            "MOVIE_SERIES" -> if (isPersian) "فصل/قسمت یا ژانر (اختیاری)" else "Season/Episode or Genre"
                            "READING" -> if (isPersian) "نویسنده یا صفحه فعلی (اختیاری)" else "Author or Page"
                            else -> if (isPersian) "پلتفرم یا توضیح کوتاه" else "Platform or Note"
                        }
                        OutlinedTextField(
                            value = subtitle,
                            onValueChange = { subtitle = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text(subHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp)
                        )
                    }

                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        statusLabels.forEach { (code, label) ->
                            FilterChip(
                                selected = status == code,
                                onClick = { status = code },
                                label = { Text(label) }
                            )
                        }
                    }

                    if (categoryCode != "SPORTS") {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (isPersian) "امتیاز:" else "Rating:",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Spacer(Modifier.width(8.dp))
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { rating = if (rating == star) 0 else star },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = if (star <= rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = "$star",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            if (title.isNotBlank()) {
                                onAdd(
                                    categoryCode,
                                    title,
                                    subtitle,
                                    status,
                                    rating,
                                    if (categoryCode == "SPORTS") minutes.toInt() else 0
                                )
                                title = ""
                                subtitle = ""
                                rating = 0
                            }
                        },
                        enabled = title.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isPersian) "افزودن به لیست من" else "Add to My List")
                    }
                }
            }
        }

        if (items.isEmpty()) {
            item {
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = if (isPersian) "هنوز موردی در این بخش اضافه نکرده‌ای." else "No items in this category yet.",
                        modifier = Modifier.padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            items(items, key = { "int_${it.id}" }) { item ->
                OutlinedCard(shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleMedium)
                                val metaParts = buildList {
                                    if (item.subtitle.isNotBlank()) add(item.subtitle)
                                    if (item.metricMinutes > 0) {
                                        add(
                                            if (isPersian) "${PersianNormalizer.toPersianDigits(item.metricMinutes.toString())} دقیقه"
                                            else "${item.metricMinutes} min"
                                        )
                                    }
                                    add(JalaliCalendar.formatShort(item.dateIso.ifBlank { todayIso }, isPersian))
                                }
                                Text(
                                    text = metaParts.joinToString(" • "),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Surface(
                                modifier = Modifier.clickable { onCycleStatus(item) },
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text(
                                    text = statusLabels[item.status] ?: item.status,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }

                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = if (isPersian) "حذف" else "Delete",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        if (categoryCode != "SPORTS") {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                (1..5).forEach { s ->
                                    Icon(
                                        imageVector = if (s <= item.rating) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clickable { onUpdateRating(item, s) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(76.dp)) }
    }
}
