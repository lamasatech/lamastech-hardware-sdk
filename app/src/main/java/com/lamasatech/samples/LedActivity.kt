package com.lamasatech.samples

import android.os.Bundle
import com.lamasatech.kioskhardware.products.capabilities.ledcontrol.LedColor
import com.lamasatech.samples.databinding.ActivityLedBinding
import com.lamasatech.samples.util.safeCall

class LedActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = ActivityLedBinding.inflate(layoutInflater)
        setContentView(b.root)
        title = "LED Control"

        b.btnGreenOn.setOnClickListener { safeCall(b.tvResult) { device?.setLightChannel(LedColor.GREEN, true) } }
        b.btnGreenOff.setOnClickListener { safeCall(b.tvResult) { device?.setLightChannel(LedColor.GREEN, false) } }
        b.btnRedOn.setOnClickListener { safeCall(b.tvResult) { device?.setLightChannel(LedColor.RED, true) } }
        b.btnRedOff.setOnClickListener { safeCall(b.tvResult) { device?.setLightChannel(LedColor.RED, false) } }
        b.btnWhiteOn.setOnClickListener { safeCall(b.tvResult) { device?.setLightChannel(LedColor.WHITE, true) } }
        b.btnWhiteOff.setOnClickListener { safeCall(b.tvResult) { device?.setLightChannel(LedColor.WHITE, false) } }
        b.btnTurnOnGreen.setOnClickListener { safeCall(b.tvResult) { device?.turnOnLight(LedColor.GREEN) } }
        b.btnTurnOnRed.setOnClickListener { safeCall(b.tvResult) { device?.turnOnLight(LedColor.RED) } }
        b.btnTurnOnWhite.setOnClickListener { safeCall(b.tvResult) { device?.turnOnLight(LedColor.WHITE) } }
        b.btnTurnOffAll.setOnClickListener { safeCall(b.tvResult) { device?.turnOffLight() } }
        b.btnSupportedColors.setOnClickListener { safeCall(b.tvResult) { device?.getSupportedLightColors() } }
    }
}
