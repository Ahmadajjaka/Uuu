package com.example.data.sync

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.example.core.model.NovaAdminConstants
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import java.security.SecureRandom
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Keep
@IgnoreExtraProperties
data class UserAccountDoc(
  @DocumentId val id: String = "",
  val userId: String = "",
  val displayName: String = "",
  val email: String? = null,
  val preferredLanguage: String = "ar",
  val role: String = "USER",
  val status: String = "PENDING",
  val proActive: Boolean = false,
  val points: Long = 0L,
  val welcomeBonusClaimed: Boolean = false,
  val aiRequestsUsed: Long = 0L,
  val aiQuotaLimit: Long = NovaAdminConstants.DEFAULT_FREE_AI_QUOTA,
  val referralCode: String = "",
  val referredByCode: String? = null,
  val referralCount: Long = 0L,
  val redeemedCardsCount: Long = 0L,
  val lastRedeemedCardCode: String? = null,
  val accessNote: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val isAdmin: Boolean
    get() =
      role == "ADMIN" &&
        email?.equals(NovaAdminConstants.ADMIN_EMAIL, ignoreCase = true) == true

  val isApproved: Boolean
    get() = status == "APPROVED" || isAdmin

  val isBanned: Boolean
    get() = status == "BANNED" && !isAdmin

  val hasQuotaRemaining: Boolean
    get() = isAdmin || proActive || aiRequestsUsed < aiQuotaLimit
}

@Keep
@IgnoreExtraProperties
data class RechargeCardDoc(
  @DocumentId val id: String = "",
  val code: String = "",
  val pointsValue: Long = 0L,
  val grantsPro: Boolean = false,
  val status: String = "AVAILABLE",
  val createdByUid: String = "",
  val redeemedByUid: String? = null,
  val redeemedByEmail: String? = null,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val redeemedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ReferralRecordDoc(
  @DocumentId val id: String = "",
  val referredUid: String = "",
  val referredEmail: String? = null,
  val referredName: String = "",
  val inviterUid: String = "",
  val codeUsed: String = "",
  val inviterReferralNumber: Long = 1L,
  val bonusAwardedToInviter: Long = 0L,
  @ServerTimestamp val createdAt: Timestamp? = null,
)

data class SignInOutcome(
  val user: FirebaseUser,
  val isNewAccount: Boolean,
)

class NovaAccountException(val code: String, message: String) : Exception(message)

class NovaSyncRepository(private val context: Context) {
  private val db: FirebaseFirestore by lazy {
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  }

  private val auth: FirebaseAuth by lazy { Firebase.auth }
  private val credentialManager: CredentialManager by lazy {
    CredentialManager.create(context.applicationContext)
  }

  fun observeAuthState(): Flow<FirebaseUser?> = callbackFlow {
    val current = try { auth.currentUser } catch (_: Exception) { null }
    trySend(current)
    val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
      trySend(firebaseAuth.currentUser)
    }
    try {
      auth.addAuthStateListener(listener)
    } catch (_: Exception) {
      // Safe fallback in environments without Firebase initialized (e.g. Robolectric tests)
    }
    awaitClose {
      try {
        auth.removeAuthStateListener(listener)
      } catch (_: Exception) {}
    }
  }

  suspend fun attemptSilentSignIn(preferredLang: String = "ar"): Result<SignInOutcome?> {
    val existing = try { auth.currentUser } catch (_: Exception) { null }
    if (existing != null) {
      val isNew = ensureUserAccountInitialized(existing, preferredLang).getOrDefault(false)
      return Result.success(SignInOutcome(existing, isNew))
    }
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (_: Exception) {
        return Result.success(null)
      }
    val googleIdOption =
      GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    return try {
      val cred = credentialManager.getCredential(context, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val authRes =
          auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        val user = authRes.user ?: return Result.success(null)
        val isNew = ensureUserAccountInitialized(user, preferredLang).getOrDefault(false)
        Result.success(SignInOutcome(user, isNew))
      } else {
        Result.success(null)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: Exception) {
      Result.success(null)
    }
  }

  suspend fun signInInteractive(
    activity: Activity,
    preferredLang: String = "ar",
  ): Result<SignInOutcome> {
    val clientId =
      try {
        context.getString(R.string.default_web_client_id)
      } catch (e: Exception) {
        return Result.failure(IllegalStateException("Missing default_web_client_id", e))
      }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder().addCredentialOption(signInOption).build()
    return try {
      val cred = credentialManager.getCredential(activity, request).credential
      if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
        val authRes =
          auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
        val user = authRes.user ?: return Result.failure(IllegalStateException("Null Firebase user"))
        val initRes = ensureUserAccountInitialized(user, preferredLang)
        if (initRes.isFailure) {
          return Result.failure(initRes.exceptionOrNull() ?: IllegalStateException("Profile init failed"))
        }
        Result.success(SignInOutcome(user, initRes.getOrDefault(false)))
      } else {
        Result.failure(IllegalStateException("Unexpected credential type"))
      }
    } catch (e: GetCredentialCancellationException) {
      Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
      Result.failure(e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      Log.e("Auth", "Google Sign-In failed", e)
      Result.failure(e)
    }
  }

  suspend fun signOut() {
    withContext(NonCancellable) {
      try {
        credentialManager.clearCredentialState(ClearCredentialStateRequest())
      } catch (e: Exception) {
        Log.w("Auth", "Failed to clear credential state: ${e.message}")
      } finally {
        try {
          auth.signOut()
        } catch (_: Exception) {}
      }
    }
  }

  private fun isAdminUser(user: FirebaseUser): Boolean =
    user.isEmailVerified && user.email?.equals(NovaAdminConstants.ADMIN_EMAIL, ignoreCase = true) == true

  suspend fun ensureUserAccountInitialized(
    user: FirebaseUser,
    preferredLang: String = "ar",
  ): Result<Boolean> {
    val path = "users/${user.uid}"
    return try {
      val userRef = db.collection("users").document(user.uid)
      val snap = userRef.get().await()
      val cleanName =
        (user.displayName?.take(100)?.ifBlank { null })
          ?: user.email?.substringBefore('@')?.take(40)
          ?: "Nova User"
      val cleanEmail = user.email?.take(160)
      val admin = isAdminUser(user)

      if (!snap.exists()) {
        val refCode = generateReferralCode(user.uid)
        val batch = db.batch()
        val createMap =
          mapOf(
            "userId" to user.uid,
            "displayName" to cleanName,
            "email" to cleanEmail,
            "preferredLanguage" to (if (preferredLang == "en") "en" else "ar"),
            "role" to (if (admin) "ADMIN" else "USER"),
            "status" to (if (admin) "APPROVED" else "PENDING"),
            "proActive" to admin,
            "points" to NovaAdminConstants.WELCOME_BONUS_POINTS,
            "welcomeBonusClaimed" to true,
            "aiRequestsUsed" to 0L,
            "aiQuotaLimit" to (if (admin) 99999L else NovaAdminConstants.DEFAULT_FREE_AI_QUOTA),
            "referralCode" to refCode,
            "referralCount" to 0L,
            "redeemedCardsCount" to 0L,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        val codeIndexRef = db.collection("referral_codes").document(refCode)
        val codeMap =
          mapOf(
            "code" to refCode,
            "ownerUid" to user.uid,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        batch.set(userRef, createMap)
        batch.set(codeIndexRef, codeMap)
        batch.commit().await()
        Result.success(true)
      } else {
        val updates =
          mapOf(
            "displayName" to cleanName,
            "email" to cleanEmail,
            "updatedAt" to FieldValue.serverTimestamp(),
          ).filterValues { it != null }
        userRef.update(updates).await()

        val existingRefCode = snap.getString("referralCode")
        if (!existingRefCode.isNullOrBlank()) {
          val codeIndexRef = db.collection("referral_codes").document(existingRefCode)
          if (!codeIndexRef.get().await().exists()) {
            codeIndexRef
              .set(
                mapOf(
                  "code" to existingRefCode,
                  "ownerUid" to user.uid,
                  "createdAt" to FieldValue.serverTimestamp(),
                )
              )
              .await()
          }
        }
        Result.success(false)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  fun observeUserAccount(uid: String): Flow<UserAccountDoc?> {
    if (uid.isBlank()) return emptyFlow()
    val path = "users/$uid"
    return db
      .collection("users")
      .document(uid)
      .snapshots()
      .map { snap ->
        if (!snap.exists()) null
        else snap.toObject(UserAccountDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .catch { e ->
        if (isRealCancellation(e)) throw e
        handleFirestoreError(e, OperationType.GET, path)
        emit(null)
      }
  }

  fun observeMyReferrals(uid: String): Flow<List<ReferralRecordDoc>> {
    if (uid.isBlank()) return emptyFlow()
    val path = "referrals"
    return db
      .collection("referrals")
      .whereEqualTo("inviterUid", uid)
      .snapshots()
      .map { snap ->
        snap
          .toObjects(ReferralRecordDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
          .sortedByDescending { it.createdAt?.seconds ?: 0L }
      }
      .catch { e ->
        if (isRealCancellation(e)) throw e
        handleFirestoreError(e, OperationType.LIST, path)
        emit(emptyList())
      }
  }

  suspend fun updateAccessNote(uid: String, note: String): Result<Unit> {
    val path = "users/$uid"
    return try {
      db
        .collection("users")
        .document(uid)
        .update(
          mapOf(
            "accessNote" to note.trim().take(280),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updatePreferredLanguage(uid: String, langCode: String): Result<Unit> {
    val path = "users/$uid"
    return try {
      db
        .collection("users")
        .document(uid)
        .update(
          mapOf(
            "preferredLanguage" to (if (langCode == "en") "en" else "ar"),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun requireCloudQuotaForCurrentUser(): Result<Unit> {
    val uid = try { auth.currentUser?.uid } catch (_: Exception) { null }
    if (uid.isNullOrBlank()) {
      return Result.failure(NovaAccountException("AUTH_REQUIRED", "Google Sign-In required for Cloud AI."))
    }
    return consumeAiQuotaIfAllowed(uid)
  }

  suspend fun consumeAiQuotaIfAllowed(uid: String): Result<Unit> {
    val path = "users/$uid"
    return try {
      val userRef = db.collection("users").document(uid)
      db.runTransaction { tx ->
          val snap = tx.get(userRef)
          if (!snap.exists()) {
            throw NovaAccountException("NO_ACCOUNT", "User profile not found.")
          }
          val status = snap.getString("status") ?: "PENDING"
          val role = snap.getString("role") ?: "USER"
          val email = snap.getString("email")
          val isAdmin =
            role == "ADMIN" && email?.equals(NovaAdminConstants.ADMIN_EMAIL, ignoreCase = true) == true
          if (!isAdmin && status == "BANNED") {
            throw NovaAccountException("BANNED", "Account suspended by Admin.")
          }
          if (!isAdmin && status != "APPROVED") {
            throw NovaAccountException("PENDING", "Account awaiting Admin approval.")
          }
          val proActive = snap.getBoolean("proActive") == true
          val used = (snap.get("aiRequestsUsed") as? Number)?.toLong() ?: 0L
          val limit = (snap.get("aiQuotaLimit") as? Number)?.toLong() ?: NovaAdminConstants.DEFAULT_FREE_AI_QUOTA
          if (!isAdmin && !proActive && used >= limit) {
            throw NovaAccountException("QUOTA_EXCEEDED", "AI request quota reached ($used/$limit).")
          }
          tx.update(
            userRef,
            mapOf(
              "aiRequestsUsed" to (used + 1L),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        .await()
      Result.success(Unit)
    } catch (e: NovaAccountException) {
      Result.failure(e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun redeemRechargeCard(
    uid: String,
    userEmail: String?,
    rawCode: String,
  ): Result<RechargeCardDoc> {
    val code = rawCode.trim().uppercase()
    if (!code.matches(Regex("^[A-Z0-9\\-]{6,32}$"))) {
      return Result.failure(NovaAccountException("INVALID_CARD_FORMAT", "Invalid card code format."))
    }
    val path = "recharge_cards/$code"
    return try {
      val cardRef = db.collection("recharge_cards").document(code)
      val userRef = db.collection("users").document(uid)
      val redeemedCard =
        db.runTransaction { tx ->
            val cardSnap = tx.get(cardRef)
            val userSnap = tx.get(userRef)
            if (!cardSnap.exists()) {
              throw NovaAccountException("CARD_NOT_FOUND", "Card code not found.")
            }
            if (!userSnap.exists()) {
              throw NovaAccountException("NO_ACCOUNT", "Account not initialized.")
            }
            val cardStatus = cardSnap.getString("status") ?: "AVAILABLE"
            if (cardStatus == "REDEEMED") {
              throw NovaAccountException("CARD_ALREADY_REDEEMED", "Card already redeemed.")
            }
            if (cardStatus != "AVAILABLE") {
              throw NovaAccountException("CARD_DISABLED", "Card is disabled.")
            }
            val pointsValue = (cardSnap.get("pointsValue") as? Number)?.toLong() ?: 0L
            val grantsPro = cardSnap.getBoolean("grantsPro") == true

            val currentPoints = (userSnap.get("points") as? Number)?.toLong() ?: 0L
            val currentPro = userSnap.getBoolean("proActive") == true
            val currentCards = (userSnap.get("redeemedCardsCount") as? Number)?.toLong() ?: 0L

            tx.update(
              cardRef,
              mapOf(
                "status" to "REDEEMED",
                "redeemedByUid" to uid,
                "redeemedByEmail" to (userEmail?.take(160) ?: ""),
                "redeemedAt" to FieldValue.serverTimestamp(),
              ),
            )
            tx.update(
              userRef,
              mapOf(
                "points" to (currentPoints + pointsValue),
                "proActive" to (currentPro || grantsPro),
                "redeemedCardsCount" to (currentCards + 1L),
                "lastRedeemedCardCode" to code,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            RechargeCardDoc(
              id = code,
              code = code,
              pointsValue = pointsValue,
              grantsPro = grantsPro,
              status = "REDEEMED",
              redeemedByUid = uid,
              redeemedByEmail = userEmail,
            )
          }
          .await()
      Result.success(redeemedCard)
    } catch (e: NovaAccountException) {
      Result.failure(e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun applyReferralCode(
    uid: String,
    myEmail: String?,
    myDisplayName: String?,
    rawCode: String,
  ): Result<Long> {
    val code = rawCode.trim().uppercase()
    if (!code.matches(Regex("^[A-Z0-9\\-]{4,24}$"))) {
      return Result.failure(NovaAccountException("INVALID_REF_CODE", "Invalid referral code format."))
    }
    val path = "referrals/$uid"
    return try {
      val codeDoc = db.collection("referral_codes").document(code).get().await()
      if (!codeDoc.exists()) {
        return Result.failure(NovaAccountException("REF_CODE_NOT_FOUND", "Referral code does not exist."))
      }
      val inviterUid = codeDoc.getString("ownerUid")
        ?: return Result.failure(NovaAccountException("REF_CODE_NOT_FOUND", "Invalid referral owner."))
      if (inviterUid == uid) {
        return Result.failure(NovaAccountException("SELF_REFERRAL", "You cannot use your own referral code."))
      }

      val inviterRef = db.collection("users").document(inviterUid)
      val myRef = db.collection("users").document(uid)
      val referralRef = db.collection("referrals").document(uid)

      val bonusAwarded =
        db.runTransaction { tx ->
            val mySnap = tx.get(myRef)
            val inviterSnap = tx.get(inviterRef)
            val existingRef = tx.get(referralRef)

            if (!mySnap.exists() || !inviterSnap.exists()) {
              throw NovaAccountException("NO_ACCOUNT", "Account not found.")
            }
            if (existingRef.exists() || !mySnap.getString("referredByCode").isNullOrBlank()) {
              throw NovaAccountException("ALREADY_REFERRED", "Referral code already claimed on this account.")
            }

            val nextCount = ((inviterSnap.get("referralCount") as? Number)?.toLong() ?: 0L) + 1L
            val bonus =
              if (nextCount >= NovaAdminConstants.REFERRAL_MIN_COUNT_FOR_BONUS) {
                NovaAdminConstants.REFERRAL_BONUS_POINTS
              } else 0L
            val inviterPoints = ((inviterSnap.get("points") as? Number)?.toLong() ?: 0L) + bonus

            val cleanMyName =
              (myDisplayName?.take(100)?.ifBlank { null })
                ?: myEmail?.substringBefore('@')?.take(40)
                ?: "Nova User"

            val referralData =
              mapOf(
                "referredUid" to uid,
                "referredEmail" to myEmail?.take(160),
                "referredName" to cleanMyName,
                "inviterUid" to inviterUid,
                "codeUsed" to code,
                "inviterReferralNumber" to nextCount,
                "bonusAwardedToInviter" to bonus,
                "createdAt" to FieldValue.serverTimestamp(),
              ).filterValues { it != null }

            tx.set(referralRef, referralData)
            tx.update(
              inviterRef,
              mapOf(
                "referralCount" to nextCount,
                "points" to inviterPoints,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            tx.update(
              myRef,
              mapOf(
                "referredByCode" to code,
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
            bonus
          }
          .await()
      Result.success(bonusAwarded)
    } catch (e: NovaAccountException) {
      Result.failure(e)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  // --- ADMIN GOVERNANCE STREAMS & MUTATIONS (ghifaramamo@gmail.com ONLY) ---

  fun observeAllUsersAdmin(): Flow<List<UserAccountDoc>> {
    return db
      .collection("users")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(UserAccountDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .catch { e ->
        if (isRealCancellation(e)) throw e
        handleFirestoreError(e, OperationType.LIST, "users")
        emit(emptyList())
      }
  }

  fun observeAllRechargeCardsAdmin(): Flow<List<RechargeCardDoc>> {
    return db
      .collection("recharge_cards")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(RechargeCardDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .catch { e ->
        if (isRealCancellation(e)) throw e
        handleFirestoreError(e, OperationType.LIST, "recharge_cards")
        emit(emptyList())
      }
  }

  fun observeAllReferralsAdmin(): Flow<List<ReferralRecordDoc>> {
    return db
      .collection("referrals")
      .orderBy("createdAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snap ->
        snap.toObjects(ReferralRecordDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
      }
      .catch { e ->
        if (isRealCancellation(e)) throw e
        handleFirestoreError(e, OperationType.LIST, "referrals")
        emit(emptyList())
      }
  }

  suspend fun adminUpdateUser(
    targetUid: String,
    status: String? = null,
    proActive: Boolean? = null,
    points: Long? = null,
    aiQuotaLimit: Long? = null,
    aiRequestsUsed: Long? = null,
  ): Result<Unit> {
    val path = "users/$targetUid"
    val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
    if (status != null) updates["status"] = status
    if (proActive != null) updates["proActive"] = proActive
    if (points != null) updates["points"] = points.coerceAtLeast(0L)
    if (aiQuotaLimit != null) updates["aiQuotaLimit"] = aiQuotaLimit.coerceAtLeast(0L)
    if (aiRequestsUsed != null) updates["aiRequestsUsed"] = aiRequestsUsed.coerceAtLeast(0L)
    return try {
      db.collection("users").document(targetUid).update(updates).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun adminCreateRechargeCard(
    adminUid: String,
    rawCode: String?,
    pointsValue: Long,
    grantsPro: Boolean,
  ): Result<String> {
    val code =
      rawCode?.trim()?.uppercase()?.takeIf { it.matches(Regex("^[A-Z0-9\\-]{6,32}$")) }
        ?: generateRechargeCardCode()
    val path = "recharge_cards/$code"
    return try {
      val ref = db.collection("recharge_cards").document(code)
      if (ref.get().await().exists()) {
        return Result.failure(NovaAccountException("CODE_EXISTS", "Card code already exists."))
      }
      ref
        .set(
          mapOf(
            "code" to code,
            "pointsValue" to pointsValue.coerceIn(0L, 1_000_000L),
            "grantsPro" to grantsPro,
            "status" to "AVAILABLE",
            "createdByUid" to adminUid,
            "createdAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(code)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun adminSetRechargeCardDisabled(code: String, disable: Boolean): Result<Unit> {
    val path = "recharge_cards/$code"
    return try {
      db
        .collection("recharge_cards")
        .document(code)
        .update("status", if (disable) "DISABLED" else "AVAILABLE")
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  private fun isRealCancellation(e: Throwable): Boolean {
    if (e !is CancellationException) return false
    val hasFirestoreCause =
      generateSequence<Throwable>(e) { it.cause }.any { it is FirebaseFirestoreException }
    return !hasFirestoreCause
  }

  companion object {
    private val random = SecureRandom()
    private val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"

    fun generateReferralCode(uid: String): String {
      val hashPart = uid.hashCode().toUInt().toString(36).uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(4).padEnd(4, 'N')
      val randPart = buildString {
        repeat(4) { append(alphabet[random.nextInt(alphabet.length)]) }
      }
      return "NOVA$hashPart$randPart".take(12)
    }

    fun generateRechargeCardCode(): String {
      fun block() = buildString { repeat(4) { append(alphabet[random.nextInt(alphabet.length)]) } }
      return "NOVA-${block()}-${block()}"
    }
  }
}
