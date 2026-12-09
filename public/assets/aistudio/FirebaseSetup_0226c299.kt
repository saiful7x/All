package com.saiful.vipremote

import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions

object FirebaseSetup {
    fun initialize() {
        if (FirebaseApp.getApps(AppContextHolder.context).isNotEmpty()) return

        val options = FirebaseOptions.Builder()
            .setApiKey("AIzaSyCxuV02qOtnIHXgdMAihz1wlQVS2crcwEg")
            .setApplicationId("1:351857987133:web:684829172cebec1218e454")
            .setProjectId("account-636da")
            .setDatabaseUrl("https://account-636da-default-rtdb.firebaseio.com")
            .setStorageBucket("account-636da.firebasestorage.app")
            .build()

        FirebaseApp.initializeApp(AppContextHolder.context, options)
    }
}
