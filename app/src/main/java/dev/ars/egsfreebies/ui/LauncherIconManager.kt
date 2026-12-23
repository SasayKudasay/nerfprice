package dev.ars.egsfreebies.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import dev.ars.egsfreebies.data.IconVariant

/** Переключает activity-alias с иконкой «Графит» или «Акцентная стрелка». */
object LauncherIconManager {
    private const val GRAPHITE_ALIAS = "dev.ars.egsfreebies.MainActivityGraphite"
    private const val ACCENT_ALIAS = "dev.ars.egsfreebies.MainActivityAccent"

    fun apply(context: Context, variant: IconVariant) {
        val packageManager = context.packageManager
        val graphite = ComponentName(context.packageName, GRAPHITE_ALIAS)
        val accent = ComponentName(context.packageName, ACCENT_ALIAS)
        val enableAccent = variant == IconVariant.ACCENT
        try {
            // Сначала включаем нужный alias, затем выключаем старый, чтобы иконка
            // не пропадала из лаунчера даже на мгновение.
            if (enableAccent) {
                setState(packageManager, accent, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
                setState(packageManager, graphite, PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
            } else {
                setState(packageManager, graphite, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
                setState(packageManager, accent, PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
            }
        } catch (_: IllegalArgumentException) {
            // Alias отсутствует в манифесте — оставляем иконку по умолчанию.
        } catch (_: SecurityException) {
            // Прошивка запретила менять компоненты — настройка останется только в UI.
        }
    }

    private fun setState(packageManager: PackageManager, component: ComponentName, state: Int) {
        if (packageManager.getComponentEnabledSetting(component) == state) return
        packageManager.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
    }
}
