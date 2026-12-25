package com.daddyssafety.core.data.repository

import com.daddyssafety.core.firebase.FirebaseStatusProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class AuthenticatedUser(
    val uid: String,
    val email: String,
    val displayName: String,
    val emailVerified: Boolean
)

@Singleton
class AuthRepository @Inject constructor(
    private val firebaseStatusProvider: FirebaseStatusProvider
) {
    private val authOrNull: FirebaseAuth?
        get() = firebaseStatusProvider.getAuthOrNull()

    val currentUser: AuthenticatedUser?
        get() = authOrNull?.currentUser?.toModel()

    fun observeAuthState(): Flow<AuthenticatedUser?> {
        val auth = authOrNull ?: return flowOf(null)
        return callbackFlow {
            val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                trySend(firebaseAuth.currentUser?.toModel())
            }
            auth.addAuthStateListener(listener)
            trySend(auth.currentUser?.toModel())
            awaitClose { auth.removeAuthStateListener(listener) }
        }
    }

    suspend fun signIn(email: String, password: String): Result<AuthenticatedUser> = runCatching {
        val auth = requireNotNull(authOrNull) { "Firebase Auth is not configured." }
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val user = requireNotNull(result.user) { "Sign-in returned no user session." }
        user.toModel()
    }

    suspend fun register(
        email: String,
        password: String,
        displayName: String
    ): Result<AuthenticatedUser> = runCatching {
        val auth = requireNotNull(authOrNull) { "Firebase Auth is not configured." }
        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = requireNotNull(result.user) { "Registration returned no user session." }
        if (displayName.isNotBlank()) {
            val request = UserProfileChangeRequest.Builder()
                .setDisplayName(displayName.trim())
                .build()
            user.updateProfile(request).await()
        }
        runCatching { user.sendEmailVerification().await() }
        (auth.currentUser ?: user).toModel()
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = runCatching {
        val auth = requireNotNull(authOrNull) { "Firebase Auth is not configured." }
        auth.sendPasswordResetEmail(email.trim()).await()
    }

    fun signOut() {
        authOrNull?.signOut()
    }

    private fun FirebaseUser.toModel(): AuthenticatedUser = AuthenticatedUser(
        uid = uid,
        email = email.orEmpty(),
        displayName = displayName.orEmpty(),
        emailVerified = isEmailVerified
    )
}
