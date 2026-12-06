package com.hamsood.fundmanager

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.hamsood.fundmanager.data.AppDatabase
import com.hamsood.fundmanager.domain.PhysicalDrawProcessor
import com.hamsood.fundmanager.sms.SmsTransactionReader
import com.hamsood.fundmanager.ui.BiometricLockScreen
import com.hamsood.fundmanager.ui.HamSoodTheme
import com.hamsood.fundmanager.ui.MainAppScreen
import kotlinx.coroutines.launch

class MainActivity : FragmentActivity() {

    private var isAuthenticated by mutableStateOf(false)
    private var expectedPin by mutableStateOf("1234")
    private var authErrorMessage by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val db = AppDatabase.getDatabase(this)
        val dao = db.fundDao()
        val drawProcessor = PhysicalDrawProcessor(dao)
        val smsReader = SmsTransactionReader(this, dao)

        lifecycleScope.launch {
            val sec = dao.getSecurityConfig()
            if (sec != null) {
                expectedPin = sec.pinCode
                if (!sec.fingerprintEnabled) {
                    isAuthenticated = true
                    return@launch
                }
            }
            triggerBiometricPrompt()
        }

        setContent {
            HamSoodTheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    if (isAuthenticated) {
                        MainAppScreen(
                            dao = dao,
                            drawProcessor = drawProcessor,
                            smsReader = smsReader
                        )
                    } else {
                        BiometricLockScreen(
                            expectedPin = expectedPin,
                            errorMessage = authErrorMessage,
                            onAuthenticateBiometric = { triggerBiometricPrompt() },
                            onAuthenticatedSuccess = { isAuthenticated = true }
                        )
                    }
                }
            }
        }
    }

    private fun triggerBiometricPrompt() {
        val biometricManager = BiometricManager.from(this)
        val canAuthenticate = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )

        if (canAuthenticate != BiometricManager.BIOMETRIC_SUCCESS) {
            return
        }

        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    authErrorMessage = null
                    isAuthenticated = true
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    authErrorMessage = "احراز هویت بیومتریک انجام نشد: $errString"
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    authErrorMessage = "اثر انگشت مطابقت نداشت. دوباره تلاش کنید یا از پین کد استفاده نمایید."
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("ورود امن به هم‌سود پرو")
            .setSubtitle("لطفاً اثر انگشت خود را اسکن کنید")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        biometricPrompt.authenticate(promptInfo)
    }
}
