package com.saiful.vipremote

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

object FirebaseSetup {
    fun initialize() {
        val context = AppContextHolder.context
        if (FirebaseApp.getApps(context).isNotEmpty()) return

        val options = FirebaseOptions.Builder()
            .setApiKey("AIzaSyCxuV02qOtnIHXgdMAihz1wlQVS2crcwEg")
            .setApplicationId("1:351857987133:web:684829172cebec1218e454")
            .setProjectId("account-636da")
            .setDatabaseUrl("https://account-636da-default-rtdb.firebaseio.com")
            .setStorageBucket("account-636da.firebasestorage.app")
            .build()

        FirebaseApp.initializeApp(context, options)
    }
}
