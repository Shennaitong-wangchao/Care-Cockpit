package com.shennaitong.carecockpit

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

// 对应 iOS @main CareCockpitApp。Hilt 应用入口，承载全局依赖图。
@HiltAndroidApp
class CareCockpitApplication : Application()
