package com.safeguard.app.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.ButtonDefaults
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.safeguard.app.domain.model.AlertLevel
import com.safeguard.app.domain.trigger.TriggerManager
import com.safeguard.app.domain.trigger.TriggerSource
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

@EntryPoint
@InstallIn(SingletonComponent::class)
interface WidgetTriggerEntryPoint {
    fun triggerManager(): TriggerManager
}

class SafeGuardGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFFD32F2F)))
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "SafeGuard",
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    )
                    Button(
                        text = "PANIC SOS",
                        onClick = actionRunCallback<PanicWidgetActionCallback>(
                            actionParametersOf(actionLevelKey to "LEVEL_1")
                        ),
                        colors = ButtonDefaults.buttonColors(
                            backgroundColor = ColorProvider(Color.White),
                            contentColor = ColorProvider(Color(0xFFD32F2F))
                        )
                    )
                }
            }
        }
    }

    companion object {
        val actionLevelKey = ActionParameters.Key<String>("alert_level")
    }
}

class PanicWidgetActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val levelStr = parameters[SafeGuardGlanceWidget.actionLevelKey] ?: "LEVEL_1"
        val level = if (levelStr == "LEVEL_2") AlertLevel.LEVEL_2 else AlertLevel.LEVEL_1

        val entryPoint = EntryPointAccessors.fromApplication(
            context.applicationContext,
            WidgetTriggerEntryPoint::class.java
        )
        entryPoint.triggerManager().triggerDirect(
            level = level,
            source = TriggerSource.WIDGET
        )
    }
}

class SafeGuardWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SafeGuardGlanceWidget()
}
