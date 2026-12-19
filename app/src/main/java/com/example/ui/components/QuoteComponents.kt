package com.example.ui.components

import android.Manifest
import android.app.TimePickerDialog
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FormatQuote
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.eink.EInkSettings
import com.example.quotes.QuoteItem
import com.example.quotes.QuoteNotificationHelper
import com.example.quotes.QuoteNotifyMode
import com.example.quotes.QuoteSchedulerMath
import com.example.ui.theme.LiterataFamily
import com.example.ui.theme.LocalEInkTone

@Composable
fun QuoteHomeCard(
    quote: QuoteItem,
    scheduleSummary: String,
    onRefreshQuote: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tone = LocalEInkTone.current

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_quote_card"),
        shape = RoundedCornerShape(6.dp),
        color = tone.surfaceElevated,
        border = BorderStroke(1.dp, tone.hairline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
        ) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .fillMaxHeight()
                    .background(tone.inkPrimary)
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.FormatQuote,
                            contentDescription = null,
                            tint = tone.inkSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Trích dẫn hôm nay",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = tone.inkSecondary
                        )
                    }
                    IconButton(
                        onClick = onRefreshQuote,
                        modifier = Modifier.testTag("quote_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Đổi câu trích dẫn khác",
                            tint = tone.inkPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Text(
                    text = "“${quote.quote}”",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = LiterataFamily,
                        fontStyle = FontStyle.Italic,
                        fontSize = 15.sp,
                        lineHeight = 22.sp
                    ),
                    color = tone.inkPrimary,
                    modifier = Modifier.padding(end = 8.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(end = 8.dp, top = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "— ${quote.author}",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                        color = tone.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = scheduleSummary,
                        style = MaterialTheme.typography.labelSmall,
                        color = tone.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun QuoteSettingsSection(
    settings: EInkSettings,
    onUpdate: ((EInkSettings) -> EInkSettings) -> Unit,
    onSendTestNotification: () -> Unit
) {
    val context = LocalContext.current
    val tone = LocalEInkTone.current

    var statusNotice by remember { mutableStateOf<String?>(null) }
    var pendingAction by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            when (pendingAction) {
                "enable" -> {
                    onUpdate { it.copy(quoteNotificationsEnabled = true) }
                    statusNotice = "Đã bật thông báo nhắc đọc sách."
                }
                "test" -> {
                    onSendTestNotification()
                    statusNotice = "Đã gửi thông báo thử với câu trích dẫn hiện tại."
                }
            }
        } else {
            if (pendingAction == "enable") {
                onUpdate { it.copy(quoteNotificationsEnabled = false) }
            }
            statusNotice = "Chưa có quyền thông báo. Vui lòng cho phép trong Cài đặt hệ thống."
        }
        pendingAction = null
    }

    val notifyMode = QuoteNotifyMode.fromId(settings.quoteNotifyMode)
    val formattedTime = QuoteSchedulerMath.formatTime(
        settings.quoteNotifyHour,
        settings.quoteNotifyMinute
    )
    val isDefaultTime = settings.quoteNotifyHour == QuoteSchedulerMath.DEFAULT_NOTIFY_HOUR &&
        settings.quoteNotifyMinute == QuoteSchedulerMath.DEFAULT_NOTIFY_MINUTE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("quote_settings_section"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Trích dẫn & Nhắc đọc sách",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = tone.inkSecondary,
            modifier = Modifier.padding(top = 4.dp)
        )

        Text(
            text = "Chu kỳ đổi câu trích dẫn",
            style = MaterialTheme.typography.bodyMedium,
            color = tone.inkPrimary
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuoteSchedulerMath.ALLOWED_INTERVALS_HOURS.forEach { hours ->
                val selected = settings.quoteIntervalHours == hours
                val label = if (hours == 24) "24 giờ (mặc định)" else "$hours giờ"
                Surface(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("quote_interval_${hours}h")
                        .clickable {
                            onUpdate { it.copy(quoteIntervalHours = hours) }
                            statusNotice = "Đã đặt chu kỳ đổi câu trích dẫn mỗi $hours giờ."
                        },
                    shape = RoundedCornerShape(4.dp),
                    color = if (selected) tone.inkPrimary else tone.surfaceElevated,
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (selected) tone.inkPrimary else tone.hairline
                    )
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) tone.paperBase else tone.inkPrimary
                        )
                    }
                }
            }
        }

        // Toggle notification on/off
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable {
                    val target = !settings.quoteNotificationsEnabled
                    if (target && !QuoteNotificationHelper.hasNotificationPermission(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        pendingAction = "enable"
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onUpdate { it.copy(quoteNotificationsEnabled = target) }
                        statusNotice = if (target) {
                            "Đã bật thông báo nhắc đọc sách."
                        } else {
                            "Đã tắt thông báo nhắc đọc sách."
                        }
                    }
                }
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Gửi thông báo bên ngoài",
                    style = MaterialTheme.typography.bodyMedium,
                    color = tone.inkPrimary
                )
                Text(
                    text = "Hiển thị trích dẫn nhắc bạn mở sách",
                    style = MaterialTheme.typography.bodySmall,
                    color = tone.inkSecondary
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = settings.quoteNotificationsEnabled,
                onCheckedChange = { checked ->
                    if (checked && !QuoteNotificationHelper.hasNotificationPermission(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        pendingAction = "enable"
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onUpdate { it.copy(quoteNotificationsEnabled = checked) }
                        statusNotice = if (checked) {
                            "Đã bật thông báo nhắc đọc sách."
                        } else {
                            "Đã tắt thông báo nhắc đọc sách."
                        }
                    }
                },
                modifier = Modifier.testTag("switch_quote_notifications"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = tone.paperBase,
                    checkedTrackColor = tone.inkPrimary,
                    uncheckedThumbColor = tone.inkSecondary,
                    uncheckedTrackColor = tone.surfaceElevated,
                    uncheckedBorderColor = tone.hairline
                )
            )
        }

        if (settings.quoteNotificationsEnabled) {
            Text(
                text = "Chế độ thông báo",
                style = MaterialTheme.typography.bodyMedium,
                color = tone.inkPrimary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuoteNotifyMode.entries.forEach { mode ->
                    val selected = notifyMode == mode
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("quote_notify_mode_${mode.id}")
                            .clickable {
                                onUpdate { it.copy(quoteNotifyMode = mode.id) }
                                statusNotice = if (mode == QuoteNotifyMode.FIXED_TIME) {
                                    "Chỉ nhắc lúc $formattedTime với câu đang hiển thị."
                                } else {
                                    "Nhắc mỗi khi đổi câu trích dẫn (${settings.quoteIntervalHours} giờ/lần)."
                                }
                            },
                        shape = RoundedCornerShape(4.dp),
                        color = if (selected) tone.inkPrimary else tone.surfaceElevated,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) tone.inkPrimary else tone.hairline
                        )
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) tone.paperBase else tone.inkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (notifyMode == QuoteNotifyMode.FIXED_TIME) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("quote_time_picker_row")
                        .clickable {
                            TimePickerDialog(
                                context,
                                { _, selectedHour, selectedMinute ->
                                    onUpdate {
                                        it.copy(
                                            quoteNotifyHour = selectedHour,
                                            quoteNotifyMinute = selectedMinute
                                        )
                                    }
                                    statusNotice = "Đã đặt giờ nhắc: ${
                                        QuoteSchedulerMath.formatTime(selectedHour, selectedMinute)
                                    }"
                                },
                                settings.quoteNotifyHour,
                                settings.quoteNotifyMinute,
                                true
                            ).show()
                        },
                    shape = RoundedCornerShape(4.dp),
                    color = tone.surfaceElevated,
                    border = BorderStroke(1.dp, tone.hairline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Schedule,
                                contentDescription = null,
                                tint = tone.inkSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Khung giờ nhắc mỗi ngày",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = tone.inkPrimary
                                )
                                Text(
                                    text = "Gửi câu đang hiển thị vào giờ này",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = tone.inkSecondary
                                )
                            }
                        }
                        Text(
                            text = if (isDefaultTime) "$formattedTime (mặc định)" else formattedTime,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = tone.inkPrimary
                        )
                    }
                }
            } else {
                Text(
                    text = "Hệ thống sẽ tự đổi sang câu ngẫu nhiên mới và gửi thông báo mỗi ${settings.quoteIntervalHours} giờ.",
                    style = MaterialTheme.typography.bodySmall,
                    color = tone.inkSecondary
                )
            }

            OutlinedButton(
                onClick = {
                    if (!QuoteNotificationHelper.hasNotificationPermission(context) &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                    ) {
                        pendingAction = "test"
                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        onSendTestNotification()
                        statusNotice = "Đã gửi thông báo thử với câu trích dẫn hiện tại."
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("quote_test_notification_button"),
                shape = RoundedCornerShape(4.dp),
                border = BorderStroke(1.dp, tone.inkPrimary),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = tone.inkPrimary)
            ) {
                Icon(
                    imageVector = Icons.Filled.NotificationsActive,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Gửi thử thông báo ngay",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }

        if (!statusNotice.isNullOrBlank()) {
            Text(
                text = statusNotice.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = tone.inkSecondary,
                modifier = Modifier.testTag("quote_settings_status")
            )
        }
    }
}
