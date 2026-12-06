package com.hamsood.fundmanager.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.hamsood.fundmanager.util.PersianFormatHelper

/**
 * فیلد متنی مجهز به دکمه ورود صوتی فارسی (Speech-to-Text)
 */
@Composable
fun VoiceOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    isNumeric: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default
) {
    val context = LocalContext.current

    val voiceLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = matches?.firstOrNull() ?: ""
            if (spokenText.isNotBlank()) {
                if (isNumeric) {
                    val digitsOnly = PersianFormatHelper.normalizeDigits(spokenText).filter { it.isDigit() }
                    if (digitsOnly.isNotEmpty()) {
                        onValueChange(digitsOnly)
                    } else {
                        Toast.makeText(context, "عدد معتبر شنیده نشد: $spokenText", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    onValueChange(spokenText.trim())
                }
            }
        }
    }

    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        modifier = modifier,
        keyboardOptions = keyboardOptions,
        trailingIcon = {
            IconButton(onClick = {
                try {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                        putExtra(RecognizerIntent.EXTRA_PROMPT, "لطفاً $label را بیان کنید...")
                    }
                    voiceLauncher.launch(intent)
                } catch (e: Exception) {
                    Toast.makeText(context, "سرویس تشخیص گفتار روی این گوشی فعال نیست.", Toast.LENGTH_SHORT).show()
                }
            }) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "ورود صوتی",
                    tint = EmeraldPrimary
                )
            }
        }
    )
}
