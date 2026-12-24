package com.zulhanpedia.catatan.quu.ui.lock

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.zulhanpedia.catatan.quu.data.prefs.AppPrefs
import com.zulhanpedia.catatan.quu.databinding.ActivityLockBinding
import com.zulhanpedia.catatan.quu.util.BiometricHelper

class LockActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLockBinding
    private lateinit var prefs: AppPrefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLockBinding.inflate(layoutInflater)
        setContentView(binding.root)

        prefs = AppPrefs(this)

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                moveTaskToBack(true)
            }
        })

        binding.btnUnlock.setOnClickListener {
            val pin = binding.etPin.text.toString().trim()
            if (prefs.verifyPin(pin)) {
                setResult(RESULT_OK)
                finish()
            } else {
                binding.etPin.error = "PIN salah"
                Toast.makeText(this, "PIN tidak sesuai", Toast.LENGTH_SHORT).show()
            }
        }

        val showBio = prefs.isBiometricEnabled && BiometricHelper.isAvailable(this)
        binding.btnBiometric.visibility = if (showBio) View.VISIBLE else View.GONE
        binding.btnBiometric.setOnClickListener { triggerBiometric() }

        if (showBio) {
            triggerBiometric()
        }
    }

    private fun triggerBiometric() {
        BiometricHelper.authenticate(
            activity = this,
            onSuccess = {
                setResult(RESULT_OK)
                finish()
            },
            onError = { msg ->
                Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            }
        )
    }
}
