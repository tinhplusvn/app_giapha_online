package com.example.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.Clan
import com.example.data.model.ClanMember
import com.example.data.model.FamilyPerson
import com.example.data.model.Gender
import com.example.data.model.LifeStatus
import com.example.data.model.PostCategory
import com.example.data.model.UpcomingAnniversary
import com.example.lunar.VietnameseLunarCalendar
import com.example.notification.AnniversaryNotificationHelper

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PersonDetailSheet(
    person: FamilyPerson,
    allPeople: List<FamilyPerson>,
    clanName: String,
    onDismiss: () -> Unit,
    onSelectPerson: (FamilyPerson) -> Unit,
    onEdit: (FamilyPerson) -> Unit,
    onDelete: (FamilyPerson) -> Unit,
    onToggleReminder: (String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var showConfirmDelete by remember { mutableStateOf(false) }

    val father = allPeople.firstOrNull { it.id == person.fatherId }
    val mother = allPeople.firstOrNull { it.id == person.motherId }
    val spouse = allPeople.firstOrNull { it.id == person.spouseId }
        ?: allPeople.firstOrNull { it.spouseId == person.id }
    val children = allPeople.filter { it.fatherId == person.id || it.motherId == person.id }

    val upcoming = remember(person) {
        if (person.hasLunarAnniversary) {
            val (nextSolar, days) = VietnameseLunarCalendar.nextAnniversaryOccurrence(
                (person.deathLunarDay ?: 1L).toInt(),
                (person.deathLunarMonth ?: 1L).toInt()
            )
            UpcomingAnniversary(person, nextSolar, days)
        } else null
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = CircleShape,
                    color = if (person.parsedStatus == LifeStatus.DECEASED)
                        MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier.size(60.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = person.fullName.trim().split(" ").lastOrNull()?.take(1)?.uppercase() ?: "?",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (person.parsedStatus == LifeStatus.DECEASED)
                                MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = person.fullName,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InfoBadge("Đời ${person.generation}")
                        InfoBadge(person.parsedGender.label)
                        InfoBadge(
                            person.parsedStatus.label,
                            isWarm = person.parsedStatus == LifeStatus.DECEASED
                        )
                        if (!person.roleLabel.isNullOrBlank()) {
                            InfoBadge(person.roleLabel)
                        }
                    }
                }
            }

            if (upcoming != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Filled.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Ngày giỗ ${person.lunarAnniversaryLabel()}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Switch(
                                checked = person.reminderEnabled,
                                onCheckedChange = { onToggleReminder(person.id, it) }
                            )
                        }
                        Text(
                            text = "Dương lịch tiếp theo: ${upcoming.nextSolarDate.formatShort()} (${upcoming.countdownLabel()})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { AnniversaryNotificationHelper.addAnniversaryToCalendar(context, upcoming) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.CalendarMonth, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Lưu Lịch")
                            }
                            OutlinedButton(
                                onClick = {
                                    val msg = AnniversaryNotificationHelper.formatShareAnniversaryMessage(clanName, upcoming)
                                    AnniversaryNotificationHelper.shareText(context, msg, "Chia sẻ ngày giỗ")
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Share, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Báo tin giỗ")
                            }
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (person.yearsSpan().isNotEmpty()) {
                        DetailInfoRow("Năm sinh / mất", person.yearsSpan())
                    }
                    if (!person.birthDateText.isNullOrBlank()) {
                        DetailInfoRow("Ngày sinh", person.birthDateText)
                    }
                    if (!person.deathDateSolar.isNullOrBlank()) {
                        DetailInfoRow("Ngày mất (DL)", person.deathDateSolar)
                    }
                    if (!person.branch.isNullOrBlank()) {
                        DetailInfoRow("Chi phái", person.branch)
                    }
                    if (!person.hometown.isNullOrBlank()) {
                        DetailInfoRow("Quê quán", person.hometown)
                    }
                    if (!person.phone.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            DetailInfoRow("Liên hệ", person.phone)
                            TextButton(onClick = { AnniversaryNotificationHelper.dialPhone(context, person.phone) }) {
                                Icon(Icons.Filled.Call, null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Gọi")
                            }
                        }
                    }
                }
            }

            if (!person.bio.isNullOrBlank()) {
                Column {
                    Text(
                        text = "Tiểu sử & Ghi chép",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = person.bio,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (father != null || mother != null || spouse != null || children.isNotEmpty()) {
                HorizontalDivider()
                Text(
                    text = "Quan hệ gia đình",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    father?.let { RelationChipRow("Cha", it, onSelectPerson) }
                    mother?.let { RelationChipRow("Mẹ", it, onSelectPerson) }
                    spouse?.let { RelationChipRow(if (person.parsedGender == Gender.MALE) "Vợ" else "Chồng", it, onSelectPerson) }
                    if (children.isNotEmpty()) {
                        Text(
                            text = "Con cái (${children.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            children.forEach { child ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.clickable { onSelectPerson(child) }
                                ) {
                                    Text(
                                        text = child.fullName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showConfirmDelete = true },
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Delete, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Xóa")
                }
                Button(
                    onClick = { onEdit(person) },
                    modifier = Modifier
                        .weight(1.5f)
                        .testTag("edit_person_button")
                ) {
                    Icon(Icons.Filled.Edit, null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chỉnh sửa")
                }
            }
        }
    }

    if (showConfirmDelete) {
        AlertDialog(
            onDismissRequest = { showConfirmDelete = false },
            title = { Text("Xóa khỏi gia phả?") },
            text = { Text("Bạn có chắc muốn xóa hồ sơ \"${person.fullName}\" khỏi cây gia phả? Hành động này không thể hoàn tác.") },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDelete = false
                        onDelete(person)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Xóa")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDelete = false }) { Text("Hủy") }
            }
        )
    }
}

@Composable
private fun InfoBadge(text: String, isWarm: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = if (isWarm) MaterialTheme.colorScheme.secondaryContainer
        else MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = if (isWarm) MaterialTheme.colorScheme.onSecondaryContainer
            else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun DetailInfoRow(label: String, value: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Medium
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun RelationChipRow(role: String, target: FamilyPerson, onClick: (FamilyPerson) -> Unit) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick(target) }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (role == "Vợ" || role == "Chồng") Icons.Filled.Favorite else Icons.Filled.FamilyRestroom,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = role,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.width(56.dp)
            )
            Text(
                text = "${target.fullName} (Đời ${target.generation})",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonFormSheet(
    editingPerson: FamilyPerson?,
    allPeople: List<FamilyPerson>,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        existingId: String?,
        fullName: String,
        roleLabel: String?,
        generation: Long,
        gender: Gender,
        lifeStatus: LifeStatus,
        fatherId: String?,
        motherId: String?,
        spouseId: String?,
        birthYear: Long?,
        birthDateText: String?,
        deathYear: Long?,
        deathDateSolar: String?,
        deathLunarDay: Long?,
        deathLunarMonth: Long?,
        hometown: String?,
        branch: String?,
        phone: String?,
        bio: String?,
        reminderEnabled: Boolean
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var fullName by remember(editingPerson) { mutableStateOf(editingPerson?.fullName.orEmpty()) }
    var roleLabel by remember(editingPerson) { mutableStateOf(editingPerson?.roleLabel.orEmpty()) }
    var generationText by remember(editingPerson) { mutableStateOf((editingPerson?.generation ?: 1L).toString()) }
    var gender by remember(editingPerson) { mutableStateOf(editingPerson?.parsedGender ?: Gender.MALE) }
    var lifeStatus by remember(editingPerson) { mutableStateOf(editingPerson?.parsedStatus ?: LifeStatus.LIVING) }
    var fatherId by remember(editingPerson) { mutableStateOf(editingPerson?.fatherId) }
    var motherId by remember(editingPerson) { mutableStateOf(editingPerson?.motherId) }
    var spouseId by remember(editingPerson) { mutableStateOf(editingPerson?.spouseId) }
    var birthYearText by remember(editingPerson) { mutableStateOf(editingPerson?.birthYear?.toString().orEmpty()) }
    var birthDateText by remember(editingPerson) { mutableStateOf(editingPerson?.birthDateText.orEmpty()) }
    var deathYearText by remember(editingPerson) { mutableStateOf(editingPerson?.deathYear?.toString().orEmpty()) }
    var deathDateSolar by remember(editingPerson) { mutableStateOf(editingPerson?.deathDateSolar.orEmpty()) }
    var deathLunarDayText by remember(editingPerson) { mutableStateOf(editingPerson?.deathLunarDay?.toString().orEmpty()) }
    var deathLunarMonthText by remember(editingPerson) { mutableStateOf(editingPerson?.deathLunarMonth?.toString().orEmpty()) }
    var hometown by remember(editingPerson) { mutableStateOf(editingPerson?.hometown.orEmpty()) }
    var branch by remember(editingPerson) { mutableStateOf(editingPerson?.branch.orEmpty()) }
    var phone by remember(editingPerson) { mutableStateOf(editingPerson?.phone.orEmpty()) }
    var bio by remember(editingPerson) { mutableStateOf(editingPerson?.bio.orEmpty()) }
    var reminderEnabled by remember(editingPerson) { mutableStateOf(editingPerson?.reminderEnabled ?: true) }

    val candidates = remember(allPeople, editingPerson) {
        allPeople.filter { it.id != editingPerson?.id }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (editingPerson == null) "Thêm thành viên gia phả" else "Chỉnh sửa thông tin",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )

            OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Họ và tên *") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("person_fullname_input")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = generationText,
                    onValueChange = { generationText = it.filter(Char::isDigit).take(2) },
                    label = { Text("Đời thứ *") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(0.9f)
                )
                OutlinedTextField(
                    value = roleLabel,
                    onValueChange = { roleLabel = it },
                    label = { Text("Vai vế (tùy chọn)") },
                    placeholder = { Text("VD: Trưởng chi") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Gender.entries.forEach { g ->
                    FilterChip(
                        selected = gender == g,
                        onClick = { gender = g },
                        label = { Text(g.label) }
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                LifeStatus.entries.forEach { s ->
                    FilterChip(
                        selected = lifeStatus == s,
                        onClick = { lifeStatus = s },
                        label = { Text(s.label) }
                    )
                }
            }

            PersonDropdownPicker(
                label = "Cha",
                selectedId = fatherId,
                options = candidates.filter { it.parsedGender == Gender.MALE },
                onSelect = { fatherId = it }
            )
            PersonDropdownPicker(
                label = "Mẹ",
                selectedId = motherId,
                options = candidates.filter { it.parsedGender == Gender.FEMALE },
                onSelect = { motherId = it }
            )
            PersonDropdownPicker(
                label = "Vợ / Chồng",
                selectedId = spouseId,
                options = candidates,
                onSelect = { spouseId = it }
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = birthYearText,
                    onValueChange = { birthYearText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Năm sinh") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = birthDateText,
                    onValueChange = { birthDateText = it },
                    label = { Text("Ngày sinh") },
                    placeholder = { Text("DD/MM/YYYY") },
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
            }

            if (lifeStatus == LifeStatus.DECEASED) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Thông tin ngày giỗ Âm lịch",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = deathLunarDayText,
                                onValueChange = { deathLunarDayText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Ngày ÂL (1-30)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = deathLunarMonthText,
                                onValueChange = { deathLunarMonthText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Tháng ÂL (1-12)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = deathYearText,
                                onValueChange = { deathYearText = it.filter(Char::isDigit).take(4) },
                                label = { Text("Năm mất") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = deathDateSolar,
                                onValueChange = { deathDateSolar = it },
                                label = { Text("Ngày mất (DL)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.2f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Bật nhắc nhở ngày giỗ",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Switch(
                                checked = reminderEnabled,
                                onCheckedChange = { reminderEnabled = it }
                            )
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = branch,
                    onValueChange = { branch = it },
                    label = { Text("Chi / Nhánh") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Số điện thoại") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.weight(1.2f)
                )
            }

            OutlinedTextField(
                value = hometown,
                onValueChange = { hometown = it },
                label = { Text("Quê quán") },
                leadingIcon = { Icon(Icons.Filled.LocationOn, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = bio,
                onValueChange = { bio = it },
                label = { Text("Tiểu sử / Lời dặn con cháu") },
                minLines = 2,
                maxLines = 4,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = {
                    onSave(
                        editingPerson?.id,
                        fullName,
                        roleLabel,
                        generationText.toLongOrNull()?.coerceIn(1L, 30L) ?: 1L,
                        gender,
                        lifeStatus,
                        fatherId,
                        motherId,
                        spouseId,
                        birthYearText.toLongOrNull(),
                        birthDateText,
                        deathYearText.toLongOrNull(),
                        deathDateSolar,
                        deathLunarDayText.toLongOrNull(),
                        deathLunarMonthText.toLongOrNull(),
                        hometown,
                        branch,
                        phone,
                        bio,
                        reminderEnabled
                    )
                },
                enabled = !isBusy && fullName.trim().isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_person_button")
            ) {
                Text(
                    if (editingPerson == null) "Lưu vào gia phả" else "Cập nhật thông tin",
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonDropdownPicker(
    label: String,
    selectedId: String?,
    options: List<FamilyPerson>,
    onSelect: (String?) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = options.firstOrNull { it.id == selectedId }?.let {
        "${it.fullName} (Đời ${it.generation})"
    } ?: "Chưa chọn"

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value = selectedLabel,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("Không chọn") },
                onClick = {
                    onSelect(null)
                    expanded = false
                }
            )
            options.forEach { person ->
                DropdownMenuItem(
                    text = { Text("${person.fullName} (Đời ${person.generation})") },
                    onClick = {
                        onSelect(person.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CreatePostSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (PostCategory, String, String, String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var category by remember { mutableStateOf(PostCategory.ANNOUNCEMENT) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }
    var eventDate by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Đăng lên bản tin dòng họ",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PostCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat,
                        onClick = { category = cat },
                        label = { Text(cat.label) }
                    )
                }
            }
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Tiêu đề (tùy chọn)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = eventDate,
                onValueChange = { eventDate = it },
                label = { Text("Thời gian sự kiện (VD: 15/03 ÂL)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                label = { Text("Nội dung *") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("post_content_input")
            )
            Button(
                onClick = { onSubmit(category, title, content, eventDate) },
                enabled = !isBusy && content.trim().isNotEmpty(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("submit_post_button")
            ) {
                Text("Đăng bài", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
fun EditMemberProfileDialog(
    member: ClanMember?,
    fallbackName: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (displayName: String, phone: String, relationNote: String) -> Unit
) {
    var displayName by remember(member) { mutableStateOf(member?.displayName ?: fallbackName) }
    var phone by remember(member) { mutableStateOf(member?.phone.orEmpty()) }
    var relationNote by remember(member) { mutableStateOf(member?.relationNote.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Hồ sơ của bạn trong họ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Tên hiển thị") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Số điện thoại liên hệ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true
                )
                OutlinedTextField(
                    value = relationNote,
                    onValueChange = { relationNote = it },
                    label = { Text("Vai vế / Ghi chú") },
                    placeholder = { Text("VD: Đời 4 - Chi trưởng") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(displayName, phone, relationNote) },
                enabled = !isBusy && displayName.trim().isNotEmpty()
            ) { Text("Lưu") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}

@Composable
fun EditClanDialog(
    clan: Clan,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (name: String, origin: String, motto: String) -> Unit
) {
    var name by remember(clan) { mutableStateOf(clan.name) }
    var origin by remember(clan) { mutableStateOf(clan.origin.orEmpty()) }
    var motto by remember(clan) { mutableStateOf(clan.motto.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Thông tin dòng họ") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Tên dòng họ") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = origin,
                    onValueChange = { origin = it },
                    label = { Text("Quê quán") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = motto,
                    onValueChange = { motto = it },
                    label = { Text("Gia phong / Lời răn") },
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, origin, motto) },
                enabled = !isBusy && name.trim().isNotEmpty()
            ) { Text("Lưu") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Hủy") }
        }
    )
}
