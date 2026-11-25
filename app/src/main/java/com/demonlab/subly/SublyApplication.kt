package com.demonlab.subly

import android.app.Application
import com.demonlab.subly.sms.Notifications

class SublyApplication : Application() {

  override fun onCreate() {
    super.onCreate()
    Notifications.ensureChannel(this)
  }
}
