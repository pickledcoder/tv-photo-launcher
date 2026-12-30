package io.github.pickledcoder.tvphotolauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.net.Uri
import android.provider.Settings
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.pickledcoder.tvphotolauncher.model.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/** Queries installed TV/sideloaded apps and handles launching or opening app info. */
@Singleton
class AppRepository
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        private val packageManager: PackageManager = context.packageManager

        /** Loads installed launchable applications, excluding this launcher itself. */
        suspend fun loadInstalledApps(
            pinnedPackages: List<String>,
            includeSideloaded: Boolean,
        ): List<AppInfo> =
            withContext(Dispatchers.IO) {
                val leanbackIntent =
                    Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER)
                val leanbackActivities =
                    packageManager.queryIntentActivities(leanbackIntent, 0)
                val leanbackPackages =
                    leanbackActivities.map { it.activityInfo.packageName }.toSet()

                val combined = linkedMapOf<String, AppInfo>()
                for (resolveInfo in leanbackActivities) {
                    val pkg = resolveInfo.activityInfo.packageName
                    if (pkg == context.packageName) continue
                    val label = resolveInfo.loadLabel(packageManager)?.toString().orEmpty().ifBlank { pkg }
                    combined.putIfAbsent(
                        pkg,
                        AppInfo(
                            packageName = pkg,
                            label = label,
                            isLeanback = true,
                            isPinned = pinnedPackages.contains(pkg),
                        ),
                    )
                }

                if (includeSideloaded) {
                    val mobileIntent =
                        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                    val mobileActivities =
                        packageManager.queryIntentActivities(mobileIntent, 0)
                    for (resolveInfo in mobileActivities) {
                        val pkg = resolveInfo.activityInfo.packageName
                        if (pkg == context.packageName || combined.containsKey(pkg)) continue
                        val label = resolveInfo.loadLabel(packageManager)?.toString().orEmpty().ifBlank { pkg }
                        combined.putIfAbsent(
                            pkg,
                            AppInfo(
                                packageName = pkg,
                                label = label,
                                isLeanback = leanbackPackages.contains(pkg),
                                isPinned = pinnedPackages.contains(pkg),
                            ),
                        )
                    }
                }

                combined.values.sortedWith(
                    compareByDescending<AppInfo> { it.isPinned }.thenBy { it.label.lowercase() },
                )
            }

        /** Returns the TV banner if available, otherwise falls back to the app icon. */
        fun loadAppVisual(packageName: String): Drawable? =
            runCatching {
                packageManager.getApplicationBanner(packageName)
                    ?: packageManager.getApplicationIcon(packageName)
            }.getOrNull()

        /** Launches the given package using Leanback intent first, falling back to standard launch intent. */
        fun launchApp(packageName: String): Boolean {
            val intent =
                packageManager.getLeanbackLaunchIntentForPackage(packageName)
                    ?: packageManager.getLaunchIntentForPackage(packageName)
                    ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        }

        /** Opens system App Info screen for the given package. */
        fun openAppInfo(packageName: String) {
            val intent =
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", packageName, null)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            runCatching { context.startActivity(intent) }
        }
    }
