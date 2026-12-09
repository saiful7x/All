package com.saiful.vipremote.data.firebase

import android.util.Log
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.saiful.vipremote.data.model.UserProfile
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

object UsernameValidator {
    private val pattern = Regex("^[a-z0-9_]{3,20}$")

    fun normalize(raw: String): String = raw.trim().lowercase()

    fun validateUsername(raw: String): String? {
        val clean = normalize(raw)
        return when {
            clean.isEmpty() -> "Username is required."
            clean.length < 3 -> "Username must be at least 3 characters."
            clean.length > 20 -> "Username must be 20 characters or fewer."
            !pattern.matches(clean) -> "Use only lowercase letters, numbers, and underscores (_)."
            else -> null
        }
    }

    fun validatePassword(password: String): String? = when {
        password.isEmpty() -> "Password is required."
        password.length < 8 -> "Password must be at least 8 characters."
        else -> null
    }

    /**
     * Firebase Authentication does not natively offer a username/password provider.
     * Usernames are mapped to a deterministic internal synthetic alias so Firebase Auth
     * handles password hashing, token rotation, and persistent sessions securely without
     * ever storing plain-text passwords in Realtime Database.
     *
     * Limitation: This alias is not a deliverable inbox, so email verification and
     * password-reset emails are unavailable without real email migration.
     */
    fun toSyntheticEmail(username: String): String = "${normalize(username)}@saifulvip.example"
}

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val rootRef: DatabaseReference = FirebaseDatabase.getInstance().reference
) {
    companion object {
        private const val TAG = "SaifulAuthRepo"
    }

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val authStateFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            trySend(firebaseAuth.currentUser)
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }

    suspend fun signIn(rawUsername: String, password: String): Result<UserProfile> {
        val usernameErr = UsernameValidator.validateUsername(rawUsername)
        if (usernameErr != null) return Result.failure(IllegalArgumentException(usernameErr))
        val passwordErr = UsernameValidator.validatePassword(password)
        if (passwordErr != null) return Result.failure(IllegalArgumentException(passwordErr))

        val cleanName = UsernameValidator.normalize(rawUsername)
        return try {
            val result = auth.signInWithEmailAndPassword(
                UsernameValidator.toSyntheticEmail(cleanName),
                password
            ).await()
            val uid = result.user?.uid ?: return Result.failure(IllegalStateException("Authentication returned no user ID."))

            // Ensure profile and usernameIndex exist safely if migrating an older account
            val profileSnapshot = rootRef.child("users").child(uid).get().await()
            val resolvedName = profileSnapshot.child("username").getValue(String::class.java)
                ?: cleanName
            if (!profileSnapshot.exists()) {
                rootRef.child("users").child(uid).setValue(
                    mapOf("username" to resolvedName, "createdAt" to ServerValue.TIMESTAMP)
                ).await()
            }
            claimUsernameTransaction(rootRef.child("usernameIndex").child(resolvedName), uid)
            Result.success(UserProfile(uid = uid, username = resolvedName))
        } catch (e: FirebaseAuthInvalidUserException) {
            Log.w(TAG, "Sign-in failed: user not found")
            Result.failure(IllegalStateException("No account exists for @$cleanName."))
        } catch (e: FirebaseAuthInvalidCredentialsException) {
            Log.w(TAG, "Sign-in failed: invalid credentials")
            Result.failure(IllegalStateException("Incorrect username or password."))
        } catch (e: Exception) {
            Log.e(TAG, "Sign-in error: ${e.javaClass.simpleName}")
            Result.failure(IllegalStateException(e.message ?: "Unable to sign in. Check your connection."))
        }
    }

    suspend fun register(rawUsername: String, password: String): Result<UserProfile> {
        val usernameErr = UsernameValidator.validateUsername(rawUsername)
        if (usernameErr != null) return Result.failure(IllegalArgumentException(usernameErr))
        val passwordErr = UsernameValidator.validatePassword(password)
        if (passwordErr != null) return Result.failure(IllegalArgumentException(passwordErr))

        val cleanName = UsernameValidator.normalize(rawUsername)
        return try {
            val credential = auth.createUserWithEmailAndPassword(
                UsernameValidator.toSyntheticEmail(cleanName),
                password
            ).await()
            val firebaseUser = credential.user
                ?: return Result.failure(IllegalStateException("Account creation failed."))
            val uid = firebaseUser.uid

            val claimed = claimUsernameTransaction(rootRef.child("usernameIndex").child(cleanName), uid)
            if (!claimed) {
                runCatching { firebaseUser.delete().await() }
                auth.signOut()
                return Result.failure(IllegalStateException("Username @$cleanName is already taken."))
            }

            // Never store passwords or sensitive credentials in Realtime Database.
            rootRef.child("users").child(uid).setValue(
                mapOf(
                    "username" to cleanName,
                    "createdAt" to ServerValue.TIMESTAMP
                )
            ).await()

            rootRef.child("presence").child(uid).setValue(
                mapOf(
                    "username" to cleanName,
                    "state" to "online",
                    "lastSeen" to ServerValue.TIMESTAMP
                )
            ).await()

            Result.success(UserProfile(uid = uid, username = cleanName))
        } catch (e: FirebaseAuthUserCollisionException) {
            Log.w(TAG, "Registration rejected: duplicate username")
            Result.failure(IllegalStateException("Username @$cleanName is already registered."))
        } catch (e: Exception) {
            Log.e(TAG, "Registration error: ${e.javaClass.simpleName}")
            Result.failure(IllegalStateException(e.message ?: "Registration failed. Please try again."))
        }
    }

    suspend fun loadCurrentProfile(uid: String): UserProfile? {
        return try {
            val snap = rootRef.child("users").child(uid).get().await()
            val username = snap.child("username").getValue(String::class.java)
                ?: auth.currentUser?.email?.substringBefore("@")
                ?: return null
            val createdAt = snap.child("createdAt").getValue(Long::class.java) ?: 0L
            UserProfile(uid = uid, username = username, createdAt = createdAt)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load profile: ${e.javaClass.simpleName}")
            null
        }
    }

    suspend fun signOut(uid: String?) {
        if (uid != null) {
            runCatching {
                rootRef.child("presence").child(uid).updateChildren(
                    mapOf("state" to "offline", "lastSeen" to ServerValue.TIMESTAMP)
                ).await()
            }
        }
        auth.signOut()
    }

    private suspend fun claimUsernameTransaction(ref: DatabaseReference, uid: String): Boolean =
        suspendCoroutine { continuation ->
            ref.runTransaction(object : Transaction.Handler {
                override fun doTransaction(currentData: MutableData): Transaction.Result {
                    val existing = currentData.value as? String
                    if (existing != null && existing != uid) {
                        return Transaction.abort()
                    }
                    currentData.value = uid
                    return Transaction.success(currentData)
                }

                override fun onComplete(
                    error: DatabaseError?,
                    committed: Boolean,
                    snapshot: DataSnapshot?
                ) {
                    continuation.resume(error == null && committed)
                }
            })
        }
}
