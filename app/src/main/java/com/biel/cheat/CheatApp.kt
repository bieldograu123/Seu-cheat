package com.biel.cheat

import android.app.Application
import android.content.Intent

class CheatApp : Application() {
    var grantCode: Int = 0
    var grantData: Intent? = null
    fun onGrant(code: Int, data: Intent) {
        grantCode = code; grantData = data
        val i = Intent(this, CheatService::class.java)
        startService(i)
    }
}
