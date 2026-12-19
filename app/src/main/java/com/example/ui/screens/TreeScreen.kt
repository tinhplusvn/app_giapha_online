package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FormatListBulleted
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Clan
import com.example.data.model.FamilyPerson
import com.example.data.model.Gender
import com.example.data.model.LifeStatus
import com.example.data.model.UiState
import com.example.lunar.SolarDate
import com.example.lunar.VietnameseLunarCalendar
import com.example.notification.AnniversaryNotificationHelper
import kotlin.math.roundToInt

private enum class PeopleFilter(val label: String) {
    ALL("Tất cả"),
    LIVING("Còn sống"),
    DECEASED("Đã mất"),
    MALE("Nam"),
    FEMALE("Nữ")
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TreeScreen(
    clan: Clan,
    isOwner: Boolean,
    peopleState: UiState<List<FamilyPerson>>,
    onSelectPerson: (FamilyPerson) -> Unit,
    onAddPerson: () -> Unit,
    onEditClan: () -> Unit
) {
    val context = LocalContext.current
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Sơ đồ cây, 1 = Danh sách đời
    var searchQuery by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(PeopleFilter.ALL) }

    val todayLunar = remember { VietnameseLunarCalendar.convertSolar2Lunar(SolarDate.today()) }

    Column(modifier = Modifier.fillMaxSize()) {
        when (peopleState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = peopleState.message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.error,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val allPeople = peopleState.data
                val generationCount = allPeople.map { it.generation }.distinct().size
                val deceasedCount = allPeople.count { it.parsedStatus == LifeStatus.DECEASED }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    item {
                        ClanHeroBanner(
                            clan = clan,
                            isOwner = isOwner,
                            totalMembers = allPeople.size,
                            generationCount = generationCount,
                            deceasedCount = deceasedCount,
                            todayLunarText = todayLunar.formatShort(),
                            onShareInvite = {
                                val text = "Mời bạn tham gia cây gia phả ${clan.name} trên ứng dụng Gia Phả!\nMã mời dòng họ: ${clan.inviteCode}"
                                AnniversaryNotificationHelper.shareText(context, text, "Mời thành viên dòng họ")
                            },
                            onEditClan = onEditClan
                        )
                    }

                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                SegmentedButton(
                                    selected = viewMode == 0,
                                    onClick = { viewMode = 0 },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                    icon = { Icon(Icons.Filled.AccountTree, null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("tree_mode_diagram")
                                ) { Text("Sơ đồ cây") }
                                SegmentedButton(
                                    selected = viewMode == 1,
                                    onClick = { viewMode = 1 },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                    icon = { Icon(Icons.Filled.FormatListBulleted, null, modifier = Modifier.size(18.dp)) },
                                    modifier = Modifier.testTag("tree_mode_list")
                                ) { Text("Theo từng đời") }
                            }
                        }
                    }

                    if (allPeople.isEmpty()) {
                        item {
                            EmptyTreeCard(onAddPerson = onAddPerson)
                        }
                    } else {
                        item {
                            AnimatedContent(targetState = viewMode, label = "tree_view_mode") { mode ->
                                if (mode == 0) {
                                    InteractiveFamilyTreeDiagram(
                                        people = allPeople,
                                        onSelectPerson = onSelectPerson
                                    )
                                } else {
                                    Spacer(modifier = Modifier.height(0.dp))
                                }
                            }
                        }

                        if (viewMode == 1) {
                            item {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = searchQuery,
                                        onValueChange = { searchQuery = it },
                                        placeholder = { Text("Tìm theo tên, vai vế, chi phái...") },
                                        leadingIcon = { Icon(Icons.Filled.Search, null) },
                                        trailingIcon = {
                                            if (searchQuery.isNotEmpty()) {
                                                IconButton(onClick = { searchQuery = "" }) {
                                                    Icon(Icons.Filled.Clear, "Xóa tìm kiếm")
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        PeopleFilter.entries.forEach { f ->
                                            FilterChip(
                                                selected = filter == f,
                                                onClick = { filter = f },
                                                label = { Text(f.label) }
                                            )
                                        }
                                    }
                                }
                            }

                            val filtered = allPeople.filter { p ->
                                val matchesFilter = when (filter) {
                                    PeopleFilter.ALL -> true
                                    PeopleFilter.LIVING -> p.parsedStatus == LifeStatus.LIVING
                                    PeopleFilter.DECEASED -> p.parsedStatus == LifeStatus.DECEASED
                                    PeopleFilter.MALE -> p.parsedGender == Gender.MALE
                                    PeopleFilter.FEMALE -> p.parsedGender == Gender.FEMALE
                                }
                                val q = searchQuery.trim().lowercase()
                                val matchesQuery = q.isEmpty() ||
                                    p.fullName.lowercase().contains(q) ||
                                    p.roleLabel.orEmpty().lowercase().contains(q) ||
                                    p.branch.orEmpty().lowercase().contains(q) ||
                                    p.hometown.orEmpty().lowercase().contains(q)
                                matchesFilter && matchesQuery
                            }
                            val grouped = filtered.groupBy { it.generation }.toSortedMap()

                            if (grouped.isEmpty()) {
                                item {
                                    Text(
                                        text = "Không tìm thấy thành viên phù hợp.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(24.dp)
                                    )
                                }
                            } else {
                                grouped.forEach { (gen, members) ->
                                    item(key = "gen_header_$gen") {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary
                                            ) {
                                                Text(
                                                    text = "Đời thứ $gen",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (gen == 1L) "Thủy tổ & Tiền nhân" else "${members.size} thành viên",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    items(members, key = { it.id }) { person ->
                                        PersonListCard(
                                            person = person,
                                            onClick = { onSelectPerson(person) },
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClanHeroBanner(
    clan: Clan,
    isOwner: Boolean,
    totalMembers: Int,
    generationCount: Int,
    deceasedCount: Int,
    todayLunarText: String,
    onShareInvite: () -> Unit,
    onEditClan: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp),
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_ancestral_banner_1797720819912),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                alpha = 0.28f,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color(0xFF6B1E17).copy(alpha = 0.65f),
                                Color(0xFF4A120D).copy(alpha = 0.90f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color.White.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Hôm nay: $todayLunarText",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF6E7C4),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = clan.name,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        if (!clan.origin.isNullOrBlank()) {
                            Text(
                                text = "Quê gốc: ${clan.origin}",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        if (!clan.motto.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "“${clan.motto}”",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFFE5B95C),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row {
                        if (isOwner) {
                            IconButton(onClick = onEditClan) {
                                Icon(
                                    Icons.Filled.Edit,
                                    contentDescription = "Chỉnh sửa thông tin dòng họ",
                                    tint = Color.White
                                )
                            }
                        }
                        IconButton(onClick = onShareInvite) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = "Chia sẻ mã mời dòng họ",
                                tint = Color(0xFFE5B95C)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BannerStatPill("Đời", "$generationCount", Modifier.weight(1f))
                    BannerStatPill("Nhân khẩu", "$totalMembers", Modifier.weight(1f))
                    BannerStatPill("Ngày giỗ", "$deceasedCount", Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun BannerStatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, Color(0xFFE5B95C).copy(alpha = 0.3f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = Color(0xFFF6E7C4),
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f)
            )
        }
    }
}

private data class PositionedNode(
    val person: FamilyPerson,
    val centerX: Float,
    val centerY: Float
)

@Composable
private fun InteractiveFamilyTreeDiagram(
    people: List<FamilyPerson>,
    onSelectPerson: (FamilyPerson) -> Unit
) {
    val density = LocalDensity.current
    val nodeWidthDp = 136.dp
    val nodeHeightDp = 82.dp
    val hGapDp = 24.dp
    val vGapDp = 56.dp

    val nodeW = with(density) { nodeWidthDp.toPx() }
    val nodeH = with(density) { nodeHeightDp.toPx() }
    val hGap = with(density) { hGapDp.toPx() }
    val vGap = with(density) { vGapDp.toPx() }
    val topPad = with(density) { 28.dp.toPx() }
    val sidePad = with(density) { 36.dp.toPx() }

    val layout = remember(people, nodeW, nodeH, hGap, vGap) {
        val grouped = people.groupBy { it.generation }.toSortedMap()
        val maxRowCount = grouped.values.maxOfOrNull { it.size } ?: 1
        val canvasWidth = maxOf(
            with(density) { 340.dp.toPx() },
            sidePad * 2 + maxRowCount * nodeW + (maxRowCount - 1) * hGap
        )
        val positioned = mutableListOf<PositionedNode>()
        val byId = mutableMapOf<String, PositionedNode>()

        var rowIdx = 0
        grouped.forEach { (_, rowPeople) ->
            // Order spouses next to each other
            val ordered = mutableListOf<FamilyPerson>()
            val placed = mutableSetOf<String>()
            rowPeople.forEach { p ->
                if (p.id in placed) return@forEach
                ordered.add(p)
                placed.add(p.id)
                val spouse = rowPeople.firstOrNull {
                    it.id !in placed && (it.id == p.spouseId || it.spouseId == p.id)
                }
                if (spouse != null) {
                    ordered.add(spouse)
                    placed.add(spouse.id)
                }
            }

            val rowWidth = ordered.size * nodeW + (ordered.size - 1) * hGap
            val startX = (canvasWidth - rowWidth) / 2f
            val centerY = topPad + nodeH / 2f + rowIdx * (nodeH + vGap)

            ordered.forEachIndexed { colIdx, person ->
                val centerX = startX + colIdx * (nodeW + hGap) + nodeW / 2f
                val node = PositionedNode(person, centerX, centerY)
                positioned.add(node)
                byId[person.id] = node
            }
            rowIdx++
        }

        val canvasHeight = topPad * 2 + grouped.size * nodeH + (grouped.size - 1).coerceAtLeast(0) * vGap
        Triple(positioned, byId, canvasWidth to canvasHeight)
    }

    val (nodes, nodeMap, dimensions) = layout
    val (canvasW, canvasH) = dimensions

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    val lineColor = MaterialTheme.colorScheme.outline
    val spouseColor = MaterialTheme.colorScheme.secondary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Kéo hoặc chụm ngón tay để phóng to sơ đồ",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { scale = (scale - 0.15f).coerceAtLeast(0.55f) }) {
                    Icon(Icons.Filled.ZoomOut, "Thu nhỏ", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = {
                    scale = 1f
                    offset = Offset.Zero
                }) {
                    Icon(Icons.Outlined.CenterFocusStrong, "Đặt lại góc nhìn", modifier = Modifier.size(20.dp))
                }
                IconButton(onClick = { scale = (scale + 0.15f).coerceAtMost(2.0f) }) {
                    Icon(Icons.Filled.ZoomIn, "Phóng to", modifier = Modifier.size(20.dp))
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .height(440.dp)
                .clip(RoundedCornerShape(22.dp))
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        scale = (scale * zoom).coerceIn(0.55f, 2.0f)
                        offset += pan
                    }
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    },
                contentAlignment = Alignment.TopCenter
            ) {
                Box(
                    modifier = Modifier.size(
                        width = with(density) { canvasW.toDp() },
                        height = with(density) { canvasH.toDp() }
                    )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        // Draw spouse double-lines
                        val drawnPairs = mutableSetOf<String>()
                        nodes.forEach { node ->
                            val spouseId = node.person.spouseId ?: return@forEach
                            val sp = nodeMap[spouseId] ?: return@forEach
                            val key = listOf(node.person.id, sp.person.id).sorted().joinToString("-")
                            if (key in drawnPairs) return@forEach
                            drawnPairs.add(key)

                            val y = (node.centerY + sp.centerY) / 2f
                            drawLine(
                                color = spouseColor,
                                start = Offset(node.centerX, y - 3f),
                                end = Offset(sp.centerX, y - 3f),
                                strokeWidth = 3f,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = spouseColor,
                                start = Offset(node.centerX, y + 3f),
                                end = Offset(sp.centerX, y + 3f),
                                strokeWidth = 3f,
                                cap = StrokeCap.Round
                            )
                        }

                        // Draw parent-child curved bezier lines
                        nodes.forEach { child ->
                            val f = child.person.fatherId?.let { nodeMap[it] }
                            val m = child.person.motherId?.let { nodeMap[it] }
                            if (f == null && m == null) return@forEach

                            val startX = when {
                                f != null && m != null -> (f.centerX + m.centerX) / 2f
                                f != null -> f.centerX
                                else -> m!!.centerX
                            }
                            val startY = when {
                                f != null && m != null -> maxOf(f.centerY, m.centerY) + nodeH * 0.0f
                                f != null -> f.centerY + nodeH / 2f
                                else -> m!!.centerY + nodeH / 2f
                            }
                            val endX = child.centerX
                            val endY = child.centerY - nodeH / 2f
                            val midY = (startY + endY) / 2f

                            val path = Path().apply {
                                moveTo(startX, startY)
                                cubicTo(startX, midY, endX, midY, endX, endY)
                            }
                            drawPath(
                                path = path,
                                color = lineColor,
                                style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                            )
                        }
                    }

                    // Render nodes
                    nodes.forEach { node ->
                        val p = node.person
                        val isDeceased = p.parsedStatus == LifeStatus.DECEASED
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            tonalElevation = 2.dp,
                            shadowElevation = 2.dp,
                            border = BorderStroke(
                                width = 1.5.dp,
                                color = if (isDeceased) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier
                                .offset {
                                    IntOffset(
                                        (node.centerX - nodeW / 2f).roundToInt(),
                                        (node.centerY - nodeH / 2f).roundToInt()
                                    )
                                }
                                .size(width = nodeWidthDp, height = nodeHeightDp)
                                .clickable { onSelectPerson(p) }
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isDeceased) MaterialTheme.colorScheme.secondary
                                                else MaterialTheme.colorScheme.tertiary
                                            )
                                    )
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text(
                                        text = "Đời ${p.generation}" + if (!p.roleLabel.isNullOrBlank()) " · ${p.roleLabel}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = p.fullName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (p.hasLunarAnniversary) {
                                    Text(
                                        text = "Giỗ ${p.lunarAnniversaryLabel()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                } else if (p.yearsSpan().isNotEmpty()) {
                                    Text(
                                        text = p.yearsSpan(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Legend row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LegendItem(MaterialTheme.colorScheme.secondary, "Đã mất / Ngày giỗ")
            LegendItem(MaterialTheme.colorScheme.tertiary, "Còn sống")
        }
    }
}

@Composable
private fun LegendItem(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PersonListCard(
    person: FamilyPerson,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDeceased = person.parsedStatus == LifeStatus.DECEASED
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("person_card_${person.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (isDeceased) MaterialTheme.colorScheme.secondaryContainer
                else MaterialTheme.colorScheme.tertiaryContainer,
                modifier = Modifier.size(46.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = person.fullName.trim().split(" ").lastOrNull()?.take(1)?.uppercase() ?: "?",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = if (isDeceased) MaterialTheme.colorScheme.onSecondaryContainer
                        else MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = person.fullName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                val meta = buildList {
                    if (!person.roleLabel.isNullOrBlank()) add(person.roleLabel)
                    add(person.parsedGender.label)
                    if (person.yearsSpan().isNotEmpty()) add(person.yearsSpan())
                }.joinToString(" · ")
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (person.hasLunarAnniversary) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.NotificationsActive,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = person.lunarAnniversaryLabel(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTreeCard(onAddPerson: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_tree_1797720820990),
                contentDescription = "Chưa có thành viên trong cây gia phả",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Bắt đầu vẽ cây gia phả",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Thêm vị Thủy tổ đời thứ 1 hoặc người thân đầu tiên để dựng sơ đồ dòng họ.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            TextButton(onClick = onAddPerson) {
                Icon(Icons.Filled.Add, null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("Thêm thành viên đầu tiên")
            }
        }
    }
}
