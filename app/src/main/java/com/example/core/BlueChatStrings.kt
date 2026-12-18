package com.example.core

import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException

data class AuthUiStrings(
    val tagline: String,
    val heroSubtitle: String,
    val tabGoogle: String,
    val tabEmail: String,
    val tabPhone: String,
    val googleHeading: String,
    val googleSubtitle: String,
    val signInWithGoogle: String,
    val signingIn: String,
    val emailLoginTitle: String,
    val emailSignUpTitle: String,
    val fullNameLabel: String,
    val emailLabel: String,
    val passwordLabel: String,
    val confirmPasswordLabel: String,
    val loginButton: String,
    val createAccountButton: String,
    val switchToSignUp: String,
    val switchToLogin: String,
    val forgotPassword: String,
    val resetPasswordTitle: String,
    val resetPasswordDesc: String,
    val sendResetEmail: String,
    val resetEmailSent: String,
    val phoneHeading: String,
    val phoneSubtitle: String,
    val phoneNumberLabel: String,
    val selectCountry: String,
    val searchCountry: String,
    val sendOtpButton: String,
    val sendingOtp: String,
    val enterOtpTitle: String,
    val otpLabel: String,
    val verifyOtpButton: String,
    val verifyingOtp: String,
    val resendOtp: String,
    val resendInSeconds: (Int) -> String,
    val changeNumber: String,
    val verifyEmailBannerTitle: String,
    val verifyEmailBannerBody: String,
    val resendVerification: String,
    val checkVerified: String,
    val accountSecurityTitle: String,
    val linkedMethodsLabel: String,
    val linkGoogle: String,
    val linkEmail: String,
    val linkPhone: String,
    val changePassword: String,
    val currentPassword: String,
    val newPassword: String,
    val confirmNewPassword: String,
    val savePassword: String,
    val unlink: String,
    val verifiedBadge: String,
    val unverifiedBadge: String,
    val cancel: String,
    val close: String,
    val languageLabel: String
)

object BlueChatStrings {
    private val en = AuthUiStrings(
        tagline = "CONNECT. CHAT. SHARE.",
        heroSubtitle = "Encrypted messaging, WebRTC HD voice & video calls, 24h stories, and Blue AI in English & Sinhala.",
        tabGoogle = "Google",
        tabEmail = "Email",
        tabPhone = "Phone OTP",
        googleHeading = "Instant Google Sign-In",
        googleSubtitle = "One-tap sign-in backed by Google Credential Manager to sync chats, calls, and contacts.",
        signInWithGoogle = "Sign in with Google",
        signingIn = "Signing in...",
        emailLoginTitle = "Sign In with Email",
        emailSignUpTitle = "Create Blue Chat Account",
        fullNameLabel = "Full Name",
        emailLabel = "Email Address",
        passwordLabel = "Password (min 8 chars)",
        confirmPasswordLabel = "Confirm Password",
        loginButton = "Sign In",
        createAccountButton = "Create Account",
        switchToSignUp = "New to Blue Chat? Create Account",
        switchToLogin = "Already have an account? Sign In",
        forgotPassword = "Forgot Password?",
        resetPasswordTitle = "Reset Password",
        resetPasswordDesc = "Enter your email address and we'll send a Firebase password reset link.",
        sendResetEmail = "Send Reset Link",
        resetEmailSent = "Password reset email sent! Check your inbox or spam folder.",
        phoneHeading = "Phone SMS Verification",
        phoneSubtitle = "Sign in with any international mobile number via real Firebase SMS OTP.",
        phoneNumberLabel = "Mobile Number",
        selectCountry = "Select Country Code",
        searchCountry = "Search country or dial code (e.g. Sri Lanka, +94)",
        sendOtpButton = "Send SMS OTP",
        sendingOtp = "Sending OTP...",
        enterOtpTitle = "Enter 6-Digit SMS Code",
        otpLabel = "Verification Code (OTP)",
        verifyOtpButton = "Verify & Continue",
        verifyingOtp = "Verifying...",
        resendOtp = "Resend OTP",
        resendInSeconds = { sec -> "Resend OTP in ${sec}s" },
        changeNumber = "Change Number",
        verifyEmailBannerTitle = "Verify Your Email Address",
        verifyEmailBannerBody = "A verification link was sent to your inbox. Verify to secure password recovery and admin privileges.",
        resendVerification = "Resend Email",
        checkVerified = "I Verified",
        accountSecurityTitle = "Linked Sign-In Methods & Password",
        linkedMethodsLabel = "All linked providers share one profile, chat history, and contacts.",
        linkGoogle = "Link Google Account",
        linkEmail = "Link Email & Password",
        linkPhone = "Link Phone Number (OTP)",
        changePassword = "Change Password",
        currentPassword = "Current Password",
        newPassword = "New Password (min 8 chars)",
        confirmNewPassword = "Confirm New Password",
        savePassword = "Update Password",
        unlink = "Unlink",
        verifiedBadge = "Verified",
        unverifiedBadge = "Unverified",
        cancel = "Cancel",
        close = "Close",
        languageLabel = "Language / භාෂාව"
    )

    private val si = AuthUiStrings(
        tagline = "සම්බන්ධ වන්න. කතා කරන්න. බෙදාගන්න.",
        heroSubtitle = "ආරක්ෂිත පණිවිඩ, WebRTC HD ඇමතුම්, පැය 24 Stories සහ Blue AI සිංහල හා ඉංග්‍රීසි භාෂාවෙන්.",
        tabGoogle = "Google",
        tabEmail = "විද්‍යුත් තැපෑල",
        tabPhone = "දුරකථන OTP",
        googleHeading = "Google මගින් පිවිසෙන්න",
        googleSubtitle = "ඔබගේ පණිවිඩ, ඇමතුම් සහ සම්බන්ධතා සමමුහුර්ත කිරීමට Google Credential Manager මගින් එක්-ටැප් පිවිසුම.",
        signInWithGoogle = "Google සමඟ පිවිසෙන්න",
        signingIn = "පිවිසෙමින් පවතී...",
        emailLoginTitle = "විද්‍යුත් තැපෑලෙන් පිවිසෙන්න",
        emailSignUpTitle = "නව Blue Chat ගිණුමක් සාදන්න",
        fullNameLabel = "සම්පූර්ණ නම",
        emailLabel = "විද්‍යුත් තැපැල් ලිපිනය",
        passwordLabel = "මුරපදය (අවම අක්ෂර 8)",
        confirmPasswordLabel = "මුරපදය තහවුරු කරන්න",
        loginButton = "පිවිසෙන්න",
        createAccountButton = "ගිණුම සාදන්න",
        switchToSignUp = "නව පරිශීලකයෙක්ද? ගිණුමක් සාදන්න",
        switchToLogin = "දැනටමත් ගිණුමක් තිබේද? පිවිසෙන්න",
        forgotPassword = "මුරපදය අමතකද?",
        resetPasswordTitle = "මුරපදය යළි සකසන්න",
        resetPasswordDesc = "මුරපදය යළි සැකසීමේ සබැඳිය ලබාගැනීමට ඔබේ විද්‍යුත් තැපෑල ඇතුළත් කරන්න.",
        sendResetEmail = "සබැඳිය යවන්න",
        resetEmailSent = "මුරපදය යළි සැකසීමේ ඊමේල් පණිවිඩය යවන ලදී!",
        phoneHeading = "SMS OTP දුරකථන පිවිසුම",
        phoneSubtitle = "ඕනෑම රටක දුරකථන අංකයක් භාවිතයෙන් සැබෑ Firebase SMS OTP හරහා පිවිසෙන්න.",
        phoneNumberLabel = "දුරකථන අංකය",
        selectCountry = "රටේ කේතය තෝරන්න",
        searchCountry = "රට හෝ කේතය සොයන්න (උදා: Sri Lanka, +94)",
        sendOtpButton = "SMS OTP යවන්න",
        sendingOtp = "OTP යවමින් පවතී...",
        enterOtpTitle = "අංක 6ක SMS කේතය ඇතුළත් කරන්න",
        otpLabel = "සත්‍යාපන කේතය (OTP)",
        verifyOtpButton = "තහවුරු කර පිවිසෙන්න",
        verifyingOtp = "පරීක්ෂා කරමින්...",
        resendOtp = "OTP නැවත යවන්න",
        resendInSeconds = { sec -> "තත්පර ${sec}කින් නැවත යවන්න" },
        changeNumber = "අංකය වෙනස් කරන්න",
        verifyEmailBannerTitle = "ඔබගේ විද්‍යුත් තැපෑල තහවුරු කරන්න",
        verifyEmailBannerBody = "තහවුරු කිරීමේ සබැඳියක් ඔබගේ inbox වෙත යවා ඇත.",
        resendVerification = "නැවත යවන්න",
        checkVerified = "තහවුරු කළා",
        accountSecurityTitle = "සම්බන්ධිත පිවිසුම් ක්‍රම සහ මුරපදය",
        linkedMethodsLabel = "සම්බන්ධ කළ සියලු ක්‍රම එකම පැතිකඩක් හා චැට් ඉතිහාසයක් භාවිතා කරයි.",
        linkGoogle = "Google ගිණුම සම්බන්ධ කරන්න",
        linkEmail = "Email සහ මුරපදය සම්බන්ධ කරන්න",
        linkPhone = "දුරකථන අංකය සම්බන්ධ කරන්න (OTP)",
        changePassword = "මුරපදය වෙනස් කරන්න",
        currentPassword = "වත්මන් මුරපදය",
        newPassword = "නව මුරපදය (අවම අක්ෂර 8)",
        confirmNewPassword = "නව මුරපදය තහවුරු කරන්න",
        savePassword = "මුරපදය යාවත්කාලීන කරන්න",
        unlink = "වෙන් කරන්න",
        verifiedBadge = "තහවුරුයි",
        unverifiedBadge = "තහවුරු නැත",
        cancel = "අවලංගු කරන්න",
        close = "වසන්න",
        languageLabel = "භාෂාව / Language"
    )

    fun get(lang: String): AuthUiStrings = if (lang == "si") si else en

    fun mapAuthError(error: Throwable, lang: String): String {
        val isSi = lang == "si"
        if (error is FirebaseNetworkException) {
            return if (isSi) "ජාල දෝෂයකි. අන්තර්ජාල සම්බන්ධතාවය පරීක්ෂා කර නැවත උත්සාහ කරන්න."
            else "Network error. Please check your internet connection and try again."
        }
        val code = (error as? FirebaseAuthException)?.errorCode.orEmpty()
        return when (code) {
            "ERROR_INVALID_EMAIL" ->
                if (isSi) "වලංගු නොවන විද්‍යුත් තැපැල් ලිපිනයකි." else "Please enter a valid email address."
            "ERROR_WRONG_PASSWORD", "ERROR_INVALID_CREDENTIAL" ->
                if (isSi) "විද්‍යුත් තැපෑල, මුරපදය හෝ OTP කේතය වැරදිය." else "Incorrect email, password, or expired credential."
            "ERROR_USER_NOT_FOUND" ->
                if (isSi) "මෙම විද්‍යුත් තැපෑල සඳහා ගිණුමක් හමු නොවීය." else "No account found with that email. Try creating one."
            "ERROR_EMAIL_ALREADY_IN_USE", "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", "ERROR_CREDENTIAL_ALREADY_IN_USE" ->
                if (isSi) "මෙම ගිණුම දැනටමත් පවතී. දැනට පවතින ක්‍රමයෙන් පිවිස Settings හිදී ගිණුම් සම්බන්ධ කරන්න."
                else "An account already exists with this email or phone. Sign in with your original method and link this credential in Settings to avoid duplicates."
            "ERROR_PROVIDER_ALREADY_LINKED" ->
                if (isSi) "මෙම පිවිසුම් ක්‍රමය දැනටමත් ඔබගේ ගිණුමට සම්බන්ධ කර ඇත."
                else "This sign-in method is already linked to your account."
            "ERROR_WEAK_PASSWORD" ->
                if (isSi) "මුරපදය දුර්වලයි. අවම අක්ෂර 8ක් භාවිතා කරන්න." else "Password is too weak. Use at least 8 characters."
            "ERROR_INVALID_VERIFICATION_CODE" ->
                if (isSi) "වැරදි OTP කේතයකි. SMS පණිවිඩය පරීක්ෂා කර නැවත ඇතුළත් කරන්න."
                else "Invalid OTP code. Please check the SMS and re-enter the 6 digits."
            "ERROR_SESSION_EXPIRED" ->
                if (isSi) "OTP කේතයේ කාලය ඉකුත් වී ඇත. 'Resend OTP' ඔබන්න."
                else "Verification code expired. Tap Resend OTP to get a new code."
            "ERROR_TOO_MANY_REQUESTS", "ERROR_QUOTA_EXCEEDED" ->
                if (isSi) "උත්සාහ කිරීම් වැඩි නිසා තාවකාලිකව අවහිර කර ඇත. මඳ වේලාවකින් උත්සාහ කරන්න."
                else "Too many requests from this device. Please wait a few minutes before retrying."
            "ERROR_OPERATION_NOT_ALLOWED" ->
                if (isSi) "Firebase Console හි Email/Phone පිවිසුම සක්‍රීය කර නොමැත. Firebase Console > Authentication > Sign-in method පරීක්ෂා කරන්න."
                else "This sign-in provider is not enabled yet in Firebase Console > Authentication > Sign-in method."
            "ERROR_REQUIRES_RECENT_LOGIN" ->
                if (isSi) "ආරක්ෂාව සඳහා කරුණාකර නැවත පිවිස මුරපදය වෙනස් කරන්න."
                else "For security, please verify your current credentials or sign in again first."
            else -> error.localizedMessage
                ?: if (isSi) "සත්‍යාපන දෝෂයකි. නැවත උත්සාහ කරන්න." else "Authentication failed. Please try again."
        }
    }
}
