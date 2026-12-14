package com.example.escaladeplantes

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.escaladeplantes.ui.theme.BrandIdentity

internal class LauncherIcons(private val context: Context) {
    val supportsSwitching: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    private val manager = context.packageManager

    private fun component(identity: BrandIdentity) =
        ComponentName(context.packageName, "${context.packageName}.${identity.launcher.alias}")

    private fun activeIdentity(): BrandIdentity? = BrandIdentity.entries.filter { identity ->
        when (manager.getComponentEnabledSetting(component(identity))) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> identity == BrandIdentity.EMERALD
            else -> false
        }
    }.singleOrNull()

    fun reconcile(preference: AppearancePreferences): AppearancePreferences {
        if (!supportsSwitching) return preference.copy(syncIcon = false, launcherIdentity = BrandIdentity.EMERALD)
        val active = activeIdentity() ?: apply(BrandIdentity.EMERALD)
        return preference.copy(
            syncIcon = preference.syncIcon || active != BrandIdentity.EMERALD,
            launcherIdentity = active
        )
    }

    fun apply(identity: BrandIdentity): BrandIdentity {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return BrandIdentity.EMERALD
        if (activeIdentity() == identity) return identity
        return try {
            setActive(identity)
            identity
        } catch (error: RuntimeException) {
            Log.w("RevezLauncher", "Could not change launcher icon", error)
            try {
                setActive(BrandIdentity.EMERALD)
                BrandIdentity.EMERALD
            } catch (fallbackError: RuntimeException) {
                Log.w("RevezLauncher", "Could not restore launcher icon", fallbackError)
                activeIdentity() ?: BrandIdentity.EMERALD
            }
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun setActive(identity: BrandIdentity) {
        // The batch always leaves exactly one launcher entry enabled.
        manager.setComponentEnabledSettings(BrandIdentity.entries.map { choice ->
            PackageManager.ComponentEnabledSetting(
                component(choice),
                if (choice == identity) PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        })
    }
}
