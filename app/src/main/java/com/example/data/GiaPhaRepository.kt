package com.example.data

import com.example.data.model.Clan
import com.example.data.model.ClanMember
import com.example.data.model.ClanPost
import com.example.data.model.ClanRole
import com.example.data.model.FamilyPerson
import com.example.data.model.Gender
import com.example.data.model.LifeStatus
import com.example.data.model.PostCategory
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class GiaPhaRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Vui lòng đăng nhập Google trước khi thực hiện thao tác.")

    private fun generateInviteCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..6).map { chars[Random.nextInt(chars.length)] }.joinToString("")
    }

    private fun <T> Flow<T>.logFirestoreErrors(op: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- USER PROFILE ---

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logFirestoreErrors(OperationType.GET, path, uid)
        )
    }

    suspend fun ensureUserProfile(displayName: String, email: String?): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Chưa đăng nhập"))
        val path = "users/$uid"
        return try {
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val cleanName = displayName.trim().ifBlank { "Thành viên" }.take(100)
                val payload = mutableMapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to email?.trim()?.takeIf { it.isNotBlank() }?.take(160),
                    "reminderDaysBefore" to 3L,
                    "notificationsEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNotificationPrefs(enabled: Boolean, daysBefore: Long): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val safeDays = if (daysBefore in listOf(0L, 1L, 3L, 7L)) daysBefore else 3L
        val path = "users/$uid"
        return try {
            db.collection("users").document(uid).update(
                mapOf(
                    "notificationsEnabled" to enabled,
                    "reminderDaysBefore" to safeDays,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setActiveClan(clanId: String?): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "users/$uid"
        return try {
            val updateVal: Any = if (clanId.isNullOrBlank()) FieldValue.delete() else clanId
            db.collection("users").document(uid).update(
                mapOf(
                    "activeClanId" to updateVal,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CLANS ---

    fun observeMyClans(uid: String): Flow<List<Clan>> = flow {
        val path = "clans"
        emitAll(
            db.collection("clans")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Clan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createClan(
        name: String,
        origin: String,
        motto: String,
        ownerDisplayName: String,
        includeStarterTree: Boolean
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val trimmedName = name.trim()
        if (trimmedName.isEmpty() || trimmedName.length > 100) {
            return Result.failure(IllegalArgumentException("Tên dòng họ phải từ 1 đến 100 ký tự."))
        }
        val cleanOrigin = origin.trim().take(160).takeIf { it.isNotEmpty() }
        val cleanMotto = motto.trim().take(240).takeIf { it.isNotEmpty() }
        val cleanOwnerName = ownerDisplayName.trim().ifBlank { "Trưởng tộc" }.take(100)

        var path = "clans"
        return try {
            val inviteCode = generateInviteCode()
            val clanRef = db.collection("clans").document()
            val clanId = clanRef.id
            path = clanRef.path

            val batch = db.batch()
            val clanData = mapOf(
                "ownerId" to uid,
                "name" to trimmedName,
                "origin" to cleanOrigin,
                "motto" to cleanMotto,
                "inviteCode" to inviteCode,
                "memberUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            batch.set(clanRef, clanData)

            val inviteRef = db.collection("clanInvites").document(inviteCode)
            batch.set(
                inviteRef,
                mapOf(
                    "ownerId" to uid,
                    "clanId" to clanId,
                    "clanName" to trimmedName,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )

            val memberRef = clanRef.collection("members").document(uid)
            batch.set(
                memberRef,
                mapOf(
                    "userId" to uid,
                    "clanId" to clanId,
                    "displayName" to cleanOwnerName,
                    "role" to ClanRole.OWNER.name,
                    "relationNote" to "Quản trị dòng họ",
                    "inviteCode" to inviteCode,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "activeClanId" to clanId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )

            batch.commit().await()

            if (includeStarterTree) {
                seedStarterTree(clanId, uid, trimmedName, cleanOrigin ?: "Việt Nam")
            }

            Result.success(clanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    private suspend fun seedStarterTree(
        clanId: String,
        uid: String,
        clanName: String,
        hometown: String
    ) {
        val surname = clanName
            .removePrefix("Họ ")
            .removePrefix("họ ")
            .trim()
            .split(" ")
            .firstOrNull()
            ?.ifBlank { "Nguyễn" } ?: "Nguyễn"

        val peopleRef = db.collection("clans").document(clanId).collection("people")
        val p1Ref = peopleRef.document() // Thủy tổ
        val p2Ref = peopleRef.document() // Cụ bà
        val p3Ref = peopleRef.document() // Đời 2 - Con trưởng (đã mất)
        val p4Ref = peopleRef.document() // Đời 2 - Con dâu (còn sống)
        val p5Ref = peopleRef.document() // Đời 2 - Con thứ (còn sống)
        val p6Ref = peopleRef.document() // Đời 3 - Cháu trưởng

        val batch = db.batch()
        fun personPayload(
            fullName: String,
            roleLabel: String,
            generation: Long,
            gender: Gender,
            status: LifeStatus,
            fatherId: String? = null,
            motherId: String? = null,
            spouseId: String? = null,
            birthYear: Long? = null,
            deathYear: Long? = null,
            deathLunarDay: Long? = null,
            deathLunarMonth: Long? = null,
            bio: String? = null
        ): Map<String, Any> = mapOf(
            "clanId" to clanId,
            "fullName" to fullName,
            "roleLabel" to roleLabel,
            "generation" to generation,
            "gender" to gender.name,
            "lifeStatus" to status.name,
            "fatherId" to fatherId,
            "motherId" to motherId,
            "spouseId" to spouseId,
            "birthYear" to birthYear,
            "deathYear" to deathYear,
            "deathLunarDay" to deathLunarDay,
            "deathLunarMonth" to deathLunarMonth,
            "hometown" to hometown,
            "branch" to "Chi trưởng",
            "bio" to bio,
            "reminderEnabled" to (status == LifeStatus.DECEASED),
            "createdByUid" to uid,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>

        batch.set(
            p1Ref, personPayload(
                fullName = "Cụ $surname Văn Khải",
                roleLabel = "Thủy tổ",
                generation = 1L,
                gender = Gender.MALE,
                status = LifeStatus.DECEASED,
                spouseId = p2Ref.id,
                birthYear = 1912L,
                deathYear = 1986L,
                deathLunarDay = 14L,
                deathLunarMonth = 11L,
                bio = "Người đặt nền móng cho dòng họ tại quê hương $hometown."
            )
        )
        batch.set(
            p2Ref, personPayload(
                fullName = "Cụ Bà Trần Thị Liên",
                roleLabel = "Cụ Tổ mẫu",
                generation = 1L,
                gender = Gender.FEMALE,
                status = LifeStatus.DECEASED,
                spouseId = p1Ref.id,
                birthYear = 1916L,
                deathYear = 1994L,
                deathLunarDay = 8L,
                deathLunarMonth = 3L,
                bio = "Hiền hậu, cả đời vun vén cho con cháu học hành."
            )
        )
        batch.set(
            p3Ref, personPayload(
                fullName = "$surname Văn Minh",
                roleLabel = "Trưởng chi",
                generation = 2L,
                gender = Gender.MALE,
                status = LifeStatus.DECEASED,
                fatherId = p1Ref.id,
                motherId = p2Ref.id,
                spouseId = p4Ref.id,
                birthYear = 1940L,
                deathYear = 2015L,
                deathLunarDay = 22L,
                deathLunarMonth = 12L,
                bio = "Gìn giữ gia phong và biên soạn cuốn gia phả đầu tiên."
            )
        )
        batch.set(
            p4Ref, personPayload(
                fullName = "Phạm Thị Hòa",
                roleLabel = "Con dâu trưởng",
                generation = 2L,
                gender = Gender.FEMALE,
                status = LifeStatus.LIVING,
                spouseId = p3Ref.id,
                birthYear = 1944L,
                bio = "Hiện đang sinh sống tại quê nhà, trông nom từ đường."
            )
        )
        batch.set(
            p5Ref, personPayload(
                fullName = "$surname Thị Lan",
                roleLabel = "Con gái thứ",
                generation = 2L,
                gender = Gender.FEMALE,
                status = LifeStatus.LIVING,
                fatherId = p1Ref.id,
                motherId = p2Ref.id,
                birthYear = 1948L,
                bio = "Luôn kết nối anh em con cháu trong các dịp lễ Tết, giỗ chạp."
            )
        )
        batch.set(
            p6Ref, personPayload(
                fullName = "$surname Đức Tuấn",
                roleLabel = "Cháu đích tôn",
                generation = 3L,
                gender = Gender.MALE,
                status = LifeStatus.LIVING,
                fatherId = p3Ref.id,
                motherId = p4Ref.id,
                birthYear = 1972L,
                bio = "Phụ trách lưu trữ gia phả trực tuyến và nhắc lịch giỗ họ."
            )
        )

        val welcomePostRef = db.collection("clans").document(clanId).collection("posts").document()
        batch.set(
            welcomePostRef,
            mapOf(
                "clanId" to clanId,
                "authorId" to uid,
                "authorName" to "Ban quản trị gia phả",
                "category" to PostCategory.ANNOUNCEMENT.name,
                "title" to "Chào mừng đến với $clanName",
                "content" to "Gia phả mẫu 3 đời đã được khởi tạo. Bạn có thể chỉnh sửa thông tin, thêm thành viên mới và chia sẻ mã mời để người thân cùng tham gia!",
                "likedByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        )

        try {
            batch.commit().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "clans/$clanId/people")
        }
    }

    suspend fun joinClanByCode(
        rawCode: String,
        displayName: String,
        relationNote: String
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val code = rawCode.trim().uppercase()
        if (!code.matches(Regex("^[A-Z0-9]{6}$"))) {
            return Result.failure(IllegalArgumentException("Mã mời phải gồm đúng 6 ký tự chữ/số."))
        }
        var path = "clanInvites/$code"
        return try {
            val inviteSnap = db.collection("clanInvites").document(code).get().await()
            if (!inviteSnap.exists()) {
                return Result.failure(IllegalArgumentException("Không tìm thấy dòng họ với mã mời $code."))
            }
            val clanId = inviteSnap.getString("clanId")
                ?: return Result.failure(IllegalStateException("Mã mời không hợp lệ."))

            path = "clans/$clanId"
            val clanRef = db.collection("clans").document(clanId)
            val memberRef = clanRef.collection("members").document(uid)

            val batch = db.batch()
            batch.update(
                clanRef,
                mapOf(
                    "memberUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val memberData = mapOf(
                "userId" to uid,
                "clanId" to clanId,
                "displayName" to displayName.trim().ifBlank { "Thành viên" }.take(100),
                "role" to ClanRole.MEMBER.name,
                "relationNote" to relationNote.trim().take(120).takeIf { it.isNotEmpty() },
                "inviteCode" to code,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            batch.set(memberRef, memberData)
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "activeClanId" to clanId,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(clanId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateClanMetadata(
        clanId: String,
        name: String,
        origin: String,
        motto: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = name.trim()
        if (cleanName.isEmpty() || cleanName.length > 100) {
            return Result.failure(IllegalArgumentException("Tên dòng họ không hợp lệ."))
        }
        val path = "clans/$clanId"
        return try {
            db.document(path).update(
                mapOf(
                    "name" to cleanName,
                    "origin" to (origin.trim().take(160).takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                    "motto" to (motto.trim().take(240).takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CLAN MEMBERS ---

    fun observeClanMembers(clanId: String, uid: String): Flow<List<ClanMember>> = flow {
        val path = "clans/$clanId/members"
        emitAll(
            db.collection("clans").document(clanId).collection("members")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClanMember::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy({ it.parsedRole.ordinal }, { it.displayName }))
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun updateMyMemberProfile(
        clanId: String,
        displayName: String,
        phone: String,
        relationNote: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = displayName.trim()
        if (cleanName.isEmpty() || cleanName.length > 100) {
            return Result.failure(IllegalArgumentException("Tên hiển thị từ 1 đến 100 ký tự."))
        }
        val path = "clans/$clanId/members/$uid"
        return try {
            db.document(path).update(
                mapOf(
                    "displayName" to cleanName,
                    "phone" to (phone.trim().take(30).takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                    "relationNote" to (relationNote.trim().take(120).takeIf { it.isNotEmpty() } ?: FieldValue.delete()),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- FAMILY TREE PEOPLE ---

    fun observePeople(clanId: String, uid: String): Flow<List<FamilyPerson>> = flow {
        val path = "clans/$clanId/people"
        emitAll(
            db.collection("clans").document(clanId).collection("people")
                .snapshots()
                .map { snap ->
                    snap.toObjects(FamilyPerson::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(compareBy({ it.generation }, { it.birthYear ?: 9999L }, { it.fullName }))
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun savePerson(
        clanId: String,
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
    ): Result<String> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanName = fullName.trim()
        if (cleanName.isEmpty() || cleanName.length > 120) {
            return Result.failure(IllegalArgumentException("Họ tên phải từ 1 đến 120 ký tự."))
        }
        if (generation !in 1L..30L) {
            return Result.failure(IllegalArgumentException("Đời thứ phải từ 1 đến 30."))
        }
        if (birthYear != null && birthYear !in 1000L..2100L) {
            return Result.failure(IllegalArgumentException("Năm sinh phải từ 1000 đến 2100."))
        }
        if (deathYear != null && deathYear !in 1000L..2100L) {
            return Result.failure(IllegalArgumentException("Năm mất phải từ 1000 đến 2100."))
        }
        if (deathLunarDay != null && deathLunarDay !in 1L..30L) {
            return Result.failure(IllegalArgumentException("Ngày giỗ Âm lịch phải từ 1 đến 30."))
        }
        if (deathLunarMonth != null && deathLunarMonth !in 1L..12L) {
            return Result.failure(IllegalArgumentException("Tháng giỗ Âm lịch phải từ 1 đến 12."))
        }

        val colRef = db.collection("clans").document(clanId).collection("people")
        val docRef = if (existingId.isNullOrBlank()) colRef.document() else colRef.document(existingId)
        val isCreate = existingId.isNullOrBlank()
        val path = docRef.path

        return try {
            val baseFields = mutableMapOf<String, Any?>(
                "fullName" to cleanName,
                "roleLabel" to roleLabel?.trim()?.take(60)?.takeIf { it.isNotEmpty() },
                "generation" to generation,
                "gender" to gender.name,
                "lifeStatus" to lifeStatus.name,
                "fatherId" to fatherId?.takeIf { it.isNotBlank() },
                "motherId" to motherId?.takeIf { it.isNotBlank() },
                "spouseId" to spouseId?.takeIf { it.isNotBlank() },
                "birthYear" to birthYear,
                "birthDateText" to birthDateText?.trim()?.take(30)?.takeIf { it.isNotEmpty() },
                "deathYear" to if (lifeStatus == LifeStatus.DECEASED) deathYear else null,
                "deathDateSolar" to if (lifeStatus == LifeStatus.DECEASED) deathDateSolar?.trim()?.take(30)?.takeIf { it.isNotEmpty() } else null,
                "deathLunarDay" to if (lifeStatus == LifeStatus.DECEASED) deathLunarDay else null,
                "deathLunarMonth" to if (lifeStatus == LifeStatus.DECEASED) deathLunarMonth else null,
                "hometown" to hometown?.trim()?.take(160)?.takeIf { it.isNotEmpty() },
                "branch" to branch?.trim()?.take(80)?.takeIf { it.isNotEmpty() },
                "phone" to phone?.trim()?.take(30)?.takeIf { it.isNotEmpty() },
                "bio" to bio?.trim()?.take(1000)?.takeIf { it.isNotEmpty() },
                "reminderEnabled" to (if (lifeStatus == LifeStatus.DECEASED) reminderEnabled else false),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (isCreate) {
                baseFields["clanId"] = clanId
                baseFields["createdByUid"] = uid
                baseFields["createdAt"] = FieldValue.serverTimestamp()
                val createMap = baseFields.filterValues { it != null } as Map<String, Any>
                docRef.set(createMap).await()
            } else {
                val updateMap = baseFields.mapValues { (_, v) -> v ?: FieldValue.delete() }
                docRef.update(updateMap).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isCreate) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun togglePersonReminder(clanId: String, personId: String, enabled: Boolean): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "clans/$clanId/people/$personId"
        return try {
            db.document(path).update(
                mapOf(
                    "reminderEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePerson(clanId: String, personId: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "clans/$clanId/people/$personId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CLAN POSTS ---

    fun observePosts(clanId: String, uid: String): Flow<List<ClanPost>> = flow {
        val path = "clans/$clanId/posts"
        emitAll(
            db.collection("clans").document(clanId).collection("posts")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ClanPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logFirestoreErrors(OperationType.LIST, path, uid)
        )
    }

    suspend fun createPost(
        clanId: String,
        authorName: String,
        category: PostCategory,
        title: String,
        content: String,
        eventDateText: String
    ): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val cleanContent = content.trim()
        if (cleanContent.isEmpty() || cleanContent.length > 1500) {
            return Result.failure(IllegalArgumentException("Nội dung bài viết từ 1 đến 1500 ký tự."))
        }
        val docRef = db.collection("clans").document(clanId).collection("posts").document()
        return try {
            val payload = mapOf(
                "clanId" to clanId,
                "authorId" to uid,
                "authorName" to authorName.trim().ifBlank { "Thành viên" }.take(100),
                "category" to category.name,
                "title" to title.trim().take(120).takeIf { it.isNotEmpty() },
                "content" to cleanContent,
                "eventDateText" to eventDateText.trim().take(80).takeIf { it.isNotEmpty() },
                "likedByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun togglePostLike(clanId: String, postId: String, currentlyLiked: Boolean): Result<Unit> {
        val uid = try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "clans/$clanId/posts/$postId"
        return try {
            val op = if (currentlyLiked) FieldValue.arrayRemove(uid) else FieldValue.arrayUnion(uid)
            db.document(path).update(
                mapOf(
                    "likedByUids" to op,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(clanId: String, postId: String): Result<Unit> {
        try { requireUserId() } catch (e: Exception) { return Result.failure(e) }
        val path = "clans/$clanId/posts/$postId"
        return try {
            db.document(path).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
