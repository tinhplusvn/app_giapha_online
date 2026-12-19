package com.example.ui.screens

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.model.FamilyPerson
import com.example.data.model.UpcomingAnniversary
import com.example.data.model.UserProfile
import com.example.lunar.SolarDate
import com.example.lunar.VietnameseLunarCalendar
import com.example.notification.AnniversaryNotificationHelper

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AnniversaryScreen(
    clanName: String,
    anniversaries: List<UpcomingAnniversary>,
    userProfile: UserProfile?,
    onUpdatePrefs: (enabled: Boolean, daysBefore: Long) -> Unit,
    onTogglePersonReminder: (personId: String, enabled: Boolean) -> Unit,
    onSelectPerson: (FamilyPerson) -> Unit,
    onNotifyMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val notificationsEnabled = userProfile?.notificationsEnabled ?: true
    val daysBefore = userProfile?.reminderDaysBefore ?: 3L
    val todayLunar = remember { VietnameseLunarCalendar.convertSolar2Lunar(SolarDate.today()) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onNotifyMessage("Đã cấp quyền thông báo ngày giỗ!")
        } else {
            onNotifyMessage("Bạn có thể bật quyền thông báo trong Cài đặt thiết bị.")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text(
                    text = "Lịch Ngày Giỗ",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Hôm nay: ${todayLunar.formatFull()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Next upcoming hero card
        val nextItem = anniversaries.firstOrNull()
        if (nextItem != null) {
            item {
                NextAnniversaryHeroCard(
                    item = nextItem,
                    onAddToCalendar = { AnniversaryNotificationHelper.addAnniversaryToCalendar(context, nextItem) },
                    onShare = {
                        val msg = AnniversaryNotificationHelper.formatShareAnniversaryMessage(clanName, nextItem)
                        AnniversaryNotificationHelper.shareText(context, msg, "Báo tin ngày giỗ")
                    },
                    onClick = { onSelectPerson(nextItem.person) }
                )
            }
        }

        // Global notification settings
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = if (notificationsEnabled) Icons.Filled.NotificationsActive
                                else Icons.Filled.NotificationsOff,
                                contentDescription = null,
                                tint = if (notificationsEnabled) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Tự động nhắc lịch giỗ",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Gửi thông báo lúc 7:30 sáng trước ngày giỗ",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = notificationsEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !AnniversaryNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                                onUpdatePrefs(enabled, daysBefore)
                            },
                            modifier = Modifier.testTag("toggle_all_reminders")
                        )
                    }

                    if (notificationsEnabled) {
                        Text(
                            text = "Nhắc trước bao nhiêu ngày?",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0L to "Đúng ngày", 1L to "1 ngày", 3L to "3 ngày", 7L to "7 ngày").forEach { (d, label) ->
                                FilterChip(
                                    selected = daysBefore == d,
                                    onClick = { onUpdatePrefs(true, d) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    !AnniversaryNotificationHelper.hasNotificationPermission(context)
                                ) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                } else {
                                    val target = nextItem
                                    val ok = AnniversaryNotificationHelper.showNotificationNow(
                                        context = context,
                                        title = if (target != null) "Nhắc ngày giỗ: ${target.person.fullName}"
                                        else "Thông báo Gia Phả $clanName",
                                        body = if (target != null) {
                                            "${target.countdownLabel()} là giỗ ${target.person.fullName} (${target.person.lunarAnniversaryLabel()} — DL ${target.nextSolarDate.formatShort()})."
                                        } else {
                                            "Hệ thống thông báo ngày giỗ đang hoạt động tốt!"
                                        }
                                    )
                                    onNotifyMessage(
                                        if (ok) "Đã gửi thông báo thử trên thanh trạng thái!"
                                        else "Chưa thể hiển thị thông báo. Hãy cấp quyền Thông báo."
                                    )
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("test_notification_button")
                        ) {
                            Icon(Icons.Outlined.AutoAwesome, null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Gửi thông báo nhắc giỗ thử")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Danh sách ngày giỗ trong năm (${anniversaries.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        if (anniversaries.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Chưa có thông tin ngày giỗ Âm lịch nào. Hãy cập nhật trạng thái “Đã mất” cùng ngày/tháng Âm lịch cho tổ tiên trong tab Gia Phả.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(24.dp)
                    )
                }
            }
        } else {
            items(anniversaries, key = { it.person.id }) { item ->
                AnniversaryRowCard(
                    item = item,
                    onClick = { onSelectPerson(item.person) },
                    onToggleReminder = { onTogglePersonReminder(item.person.id, it) },
                    onAddCalendar = { AnniversaryNotificationHelper.addAnniversaryToCalendar(context, item) },
                    onShare = {
                        val msg = AnniversaryNotificationHelper.formatShareAnniversaryMessage(clanName, item)
                        AnniversaryNotificationHelper.shareText(context, msg, "Báo tin ngày giỗ")
                    }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun NextAnniversaryHeroCard(
    item: UpcomingAnniversary,
    onAddToCalendar: () -> Unit,
    onShare: () -> Unit,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFF8E2A20), Color(0xFF541610))
                    )
                )
                .padding(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Color(0xFFE5B95C).copy(alpha = 0.22f)
                    ) {
                        Text(
                            text = "NGÀY GIỖ SẮP TỚI NHẤT",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFF6E7C4),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFFE5B95C)
                    ) {
                        Text(
                            text = item.countdownLabel(),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF362403),
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }

                Text(
                    text = item.person.fullName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Text(
                    text = "Âm lịch: ${item.person.lunarAnniversaryLabel()}  •  Dương lịch: ${item.nextSolarDate.formatShort()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFF6E7C4)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onAddToCalendar,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF5E1912)
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CalendarMonth, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Thêm Lịch")
                    }
                    OutlinedButton(
                        onClick = onShare,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        border = BorderStroke(1.dp, Color(0xFFE5B95C).copy(alpha = 0.65f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Share, null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Báo cả họ")
                    }
                }
            }
        }
    }
}

@Composable
private fun AnniversaryRowCard(
    item: UpcomingAnniversary,
    onClick: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onAddCalendar: () -> Unit,
    onShare: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (item.daysUntil <= 7) MaterialTheme.colorScheme.primaryContainer
                    else MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.width(60.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "%02d".format(item.person.deathLunarDay ?: 1),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (item.daysUntil <= 7) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = "Th${item.person.deathLunarMonth ?: 1} ÂL",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.person.fullName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "Dương lịch: ${item.nextSolarDate.formatShort()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.countdownLabel(),
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.daysUntil <= 7) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Switch(
                    checked = item.person.reminderEnabled,
                    onCheckedChange = onToggleReminder
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onAddCalendar) {
                    Icon(
                        Icons.Filled.CalendarMonth,
                        contentDescription = "Thêm vào lịch điện thoại",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(onClick = onShare) {
                    Icon(
                        Icons.Filled.Share,
                        contentDescription = "Chia sẻ lời nhắc ngày giỗ",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}
