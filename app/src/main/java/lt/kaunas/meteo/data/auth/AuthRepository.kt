package lt.kaunas.meteo.data.auth

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class AuthRepository(
    private val firebaseAuth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    val currentUserFlow: Flow<FirebaseUser?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            trySend(auth.currentUser)
        }
        firebaseAuth.addAuthStateListener(listener)
        awaitClose {
            firebaseAuth.removeAuthStateListener(listener)
        }
    }

    suspend fun signIn(email: String, password: String): Result<FirebaseUser> =
        suspendCancellableCoroutine { continuation ->
            firebaseAuth.signInWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user != null) {
                        continuation.resume(Result.success(user))
                    } else {
                        continuation.resume(
                            Result.failure(IllegalStateException("Nepavyko gauti vartotojo duomenų."))
                        )
                    }
                }
                .addOnFailureListener { exception ->
                    continuation.resume(Result.failure(Exception(mapAuthError(exception))))
                }
        }

    suspend fun register(email: String, password: String): Result<FirebaseUser> =
        suspendCancellableCoroutine { continuation ->
            firebaseAuth.createUserWithEmailAndPassword(email.trim(), password)
                .addOnSuccessListener { result ->
                    val user = result.user
                    if (user != null) {
                        continuation.resume(Result.success(user))
                    } else {
                        continuation.resume(
                            Result.failure(IllegalStateException("Nepavyko sukurti paskyros."))
                        )
                    }
                }
                .addOnFailureListener { exception ->
                    continuation.resume(Result.failure(Exception(mapAuthError(exception))))
                }
        }

    fun signOut() {
        firebaseAuth.signOut()
    }

    private fun mapAuthError(exception: Exception): String = when (exception) {
        is FirebaseAuthWeakPasswordException ->
            "Slaptažodis per trumpas. Naudokite bent 6 simbolius."
        is FirebaseAuthInvalidCredentialsException ->
            "Neteisingas el. pašto formatas arba slaptažodis."
        is FirebaseAuthInvalidUserException ->
            "Vartotojas su šiuo el. paštu nerastas."
        is FirebaseAuthUserCollisionException ->
            "Paskyra su šiuo el. paštu jau egzistuoja."
        is FirebaseNetworkException ->
            "Nėra interneto ryšio. Patikrinkite tinklą ir bandykite dar kartą."
        else ->
            exception.localizedMessage ?: "Autentifikavimo klaida. Patikrinkite duomenis."
    }
}
