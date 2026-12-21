package com.focusstudyhub
import android.app.Application
class MainAppInit : Application() {
    override fun onCreate() { super.onCreate(); SupabaseApi.init(this) }
}
