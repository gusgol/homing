package com.gusgol.homing

import androidx.compose.ui.window.ComposeUIViewController
import platform.UIKit.UIViewController

/** iOS entry point: hosts the shared Compose [App] inside a UIKit view controller. */
@Suppress("ktlint:standard:function-naming", "FunctionName")
fun MainViewController(): UIViewController = ComposeUIViewController { App(AppGraph.dependencies) }
