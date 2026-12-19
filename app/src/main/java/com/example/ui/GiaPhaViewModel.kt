package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GiaPhaRepository
import com.example.data.friendlyFirestoreMessage
import com.example.data.model.Clan
import com.example.data.model.ClanMember
import com.example.data.model.ClanPost
import com.example.data.model.FamilyPerson
import com.example.data.model.Gender
import com.example.data.model.LifeStatus
import com.example.data.model.PostCategory
import com.example.data.model.UiState
import com.example.data.model.UpcomingAnniversary
import com.example.data.model.UserProfile
import com.example.lunar.VietnameseLunarCalendar
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class GiaPhaViewModel(
    private val repository: GiaPhaRepository,
    val currentUserId: String,
    private val userEmail: String?,
    val initialDisplayName: String
) : ViewModel() {

    private val _snackbarMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessage: SharedFlow<String> = _snackbarMessage.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(initialDisplayName, userEmail)
        }
    }

    private fun <T> unwrapFirestoreError(): (Throwable) -> Throwable? = { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        firestoreError ?: error
    }

    val userProfile: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError<UserProfile?>()(error) ?: return@catch
            Log.w(TAG, "Error observing profile", root)
            emit(UiState.Error(friendlyFirestoreMessage(root)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val clansState: StateFlow<UiState<List<Clan>>> = repository.observeMyClans(currentUserId)
        .map<List<Clan>, UiState<List<Clan>>> { UiState.Success(it) }
        .catch { error ->
            val root = unwrapFirestoreError<List<Clan>>()(error) ?: return@catch
            Log.w(TAG, "Error observing clans", root)
            emit(UiState.Error(friendlyFirestoreMessage(root)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val activeClan: StateFlow<Clan?> = combine(clansState, userProfile) { clansUi, profileUi ->
        val clans = (clansUi as? UiState.Success)?.data ?: return@combine null
        val preferredId = (profileUi as? UiState.Success)?.data?.activeClanId
        clans.firstOrNull { it.id == preferredId } ?: clans.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    private val activeClanIdFlow = activeClan.map { it?.id }.distinctUntilChanged()

    val peopleState: StateFlow<UiState<List<FamilyPerson>>> = activeClanIdFlow
        .flatMapLatest { clanId ->
            if (clanId.isNullOrBlank()) {
                flowOf<UiState<List<FamilyPerson>>>(UiState.Success(emptyList()))
            } else {
                repository.observePeople(clanId, currentUserId)
                    .map<List<FamilyPerson>, UiState<List<FamilyPerson>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreError<List<FamilyPerson>>()(error) ?: return@catch
                        Log.w(TAG, "Error observing people", root)
                        emit(UiState.Error(friendlyFirestoreMessage(root)))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val membersState: StateFlow<UiState<List<ClanMember>>> = activeClanIdFlow
        .flatMapLatest { clanId ->
            if (clanId.isNullOrBlank()) {
                flowOf<UiState<List<ClanMember>>>(UiState.Success(emptyList()))
            } else {
                repository.observeClanMembers(clanId, currentUserId)
                    .map<List<ClanMember>, UiState<List<ClanMember>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreError<List<ClanMember>>()(error) ?: return@catch
                        Log.w(TAG, "Error observing members", root)
                        emit(UiState.Error(friendlyFirestoreMessage(root)))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val postsState: StateFlow<UiState<List<ClanPost>>> = activeClanIdFlow
        .flatMapLatest { clanId ->
            if (clanId.isNullOrBlank()) {
                flowOf<UiState<List<ClanPost>>>(UiState.Success(emptyList()))
            } else {
                repository.observePosts(clanId, currentUserId)
                    .map<List<ClanPost>, UiState<List<ClanPost>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreError<List<ClanPost>>()(error) ?: return@catch
                        Log.w(TAG, "Error observing posts", root)
                        emit(UiState.Error(friendlyFirestoreMessage(root)))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), UiState.Loading)

    val upcomingAnniversaries: StateFlow<List<UpcomingAnniversary>> = peopleState
        .map { ui ->
            val list = (ui as? UiState.Success)?.data ?: return@map emptyList()
            list.filter { it.hasLunarAnniversary }
                .map { person ->
                    val (nextSolar, days) = VietnameseLunarCalendar.nextAnniversaryOccurrence(
                        lunarDay = (person.deathLunarDay ?: 1L).toInt(),
                        lunarMonth = (person.deathLunarMonth ?: 1L).toInt()
                    )
                    UpcomingAnniversary(person = person, nextSolarDate = nextSolar, daysUntil = days)
                }
                .sortedBy { it.daysUntil }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    fun notify(message: String) {
        _snackbarMessage.tryEmit(message)
    }

    fun createClan(
        name: String,
        origin: String,
        motto: String,
        ownerDisplayName: String,
        includeStarterTree: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createClan(name, origin, motto, ownerDisplayName, includeStarterTree)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Đã tạo gia phả \"$name\" thành công!")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun joinClanByCode(
        code: String,
        displayName: String,
        relationNote: String,
        onSuccess: () -> Unit = {}
    ) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.joinClanByCode(code, displayName, relationNote)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Đã tham gia dòng họ thành công!")
                onSuccess()
            }.onFailure { err ->
                _snackbarMessage.tryEmit(friendlyFirestoreMessage(err))
            }
        }
    }

    fun selectClan(clanId: String) {
        viewModelScope.launch {
            repository.setActiveClan(clanId).onFailure {
                _snackbarMessage.tryEmit(friendlyFirestoreMessage(it))
            }
        }
    }

    fun updateClanMetadata(name: String, origin: String, motto: String, onDone: () -> Unit = {}) {
        val clanId = activeClan.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateClanMetadata(clanId, name, origin, motto)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Đã cập nhật thông tin dòng họ.")
                onDone()
            }.onFailure {
                _snackbarMessage.tryEmit(friendlyFirestoreMessage(it))
            }
        }
    }

    fun updateNotificationPrefs(enabled: Boolean, daysBefore: Long) {
        viewModelScope.launch {
            repository.updateNotificationPrefs(enabled, daysBefore)
                .onSuccess {
                    val msg = if (enabled) {
                        if (daysBefore == 0L) "Sẽ nhắc vào đúng sáng ngày giỗ."
                        else "Sẽ nhắc trước ngày giỗ $daysBefore ngày."
                    } else "Đã tắt nhắc nhở ngày giỗ."
                    _snackbarMessage.tryEmit(msg)
                }
                .onFailure { _snackbarMessage.tryEmit(friendlyFirestoreMessage(it)) }
        }
    }

    fun updateMyMemberProfile(displayName: String, phone: String, relationNote: String, onDone: () -> Unit = {}) {
        val clanId = activeClan.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateMyMemberProfile(clanId, displayName, phone, relationNote)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Đã cập nhật hồ sơ thành viên.")
                onDone()
            }.onFailure {
                _snackbarMessage.tryEmit(friendlyFirestoreMessage(it))
            }
        }
    }

    fun savePerson(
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
        reminderEnabled: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        val clanId = activeClan.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.savePerson(
                clanId = clanId,
                existingId = existingId,
                fullName = fullName,
                roleLabel = roleLabel,
                generation = generation,
                gender = gender,
                lifeStatus = lifeStatus,
                fatherId = fatherId,
                motherId = motherId,
                spouseId = spouseId,
                birthYear = birthYear,
                birthDateText = birthDateText,
                deathYear = deathYear,
                deathDateSolar = deathDateSolar,
                deathLunarDay = deathLunarDay,
                deathLunarMonth = deathLunarMonth,
                hometown = hometown,
                branch = branch,
                phone = phone,
                bio = bio,
                reminderEnabled = reminderEnabled
            )
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit(
                    if (existingId.isNullOrBlank()) "Đã thêm thành viên vào gia phả."
                    else "Đã lưu cập nhật thông tin."
                )
                onSuccess()
            }.onFailure {
                _snackbarMessage.tryEmit(friendlyFirestoreMessage(it))
            }
        }
    }

    fun togglePersonReminder(personId: String, enabled: Boolean) {
        val clanId = activeClan.value?.id ?: return
        viewModelScope.launch {
            repository.togglePersonReminder(clanId, personId, enabled)
                .onFailure { _snackbarMessage.tryEmit(friendlyFirestoreMessage(it)) }
        }
    }

    fun deletePerson(personId: String, onSuccess: () -> Unit = {}) {
        val clanId = activeClan.value?.id ?: return
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.deletePerson(clanId, personId)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Đã xóa thành viên khỏi gia phả.")
                onSuccess()
            }.onFailure {
                _snackbarMessage.tryEmit(friendlyFirestoreMessage(it))
            }
        }
    }

    fun createPost(
        category: PostCategory,
        title: String,
        content: String,
        eventDateText: String,
        onSuccess: () -> Unit = {}
    ) {
        val clanId = activeClan.value?.id ?: return
        val members = (membersState.value as? UiState.Success)?.data.orEmpty()
        val myName = members.firstOrNull { it.userId == currentUserId }?.displayName ?: initialDisplayName
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createPost(clanId, myName, category, title, content, eventDateText)
            _isBusy.value = false
            res.onSuccess {
                _snackbarMessage.tryEmit("Đã đăng bài lên bản tin dòng họ.")
                onSuccess()
            }.onFailure {
                _snackbarMessage.tryEmit(friendlyFirestoreMessage(it))
            }
        }
    }

    fun togglePostLike(post: ClanPost) {
        val clanId = activeClan.value?.id ?: return
        val liked = currentUserId in post.likedByUids
        viewModelScope.launch {
            repository.togglePostLike(clanId, post.id, liked)
                .onFailure { _snackbarMessage.tryEmit(friendlyFirestoreMessage(it)) }
        }
    }

    fun deletePost(postId: String) {
        val clanId = activeClan.value?.id ?: return
        viewModelScope.launch {
            repository.deletePost(clanId, postId)
                .onSuccess { _snackbarMessage.tryEmit("Đã xóa bài viết.") }
                .onFailure { _snackbarMessage.tryEmit(friendlyFirestoreMessage(it)) }
        }
    }

    private companion object {
        const val TAG = "GiaPhaVM"
        const val STOP_TIMEOUT = 5000L
    }
}
