package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import com.example.BuildConfig
import com.example.domain.engine.FinanceEngine
import com.example.domain.model.CurrencyCode
import com.example.domain.model.ThemeMode
import com.example.domain.model.WalletBalance
import com.example.domain.model.WalletMethod
import com.example.firebase.activeAppCheckMode
import com.example.firebase.clearManualDebugToken
import com.example.firebase.getSavedManualDebugToken
import com.example.firebase.saveManualDebugToken
import com.example.shamcash.ShamCashPendingStore
import com.example.ui.components.MeezaniCard
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.MeezaniUiState
import com.example.widget.QuickEntryWidget
import com.example.widget.QuickEntryWidgetReceiver
import com.example.widget.SummaryBalanceWidget
import com.example.widget.SummaryBalanceWidgetReceiver
import com.example.widget.WalletsFxWidget
import com.example.widget.WalletsFxWidgetReceiver
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    uiState: MeezaniUiState,
    onAiToggle: (Boolean) -> Unit,
    onSaveSettings: (Double, Double, CurrencyCode, ThemeMode, Int) -> Unit,
    onUpdateWallets: (Map<CurrencyCode, WalletBalance>) -> Unit,
    onExportJsonClick: () -> Unit,
    onImportJsonClick: () -> Unit,
    onImportShamCashReceipt: () -> Unit = {},
    shamCashAutoRecord: Boolean = false,
    shamCashLastNotif: String = "",
    onShamCashAutoRecordToggle: (Boolean) -> Unit = {},
    onShowMessage: (String) -> Unit = {}
) {
    val state = uiState.financeState
    val settings = state.settings
    val sem = LocalSemanticColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var fxTryText by remember(settings.fxTry) {
        mutableStateOf(if (settings.fxTry > 0) formatRawNum(settings.fxTry) else "")
    }
    var fxSypText by remember(settings.fxSyp) {
        mutableStateOf(if (settings.fxSyp > 0) formatRawNum(settings.fxSyp) else "")
    }
    var dispCurrency by remember(settings.displayCurrency) { mutableStateOf(settings.displayCurrency) }
    var themeMode by remember(settings.themeMode) { mutableStateOf(settings.themeMode) }
    var savingsPctText by remember(settings.savingsPercent) { mutableStateOf(settings.savingsPercent.toString()) }

    val walletTexts = remember(state.wallets) {
        mutableStateMapOf<Pair<CurrencyCode, WalletMethod>, String>().apply {
            CurrencyCode.entries.forEach { c ->
                val wb = state.wallets[c] ?: WalletBalance(c)
                WalletMethod.entries.forEach { m ->
                    put(c to m, formatRawNum(wb.amountFor(m)))
                }
            }
        }
    }

    var dispExpanded by remember { mutableStateOf(false) }
    var themeExpanded by remember { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        // 1. AI Economist Card (powered by Firebase AI Logic)
        item {
            MeezaniCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🧠 المحلل الاقتصادي (ذكاء اصطناعي)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (settings.aiEnabled) "مفعّل (يعمل عبر Gemini بدون مفتاح API)" else "متوقف (يستخدم التحليل المحلي)",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (settings.aiEnabled) sem.good else sem.muted
                        )
                    }
                    Switch(
                        checked = settings.aiEnabled,
                        onCheckedChange = onAiToggle,
                        modifier = Modifier.testTag("settings_ai_switch")
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "يجيب عن أي سؤال اقتصادي ومالي اعتماداً على أرقامك. يحتاج إنترنت في وضع الذكاء الاصطناعي، ويعمل التحليل المحلي دائماً دون اتصال.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )

                if (BuildConfig.DEBUG) {
                    var showAppCheckBox by remember { mutableStateOf(false) }
                    var debugTokenInput by remember { mutableStateOf(getSavedManualDebugToken(context)) }
                    var currentModeLabel by remember { mutableStateOf(activeAppCheckMode) }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "التحقق الأمني: $currentModeLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { showAppCheckBox = !showAppCheckBox },
                            modifier = Modifier.testTag("settings_toggle_appcheck_box")
                        ) {
                            Text(if (showAppCheckBox) "إخفاء" else "رمز App Check")
                        }
                    }

                    if (showAppCheckBox) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(13.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "إذا ظهر خطأ App Check على نسخة GitHub، أنشئ Debug Token من Firebase Console ← App Check ← Apps ← Manage debug tokens ثم الصقه هنا:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sem.muted
                                )
                                OutlinedTextField(
                                    value = debugTokenInput,
                                    onValueChange = { debugTokenInput = it },
                                    label = { Text("App Check Debug Token (UUID)") },
                                    placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_appcheck_token_input"),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val ok = saveManualDebugToken(context, debugTokenInput)
                                            currentModeLabel = activeAppCheckMode
                                            onShowMessage(
                                                if (ok) "تم حفظ وتفعيل رمز App Check. جرّب المحلل الذكي الآن (أو أعد فتح التطبيق)."
                                                else "يرجى إدخال رمز Debug Token صالح أولاً."
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .testTag("settings_appcheck_save_btn"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("حفظ وتفعيل")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            clearManualDebugToken(context)
                                            debugTokenInput = ""
                                            currentModeLabel = activeAppCheckMode
                                            onShowMessage("تم مسح الرمز والعودة للتحقق التلقائي.")
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("settings_appcheck_clear_btn"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Text("مسح")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1b. Sham Cash Automatic Recording Card
        item {
            var notifAccessGranted by remember {
                mutableStateOf(ShamCashPendingStore.isNotificationAccessEnabled(context))
            }
            MeezaniCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("⚡ تسجيل تحويلات شام كاش تلقائياً", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (notifAccessGranted) "إذن إشعارات الاستلام مفعّل ✓" else "إذن إشعارات الاستلام غير مفعّل بعد",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (notifAccessGranted) sem.good else sem.warn
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "• عند الإرسال (الباركود): اضغط «مشاركة» على إيصال شام كاش PDF واختر «ميزانيتي».\n• عند الاستلام: يلتقط التطبيق إشعار شام كاش تلقائياً ويضيفه للمحفظة الإلكترونية.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onImportShamCashReceipt,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_import_shamcash_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("استيراد إيصال PDF")
                    }
                    OutlinedButton(
                        onClick = {
                            ShamCashPendingStore.openNotificationAccessSettings(context)
                            notifAccessGranted = ShamCashPendingStore.isNotificationAccessEnabled(context)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_shamcash_notif_access_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(if (notifAccessGranted) "إعدادات الإشعارات" else "تفعيل التقاط الإشعارات")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("تسجيل الوارد تلقائياً فوراً", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = if (shamCashAutoRecord) "يُحفظ الوارد الملتقط مباشرة في شام كاش دون تأكيد يدوي" else "يظهر في الرئيسية للمراجعة بضغطة واحدة",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                    }
                    Switch(
                        checked = shamCashAutoRecord,
                        onCheckedChange = onShamCashAutoRecordToggle,
                        modifier = Modifier.testTag("settings_shamcash_autorecord_switch")
                    )
                }
                if (shamCashLastNotif.isNotBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = "آخر إشعار شام كاش ملتقط: $shamCashLastNotif",
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                    }
                }
            }
        }

        // 2. Local Privacy Notice Card
        item {
            MeezaniCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("🔒 حفظ محلي على جهازك", style = MaterialTheme.typography.titleMedium)
                    Text("محلي فقط", style = MaterialTheme.typography.labelMedium, color = sem.good)
                }
                Spacer(modifier = Modifier.height(8.dp))
                Surface(
                    shape = RoundedCornerShape(13.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Text(
                        text = "حركاتك وأرصدتك تُحفظ على هذا الجهاز فقط، ولا تتم مزامنتها مع أي خادم. استخدم النسخة الاحتياطية JSON بانتظام قبل تغيير الهاتف.",
                        modifier = Modifier.padding(12.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        // 3. Currency, FX & Theme Settings Card
        item {
            MeezaniCard {
                Text("إعدادات العملة والدخل المتغيّر", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "لا نفترض راتباً ثابتاً؛ سجّل أي وارد عند حدوثه من زر الإضافة.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = fxTryText,
                        onValueChange = { fxTryText = it },
                        label = { Text("ليرة تركية (مقابل $)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_fx_try_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(13.dp)
                    )
                    OutlinedTextField(
                        value = fxSypText,
                        onValueChange = { fxSypText = it },
                        label = { Text("ليرة سورية (مقابل $)") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("settings_fx_syp_input"),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(13.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { dispExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_display_currency"),
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Text("العرض: ${dispCurrency.arabicName}", style = MaterialTheme.typography.bodySmall)
                        }
                        DropdownMenu(expanded = dispExpanded, onDismissRequest = { dispExpanded = false }) {
                            CurrencyCode.entries.forEach { c ->
                                DropdownMenuItem(
                                    text = { Text(c.arabicName) },
                                    onClick = {
                                        dispCurrency = c
                                        dispExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        OutlinedButton(
                            onClick = { themeExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("settings_theme_mode"),
                            shape = RoundedCornerShape(13.dp)
                        ) {
                            Text("المظهر: ${themeMode.arabicLabel}", style = MaterialTheme.typography.bodySmall)
                        }
                        DropdownMenu(expanded = themeExpanded, onDismissRequest = { themeExpanded = false }) {
                            ThemeMode.entries.forEach { m ->
                                DropdownMenuItem(
                                    text = { Text(m.arabicLabel) },
                                    onClick = {
                                        themeMode = m
                                        themeExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = savingsPctText,
                    onValueChange = { savingsPctText = it },
                    label = { Text("نسبة الادخار من الوارد ٪") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_savings_percent_input"),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(13.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Button(
                    onClick = {
                        val tryVal = FinanceEngine.normalizeDigitsOnly(fxTryText).replace(',', '.').toDoubleOrNull() ?: 0.0
                        val sypVal = FinanceEngine.normalizeDigitsOnly(fxSypText).replace(',', '.').toDoubleOrNull() ?: 0.0
                        val svVal = FinanceEngine.normalizeDigitsOnly(savingsPctText).toIntOrNull()?.coerceIn(0, 100) ?: 10
                        onSaveSettings(tryVal, sypVal, dispCurrency, themeMode, svVal)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_save_button"),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text("حفظ")
                }
            }
        }

        // 4. Wallets Audit & Update Card
        item {
            MeezaniCard {
                Text("الأرصدة الحالية (جرد وتحديث)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                CurrencyCode.entries.forEach { c ->
                    Text(
                        text = c.arabicName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 6.dp, bottom = 4.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        WalletMethod.entries.forEach { m ->
                            val key = c to m
                            OutlinedTextField(
                                value = walletTexts[key] ?: "0",
                                onValueChange = { walletTexts[key] = it },
                                label = { Text(m.arabicLabel, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("wallet_${c.name}_${m.key}"),
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val map = CurrencyCode.entries.associateWith { c ->
                            WalletBalance(
                                currency = c,
                                cash = FinanceEngine.normalizeDigitsOnly(walletTexts[c to WalletMethod.CASH] ?: "0")
                                    .replace(',', '.').toDoubleOrNull() ?: 0.0,
                                electronic = FinanceEngine.normalizeDigitsOnly(walletTexts[c to WalletMethod.ELECTRONIC] ?: "0")
                                    .replace(',', '.').toDoubleOrNull() ?: 0.0,
                                stash = FinanceEngine.normalizeDigitsOnly(walletTexts[c to WalletMethod.STASH] ?: "0")
                                    .replace(',', '.').toDoubleOrNull() ?: 0.0
                            )
                        }
                        onUpdateWallets(map)
                    },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("settings_update_wallets_button"),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Text("تحديث الأرصدة")
                }
            }
        }

        // 5. JSON Backup Export & Import Card
        item {
            MeezaniCard {
                Text("البيانات والنسخ الاحتياطي", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onExportJsonClick,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_export_json_button"),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text("نسخة احتياطية JSON", style = MaterialTheme.typography.labelMedium)
                    }
                    OutlinedButton(
                        onClick = onImportJsonClick,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("settings_import_json_button"),
                        shape = RoundedCornerShape(13.dp)
                    ) {
                        Text("استيراد JSON", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // 6. Home Screen Widgets Pinning Card
        item {
            MeezaniCard {
                Text("📲 التطبيقات المصغرة للشاشة الرئيسية", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "أضف تطبيقات مصغرة (Widgets) لشاشة هاتفك لتسجيل مصاريفك ومتابعة رصيدك بلمسة واحدة دون فتح التطبيق.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                Spacer(modifier = Modifier.height(10.dp))

                fun requestPin(
                    receiver: Class<out GlanceAppWidgetReceiver>,
                    preview: GlanceAppWidget,
                    previewSize: DpSize
                ) {
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
                        onShowMessage("اضغط مطولاً على الشاشة الرئيسية لإضافة الويدجت")
                        return
                    }
                    scope.launch {
                        val sent = runCatching {
                            GlanceAppWidgetManager(context).requestPinGlanceAppWidget(
                                receiver = receiver,
                                preview = preview,
                                previewState = previewSize
                            )
                        }.getOrDefault(false)
                        onShowMessage(
                            if (sent) "تأكد من نافذة تثبيت الويدجت على الشاشة الرئيسية"
                            else "يمكنك إضافته بالضغط مطولاً على الشاشة الرئيسية ← التطبيقات المصغرة"
                        )
                    }
                }

                WidgetPinRow(
                    title = "الملخص والحد اليومي",
                    subtitle = "الرصيد الإجمالي + الحد الآمن اليومي ومصروف اليوم",
                    tag = "pin_widget_summary",
                    onPinClick = {
                        requestPin(
                            SummaryBalanceWidgetReceiver::class.java,
                            SummaryBalanceWidget(),
                            DpSize(250.dp, 140.dp)
                        )
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                WidgetPinRow(
                    title = "التسجيل السريع بلمسة",
                    subtitle = "أكثر مصاريفك تكراراً مع اختيار وسيلة الدفع تلقائياً",
                    tag = "pin_widget_quick",
                    onPinClick = {
                        requestPin(
                            QuickEntryWidgetReceiver::class.java,
                            QuickEntryWidget(),
                            DpSize(260.dp, 150.dp)
                        )
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
                WidgetPinRow(
                    title = "المحافظ وأسعار الصرف",
                    subtitle = "أرصدة USD و TRY و SYP وأسعار الصرف والأهداف",
                    tag = "pin_widget_wallets",
                    onPinClick = {
                        requestPin(
                            WalletsFxWidgetReceiver::class.java,
                            WalletsFxWidget(),
                            DpSize(260.dp, 155.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun WidgetPinRow(
    title: String,
    subtitle: String,
    tag: String,
    onPinClick: () -> Unit
) {
    val sem = LocalSemanticColors.current
    Surface(
        shape = RoundedCornerShape(13.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = sem.muted)
            }
            FilledTonalButton(
                onClick = onPinClick,
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag(tag),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("إضافة", style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

private fun formatRawNum(v: Double): String {
    return if (v % 1.0 == 0.0) v.toLong().toString() else v.toString()
}
