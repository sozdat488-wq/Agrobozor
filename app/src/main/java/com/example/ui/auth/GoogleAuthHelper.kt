package com.example.ui.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import java.util.concurrent.TimeUnit

// Firebase Auth holatini kuzatish
internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

// SMS yuborish funksiyasi
fun sendVerificationCode(
    phoneNumber: String,
    activity: Activity,
    callbacks: PhoneAuthProvider.OnVerificationStateChangedCallbacks
) {
    val options = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneNumber)       // Masalan: +998901234567
        .setTimeout(60L, TimeUnit.SECONDS) // SMS kod 60 soniya amal qiladi
        .setActivity(activity)             // reCAPTCHA uchun kerak
        .setCallbacks(callbacks)           // Natijani qaytarish
        .build()
    PhoneAuthProvider.verifyPhoneNumber(options)
}

// SMS kodni tasdiqlash va tizimga kirish
fun signInWithPhoneAuthCredential(credential: PhoneAuthCredential, onComplete: (Boolean) -> Unit) {
    Firebase.auth.signInWithCredential(credential)
        .addOnCompleteListener { task ->
            if (task.isSuccessful) {
                Log.d("Auth", "Telefon orqali muvaffaqiyatli kirdi")
                onComplete(true)
            } else {
                Log.e("Auth", "Kodni tasdiqlashda xatolik: ${task.exception?.message}")
                onComplete(false)
            }
        }
}

// Tizimdan chiqish
fun signOutFirebase(onSignOutComplete: () -> Unit = {}) {
    Firebase.auth.signOut()
    onSignOutComplete()
}

// AppCheck sozlash (buni hozircha soddalashtirdik)
fun configureAppCheck(context: Context, intent: Intent): Boolean {
    return true
}
