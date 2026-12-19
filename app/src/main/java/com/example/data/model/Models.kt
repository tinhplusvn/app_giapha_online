package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.example.lunar.SolarDate

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class Gender(val label: String) {
    MALE("Nam"),
    FEMALE("Nữ");

    companion object {
        fun fromRaw(raw: String): Gender = entries.firstOrNull { it.name == raw } ?: MALE
    }
}

enum class LifeStatus(val label: String) {
    LIVING("Còn sống"),
    DECEASED("Đã mất");

    companion object {
        fun fromRaw(raw: String): LifeStatus = entries.firstOrNull { it.name == raw } ?: LIVING
    }
}

enum class ClanRole(val label: String) {
    OWNER("Trưởng tộc"),
    MEMBER("Thành viên");

    companion object {
        fun fromRaw(raw: String): ClanRole = entries.firstOrNull { it.name == raw } ?: MEMBER
    }
}

enum class PostCategory(val label: String) {
    ANNOUNCEMENT("Thông báo"),
    ANNIVERSARY("Ngày giỗ"),
    STORY("Giai thoại"),
    EVENT("Họp mặt");

    companion object {
        fun fromRaw(raw: String): PostCategory = entries.firstOrNull { it.name == raw } ?: ANNOUNCEMENT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val activeClanId: String? = null,
    val reminderDaysBefore: Long = 3L,
    val notificationsEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClanInvite(
    @DocumentId val code: String = "",
    val ownerId: String = "",
    val clanId: String = "",
    val clanName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Clan(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val name: String = "",
    val origin: String? = null,
    val motto: String? = null,
    val inviteCode: String = "",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ClanMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val clanId: String = "",
    val displayName: String = "",
    val role: String = ClanRole.MEMBER.name,
    val phone: String? = null,
    val relationNote: String? = null,
    val inviteCode: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: ClanRole get() = ClanRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class FamilyPerson(
    @DocumentId val id: String = "",
    val clanId: String = "",
    val fullName: String = "",
    val roleLabel: String? = null,
    val generation: Long = 1L,
    val gender: String = Gender.MALE.name,
    val lifeStatus: String = LifeStatus.LIVING.name,
    val fatherId: String? = null,
    val motherId: String? = null,
    val spouseId: String? = null,
    val birthYear: Long? = null,
    val birthDateText: String? = null,
    val deathYear: Long? = null,
    val deathDateSolar: String? = null,
    val deathLunarDay: Long? = null,
    val deathLunarMonth: Long? = null,
    val hometown: String? = null,
    val branch: String? = null,
    val phone: String? = null,
    val bio: String? = null,
    val reminderEnabled: Boolean = true,
    val createdByUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedGender: Gender get() = Gender.fromRaw(gender)
    val parsedStatus: LifeStatus get() = LifeStatus.fromRaw(lifeStatus)
    val hasLunarAnniversary: Boolean
        get() = parsedStatus == LifeStatus.DECEASED &&
            deathLunarDay != null && deathLunarMonth != null &&
            deathLunarDay in 1L..30L && deathLunarMonth in 1L..12L

    fun yearsSpan(): String {
        val b = birthYear?.toString() ?: "?"
        return when {
            parsedStatus == LifeStatus.LIVING && birthYear != null -> "Sinh $birthYear"
            parsedStatus == LifeStatus.DECEASED -> "$b – ${deathYear?.toString() ?: "?"}"
            else -> ""
        }
    }

    fun lunarAnniversaryLabel(): String =
        if (hasLunarAnniversary) "%02d/%02d ÂL".format(deathLunarDay, deathLunarMonth) else ""
}

@Keep
@IgnoreExtraProperties
data class ClanPost(
    @DocumentId val id: String = "",
    val clanId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val category: String = PostCategory.ANNOUNCEMENT.name,
    val title: String? = null,
    val content: String = "",
    val eventDateText: String? = null,
    val likedByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedCategory: PostCategory get() = PostCategory.fromRaw(category)
}

data class UpcomingAnniversary(
    val person: FamilyPerson,
    val nextSolarDate: SolarDate,
    val daysUntil: Int
) {
    fun countdownLabel(): String = when (daysUntil) {
        0 -> "Hôm nay"
        1 -> "Ngày mai"
        else -> "Còn $daysUntil ngày"
    }
}
