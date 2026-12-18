package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.repository.CircuitBreakerState
import com.example.ui.components.MeezaniCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.LocalSemanticColors
import com.example.ui.viewmodel.SystemHealthUiState

@Composable
fun HealthCheckScreen(
    healthState: SystemHealthUiState,
    onRefresh: () -> Unit,
    onCreateBackupNow: () -> Unit,
    onTestBackupRestore: () -> Unit,
    onRestoreLatestBackup: () -> Unit,
    onRunCleanupNow: () -> Unit,
    onCompressPhotoToWebp: (Uri) -> Unit,
    onResetCircuitBreaker: () -> Unit,
    onUpdateAiCap: (Int) -> Unit,
    onSaveSentryDsn: (String) -> Unit,
    onSendTestMonitorEvent: () -> Unit
) {
    val sem = LocalSemanticColors.current
    var sentryDsnInput by remember(healthState.sentryDsn) { mutableStateOf(healthState.sentryDsn) }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onCompressPhotoToWebp(uri)
        }
    }

    val db = healthState.dbHealth
    val ai = healthState.aiOpsStatus
    val overallHealthy = (db?.pingOk == true) && ai.circuitState != CircuitBreakerState.OPEN

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 36.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Overall Status Banner
        item {
            MeezaniCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("🩺 صفحة فحص صحة النظام", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (healthState.checkedAtIso.isNotBlank()) {
                                "آخر فحص: ${healthState.checkedAtIso}"
                            } else "جاري الفحص...",
                            style = MaterialTheme.typography.labelSmall,
                            color = sem.muted
                        )
                    }
                    StatusPill(
                        text = if (overallHealthy) "سليم (200 OK)" else "تحذير / حماية",
                        color = if (overallHealthy) sem.onGoodContainer else sem.onWarnContainer,
                        containerColor = if (overallHealthy) sem.goodContainer else sem.warnContainer
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                FilledTonalButton(
                    onClick = onRefresh,
                    enabled = !healthState.isLoading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("health_refresh_button"),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(if (healthState.isLoading) "جاري التشغيل..." else "تشغيل فحص شامل الآن")
                }
            }
        }

        // 2. Database Pool & Indexes Status
        item {
            MeezaniCard {
                Text("🗄️ قاعدة البيانات (Room WAL & Indexes)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                MetricRow("حالة الاستجابة (Ping)", if (db?.pingOk == true) "متصل (${db.pingLatencyMs} ms)" else "غير متاح")
                MetricRow("وضع التوازي (Connection Pool)", "WAL مفعّل · 4 قراءة / 2 كتابة")
                MetricRow("إجمالي الحركات المفهرسة", "${db?.transactionCount ?: 0} حركة")
                MetricRow("إجمالي الديون المفهرسة", "${db?.debtCount ?: 0} سجل")
                MetricRow("حجم القاعدة + سجل WAL", "${db?.dbSizeKb ?: 0} KB + ${db?.walSizeKb ?: 0} KB")
            }
        }

        // 3. AI Resilience, Response Cache & Billing Quota
        item {
            MeezaniCard {
                Text("🤖 المحلل الذكي، الكاش، وحدّ الإنفاق", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                MetricRow("قاطع الحماية (Circuit Breaker)", ai.circuitState.arabicLabel)
                MetricRow("إصابة الكاش / الاستعلامات الجديدة", "${ai.cacheHits} من الكاش · ${ai.cacheMisses} جديد")
                MetricRow("سجلات الكاش المخزنة (L2 Room)", "${db?.aiCacheEntries ?: 0} عنصر")
                Spacer(modifier = Modifier.height(6.dp))
                val progress = if (ai.dailyRequestCap > 0) {
                    (ai.dailyRequestsUsed.toFloat() / ai.dailyRequestCap.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Text(
                    text = "استهلاك اليوم: ${ai.dailyRequestsUsed} / ${ai.dailyRequestCap} طلب",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(20, 40, 80).forEach { preset ->
                        OutlinedButton(
                            onClick = { onUpdateAiCap(preset) },
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("health_ai_cap_$preset"),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("حد $preset")
                        }
                    }
                }
                if (ai.circuitState != CircuitBreakerState.CLOSED) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onResetCircuitBreaker,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("إعادة تفعيل الاتصال السحابي")
                    }
                }
            }
        }

        // 4. Daily Backups & Safe Restore Test
        item {
            MeezaniCard {
                Text("💾 النسخ الاحتياطي اليومي واختبار الاستعادة", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "يحتفظ التطبيق بآخر 7 نسخ يومية مضمونة، ويمكنك اختبار سلامتها بدون مسح بياناتك الحالية:",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (healthState.dailyBackups.isEmpty()) {
                    Text("لا توجد نسخ يومية محفوظة بعد.", style = MaterialTheme.typography.bodySmall, color = sem.muted)
                } else {
                    healthState.dailyBackups.take(4).forEachIndexed { idx, b ->
                        MetricRow(
                            "نسخة ${b.dateLabel}",
                            "${(b.sizeBytes / 1024L).coerceAtLeast(1)} KB"
                        )
                        if (idx < minOf(3, healthState.dailyBackups.lastIndex)) {
                            HorizontalDivider(color = sem.cardBorder.copy(alpha = 0.5f))
                        }
                    }
                }
                healthState.lastBackupTestMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = sem.goodContainer
                    ) {
                        Text(
                            text = msg,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.onGoodContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onCreateBackupNow,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("health_create_backup_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("نسخة الآن")
                    }
                    OutlinedButton(
                        onClick = onTestBackupRestore,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("health_test_restore_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("تجربة الاستعادة")
                    }
                }
                if (healthState.dailyBackups.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    OutlinedButton(
                        onClick = onRestoreLatestBackup,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("health_restore_latest_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("استعادة آخر نسخة يومية (${healthState.dailyBackups.first().dateLabel})")
                    }
                }
            }
        }

        // 5. WebP Media Optimizer & Auto Retention Cleanup
        item {
            MeezaniCard {
                Text("🖼️ ضغط الصور إلى WebP وتنظيف السجلات", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "أي صورة إيصال تُقلّص لحد 1280px وتُحوّل إلى WebP تلقائياً قبل التخزين، كما تُحذف السجلات والملفات المؤقتة الأقدم من 7-14 يوماً.",
                    style = MaterialTheme.typography.bodySmall,
                    color = sem.muted
                )
                healthState.lastWebpTestMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(shape = RoundedCornerShape(10.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                        Text(msg, modifier = Modifier.padding(10.dp), style = MaterialTheme.typography.bodySmall)
                    }
                }
                healthState.lastCleanupMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(shape = RoundedCornerShape(10.dp), color = sem.goodContainer) {
                        Text(
                            msg,
                            modifier = Modifier.padding(10.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = sem.onGoodContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("health_webp_test_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("تجربة ضغط WebP")
                    }
                    FilledTonalButton(
                        onClick = onRunCleanupNow,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("health_cleanup_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("تنظيف تلقائي الآن")
                    }
                }
            }
        }

        // 6. Error Tracking (Sentry + Local Telemetry)
        item {
            MeezaniCard {
                Text("🚨 مراقبة الأخطاء (Sentry & Telemetry)", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                MetricRow("حالة Sentry DSN", if (healthState.sentryConfigured) "مربوط ✓" else "مراقبة محلية (DSN غير مضاف)")
                MetricRow("أخطاء مسجلة (آخر 14 يوماً)", "${db?.errorEventCount ?: 0} خطأ")
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = sentryDsnInput,
                    onValueChange = { sentryDsnInput = it },
                    label = { Text("Sentry DSN (اختياري)") },
                    placeholder = { Text("https://key@o0.ingest.sentry.io/0") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { onSaveSentryDsn(sentryDsnInput) },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("حفظ DSN")
                    }
                    OutlinedButton(
                        onClick = onSendTestMonitorEvent,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("اختبار تنبيه")
                    }
                }
                if (healthState.recentTelemetry.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text("آخر الأحداث المسجلة:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(4.dp))
                    healthState.recentTelemetry.take(5).forEach { ev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "[${ev.level}] ${ev.tag}: ${ev.message}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ev.level == "ERROR") sem.alert else sem.muted,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricRow(label: String, value: String) {
    val sem = LocalSemanticColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = sem.muted)
        Spacer(modifier = Modifier.width(8.dp))
        Text(text = value, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
    }
}
